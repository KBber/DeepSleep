#!/usr/bin/env python3
"""Rebuild ios/DeepSleep/Resources/SileroVAD.mlpackage from Silero VAD v5 JIT weights.

The Android app ships the matching ONNX model at app/src/main/assets/models/silero_vad.onnx.
This converter keeps the same 16 kHz contract: 64-sample context + 512-sample frame, state [2, 1, 128].
"""
from __future__ import annotations

import argparse
import shutil
from pathlib import Path

import numpy as np
import torch
import torch.nn.functional as F
from torch import Tensor, nn

CONTEXT = 64
FRAME = 512
WINDOW = CONTEXT + FRAME
STATE = (2, 1, 128)

WEIGHTS = [
    "_model.stft.forward_basis_buffer",
    "_model.encoder.0.reparam_conv.weight",
    "_model.encoder.0.reparam_conv.bias",
    "_model.encoder.1.reparam_conv.weight",
    "_model.encoder.1.reparam_conv.bias",
    "_model.encoder.2.reparam_conv.weight",
    "_model.encoder.2.reparam_conv.bias",
    "_model.encoder.3.reparam_conv.weight",
    "_model.encoder.3.reparam_conv.bias",
    "_model.decoder.rnn.weight_ih",
    "_model.decoder.rnn.weight_hh",
    "_model.decoder.rnn.bias_ih",
    "_model.decoder.rnn.bias_hh",
    "_model.decoder.decoder.2.weight",
    "_model.decoder.decoder.2.bias",
]


class ExplicitSileroVAD(nn.Module):
    def __init__(self, weights: dict[str, Tensor]) -> None:
        super().__init__()

        def keep(name: str) -> Tensor:
            return weights[name].detach().to(dtype=torch.float32, device="cpu").clone()

        self.register_buffer("stft_basis", keep("_model.stft.forward_basis_buffer"))
        self.register_buffer("encoder0_weight", keep("_model.encoder.0.reparam_conv.weight"))
        self.register_buffer("encoder0_bias", keep("_model.encoder.0.reparam_conv.bias"))
        self.register_buffer("encoder1_weight", keep("_model.encoder.1.reparam_conv.weight"))
        self.register_buffer("encoder1_bias", keep("_model.encoder.1.reparam_conv.bias"))
        self.register_buffer("encoder2_weight", keep("_model.encoder.2.reparam_conv.weight"))
        self.register_buffer("encoder2_bias", keep("_model.encoder.2.reparam_conv.bias"))
        self.register_buffer("encoder3_weight", keep("_model.encoder.3.reparam_conv.weight"))
        self.register_buffer("encoder3_bias", keep("_model.encoder.3.reparam_conv.bias"))
        self.register_buffer("lstm_weight_ih", keep("_model.decoder.rnn.weight_ih"))
        self.register_buffer("lstm_weight_hh", keep("_model.decoder.rnn.weight_hh"))
        self.register_buffer("lstm_bias_ih", keep("_model.decoder.rnn.bias_ih"))
        self.register_buffer("lstm_bias_hh", keep("_model.decoder.rnn.bias_hh"))
        self.register_buffer("decoder_weight", keep("_model.decoder.decoder.2.weight"))
        self.register_buffer("decoder_bias", keep("_model.decoder.decoder.2.bias"))

    def forward(self, audio: Tensor, recurrent_state: Tensor) -> tuple[Tensor, Tensor]:
        padded = F.pad(audio, (0, CONTEXT), mode="reflect")
        spectrum = F.conv1d(padded.unsqueeze(1), self.stft_basis, stride=128, padding=0)
        encoded = torch.sqrt(spectrum[:, :129, :] ** 2 + spectrum[:, 129:, :] ** 2)
        encoded = F.relu(F.conv1d(encoded, self.encoder0_weight, self.encoder0_bias, stride=1, padding=1))
        encoded = F.relu(F.conv1d(encoded, self.encoder1_weight, self.encoder1_bias, stride=2, padding=1))
        encoded = F.relu(F.conv1d(encoded, self.encoder2_weight, self.encoder2_bias, stride=2, padding=1))
        encoded = F.relu(F.conv1d(encoded, self.encoder3_weight, self.encoder3_bias, stride=1, padding=1)).squeeze(-1)

        gates = F.linear(encoded, self.lstm_weight_ih, self.lstm_bias_ih)
        gates = gates + F.linear(recurrent_state[0], self.lstm_weight_hh, self.lstm_bias_hh)
        input_gate = torch.sigmoid(gates[:, 0:128])
        forget_gate = torch.sigmoid(gates[:, 128:256])
        cell_gate = torch.tanh(gates[:, 256:384])
        output_gate = torch.sigmoid(gates[:, 384:512])
        cell = forget_gate * recurrent_state[1] + input_gate * cell_gate
        hidden = output_gate * torch.tanh(cell)
        logits = F.conv1d(F.relu(hidden).unsqueeze(-1), self.decoder_weight, self.decoder_bias)
        probability = torch.sigmoid(logits).squeeze(-1)
        return probability, torch.stack((hidden, cell), dim=0)


def load_jit(path: Path):
    try:
        from torch.jit._serialization import load as jit_load
    except ImportError:
        jit_load = torch.jit.load
    return jit_load(str(path), map_location="cpu").eval()


def trace_module(module: nn.Module, example: tuple[Tensor, Tensor]):
    trace = getattr(torch.jit, "trace", None) or torch.jit._trace.trace
    freeze = getattr(torch.jit, "freeze", None) or torch.jit._freeze.freeze
    traced = trace(module, example, check_trace=True, strict=True)
    return freeze(traced)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--jit", type=Path, required=True, help="Path to silero_vad.jit (v5.x)")
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parents[1] / "DeepSleep/Resources/SileroVAD.mlpackage",
    )
    args = parser.parse_args()

    import coremltools as ct

    upstream = load_jit(args.jit)
    weights = {name: upstream.state_dict()[name] for name in WEIGHTS}
    manual = ExplicitSileroVAD(weights).eval()
    example = (torch.zeros(1, WINDOW), torch.zeros(STATE))
    traced = trace_module(manual, example)
    model = ct.convert(
        traced,
        source="pytorch",
        convert_to="mlprogram",
        minimum_deployment_target=ct.target.iOS17,
        compute_precision=ct.precision.FLOAT32,
        inputs=[
            ct.TensorType(name="audio", shape=(1, WINDOW), dtype=np.float32),
            ct.TensorType(name="recurrent_state", shape=STATE, dtype=np.float32),
        ],
        outputs=[
            ct.TensorType(name="probability", dtype=np.float32),
            ct.TensorType(name="state_out", dtype=np.float32),
        ],
    )
    model.author = "Silero Team; converted for DeepSleep iOS"
    model.license = "MIT"
    model.short_description = "Silero VAD v5 16 kHz speech probability with recurrent state."
    if args.output.exists():
        shutil.rmtree(args.output)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    model.save(str(args.output))
    print(f"saved {args.output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
