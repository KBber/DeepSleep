import React from 'react';
import {interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {COLORS, FONTS, NocturnalBackdrop, SceneFade} from '../design';

const SPECS = [
  {
    code: '+24 dB',
    title: 'Far-Field Soft-Limiting Preamp',
    zh: '软限幅远场数字前级 · 床头 1 米清晰拾音',
    accent: COLORS.cyan,
  },
  {
    code: 'VAD v5',
    title: 'On-Device Silero Neural Engine',
    zh: '32ms 端侧神经网络人声检测 · 精准过滤底噪',
    accent: COLORS.indigo,
  },
  {
    code: '2.5 sec',
    title: 'Zero-Allocation Ring Pre-Buffer',
    zh: '环形预缓冲回溯落盘 · 梦话开头绝不丢字',
    accent: COLORS.amber,
  },
];

export const Act3MonitorShowcase: React.FC<{durationInFrames: number}> = ({
  durationInFrames,
}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const phoneSpring = spring({
    frame: Math.max(0, frame - 6),
    fps,
    config: {damping: 22, stiffness: 60},
  });

  // Simulate realistic bedtime silence -> soft sleep-talk trigger around frame 95 -> recording clip
  const isTriggered = frame >= 92 && frame <= 210;
  const vadProb = isTriggered
    ? 0.62 + 0.31 * Math.abs(Math.sin((frame - 92) * 0.14))
    : 0.08 + 0.06 * Math.abs(Math.sin(frame * 0.09));

  const clipSec = isTriggered ? ((frame - 92) / fps).toFixed(1) : '0.0';
  const totalSec = Math.floor(frame / fps) + 412; // 00:06:52+
  const mm = String(Math.floor(totalSec / 60)).padStart(2, '0');
  const ss = String(totalSec % 60).padStart(2, '0');
  const dbfs = isTriggered
    ? Math.round(-28 + 10 * Math.sin(frame * 0.25))
    : Math.round(-57 + 2 * Math.sin(frame * 0.1));

  // Generate 36 symmetrical waveform bars
  const bars = Array.from({length: 36}, (_, idx) => {
    const phase = (frame * 0.24 - idx * 0.42);
    const waveWindow = idx >= 18 && isTriggered ? 1 : 0;
    const base = 0.08 + 0.06 * Math.abs(Math.sin(phase * 0.7));
    const speech =
      waveWindow *
      (0.35 +
        0.52 * Math.abs(Math.sin(phase * 1.35)) * Math.abs(Math.cos(idx * 0.28)));
    return Math.min(0.96, base + speech);
  });

  const leftOpacity = interpolate(frame, [10, 36], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <SceneFade durationInFrames={durationInFrames} fadeInFrames={18} fadeOutFrames={20}>
      <NocturnalBackdrop
        accent={isTriggered ? COLORS.amber : COLORS.indigo}
        accentX="68%"
        accentY="50%"
        intensity={isTriggered ? 0.20 : 0.18}
      />

      <div
        style={{
          position: 'absolute',
          inset: 0,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          padding: '0 130px',
          gap: 90,
        }}
      >
        {/* Left Editorial Narrative & Engineering Specs */}
        <div
          style={{
            flex: 1,
            display: 'flex',
            flexDirection: 'column',
            opacity: leftOpacity,
          }}
        >
          <div
            style={{
              fontFamily: FONTS.mono,
              fontSize: 14,
              letterSpacing: '0.26em',
              color: COLORS.indigo,
              marginBottom: 18,
            }}
          >
            ACOUSTIC PRECISION
          </div>

          <div
            style={{
              fontFamily: FONTS.serif,
              fontSize: 52,
              lineHeight: 1.18,
              color: COLORS.textPrimary,
              letterSpacing: '-0.015em',
            }}
          >
            Engineered for quiet nights.
          </div>

          <div
            style={{
              fontFamily: FONTS.serif,
              fontSize: 24,
              fontWeight: 300,
              color: COLORS.textSecondary,
              letterSpacing: '0.1em',
              marginTop: 14,
              marginBottom: 42,
            }}
          >
            为静谧之夜而生的端侧声学工程。
          </div>

          <div style={{display: 'flex', flexDirection: 'column', gap: 18}}>
            {SPECS.map((spec, i) => {
              const p = spring({
                frame: Math.max(0, frame - (28 + i * 16)),
                fps,
                config: {damping: 22, stiffness: 80},
              });
              return (
                <div
                  key={spec.code}
                  style={{
                    opacity: p,
                    transform: `translateX(${(1 - p) * -28}px)`,
                    display: 'flex',
                    alignItems: 'center',
                    gap: 22,
                    backgroundColor: 'rgba(10, 13, 22, 0.86)',
                    border: `1px solid ${COLORS.border}`,
                    borderRadius: 18,
                    padding: '18px 24px',
                  }}
                >
                  <div
                    style={{
                      fontFamily: FONTS.mono,
                      fontSize: 20,
                      fontWeight: 700,
                      color: spec.accent,
                      minWidth: 96,
                    }}
                  >
                    {spec.code}
                  </div>
                  <div style={{display: 'flex', flexDirection: 'column', gap: 4}}>
                    <span
                      style={{
                        fontFamily: FONTS.sans,
                        fontSize: 18,
                        fontWeight: 600,
                        color: COLORS.textPrimary,
                      }}
                    >
                      {spec.title}
                    </span>
                    <span
                      style={{
                        fontFamily: FONTS.sans,
                        fontSize: 14,
                        color: COLORS.textSecondary,
                      }}
                    >
                      {spec.zh}
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Right Floating Pure-Black Android Phone Mockup (Live DeepSleep v1.1.0 UI) */}
        <div
          style={{
            transform: `translateY(${(1 - phoneSpring) * 44}px) scale(${0.92 + 0.08 * phoneSpring})`,
            opacity: phoneSpring,
          }}
        >
          <div
            style={{
              width: 400,
              height: 820,
              borderRadius: 52,
              backgroundColor: '#000000',
              border: `2px solid ${isTriggered ? 'rgba(251, 191, 36, 0.55)' : 'rgba(139, 147, 255, 0.35)'}`,
              boxShadow: isTriggered
                ? '0 32px 90px rgba(251, 191, 36, 0.16), 0 0 0 10px rgba(15, 23, 42, 0.55)'
                : '0 32px 90px rgba(86, 88, 232, 0.22), 0 0 0 10px rgba(15, 23, 42, 0.55)',
              padding: '26px 22px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'space-between',
              position: 'relative',
              overflow: 'hidden',
            }}
          >
            {/* Phone Notch Pill */}
            <div
              style={{
                width: 96,
                height: 22,
                borderRadius: 99,
                backgroundColor: '#0B0F1A',
                margin: '0 auto 14px auto',
              }}
            />

            {/* App Top Bar */}
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
              }}
            >
              <div>
                <div
                  style={{
                    fontFamily: FONTS.sans,
                    fontSize: 19,
                    fontWeight: 700,
                    color: COLORS.textPrimary,
                  }}
                >
                  DeepSleep
                </div>
                <div
                  style={{
                    fontFamily: FONTS.sans,
                    fontSize: 11,
                    color: COLORS.textMuted,
                  }}
                >
                  端侧 VAD · 离线声学守护
                </div>
              </div>
              <div
                style={{
                  fontFamily: FONTS.sans,
                  fontSize: 11,
                  color: COLORS.teal,
                  backgroundColor: COLORS.card,
                  border: `1px solid ${COLORS.border}`,
                  borderRadius: 99,
                  padding: '5px 11px',
                }}
              >
                全离线 · +14dB
              </div>
            </div>

            {/* Hero Acoustic Card inside Phone */}
            <div
              style={{
                backgroundColor: COLORS.card,
                border: `1px solid ${isTriggered ? 'rgba(251,191,36,0.55)' : COLORS.border}`,
                borderRadius: 28,
                padding: '22px 18px',
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: 18,
              }}
            >
              {/* Status Pill */}
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 8,
                  backgroundColor: isTriggered
                    ? 'rgba(251, 191, 36, 0.14)'
                    : 'rgba(45, 212, 191, 0.12)',
                  border: `1px solid ${isTriggered ? 'rgba(251,191,36,0.45)' : 'rgba(45,212,191,0.35)'}`,
                  borderRadius: 99,
                  padding: '6px 14px',
                  fontFamily: FONTS.sans,
                  fontSize: 12,
                  color: COLORS.textPrimary,
                }}
              >
                <span
                  style={{
                    width: 8,
                    height: 8,
                    borderRadius: 99,
                    backgroundColor: isTriggered ? COLORS.amber : COLORS.teal,
                    display: 'inline-block',
                  }}
                />
                {isTriggered
                  ? `捕获梦话切片中 · ${clipSec}s`
                  : '远场静默监听中 (+14dB)'}
              </div>

              {/* Elapsed Timer */}
              <div
                style={{
                  fontFamily: FONTS.mono,
                  fontSize: 40,
                  fontWeight: 300,
                  letterSpacing: '0.06em',
                  color: COLORS.textPrimary,
                }}
              >
                00:{mm}:{ss}
              </div>

              {/* Live Mirrored Waveform Canvas */}
              <div
                style={{
                  width: '100%',
                  height: 118,
                  borderRadius: 16,
                  backgroundColor: '#040710',
                  border: `1px solid ${COLORS.border}`,
                  padding: '10px 12px',
                  position: 'relative',
                }}
              >
                <svg width="100%" height="100%" viewBox="0 0 310 98">
                  {/* Dashed VAD threshold line */}
                  <line
                    x1={0}
                    y1={62}
                    x2={294}
                    y2={62}
                    stroke={COLORS.indigo}
                    strokeOpacity={0.5}
                    strokeDasharray="6 6"
                    strokeWidth={1.2}
                  />
                  {bars.map((val, idx) => {
                    const h = Math.max(4, val * 86);
                    const x = idx * 8.1;
                    const y = (98 - h) / 2;
                    const color =
                      isTriggered && idx >= 20
                        ? COLORS.amber
                        : val >= 0.35
                        ? COLORS.cyan
                        : COLORS.indigo;
                    return (
                      <rect
                        key={idx}
                        x={x}
                        y={y}
                        width={4.6}
                        height={h}
                        rx={2.3}
                        fill={color}
                        fillOpacity={isTriggered && idx >= 20 ? 0.95 : 0.72}
                      />
                    );
                  })}
                  {/* Live VAD vertical probability gauge */}
                  <rect x={302} y={4} width={4} height={90} rx={2} fill={COLORS.elevated} />
                  <rect
                    x={302}
                    y={94 - vadProb * 90}
                    width={4}
                    height={vadProb * 90}
                    rx={2}
                    fill={isTriggered ? COLORS.amber : COLORS.teal}
                  />
                </svg>
              </div>

              {/* 4-Column Telemetry Strip */}
              <div
                style={{
                  width: '100%',
                  display: 'flex',
                  justifyContent: 'space-between',
                  backgroundColor: COLORS.elevated,
                  borderRadius: 14,
                  padding: '10px 12px',
                }}
              >
                {[
                  {
                    v: `${Math.round(vadProb * 100)}%`,
                    l: '人声概率',
                    c: isTriggered ? COLORS.amber : COLORS.indigo,
                  },
                  {v: `${dbfs} dB`, l: '增益声压', c: COLORS.textPrimary},
                  {v: isTriggered ? '4 段' : '3 段', l: '已捕获', c: COLORS.teal},
                  {v: isTriggered ? '3 段' : '2 段', l: '疑似梦话', c: COLORS.cyan},
                ].map((item) => (
                  <div
                    key={item.l}
                    style={{
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: 'center',
                      gap: 2,
                    }}
                  >
                    <span
                      style={{
                        fontFamily: FONTS.mono,
                        fontSize: 13,
                        fontWeight: 700,
                        color: item.c,
                      }}
                    >
                      {item.v}
                    </span>
                    <span
                      style={{
                        fontFamily: FONTS.sans,
                        fontSize: 10,
                        color: COLORS.textMuted,
                      }}
                    >
                      {item.l}
                    </span>
                  </div>
                ))}
              </div>
            </div>

            {/* Preset Pills inside Phone */}
            <div style={{display: 'flex', gap: 8}}>
              {[
                {t: '枕边近场', s: '+6dB', active: false},
                {t: '床头远场', s: '+14dB · 推荐', active: true},
                {t: '极致远场', s: '+20dB', active: false},
              ].map((p) => (
                <div
                  key={p.t}
                  style={{
                    flex: 1,
                    borderRadius: 12,
                    padding: '9px 6px',
                    textAlign: 'center',
                    backgroundColor: p.active
                      ? 'rgba(139, 147, 255, 0.16)'
                      : COLORS.elevated,
                    border: `1px solid ${p.active ? COLORS.indigo : COLORS.border}`,
                  }}
                >
                  <div
                    style={{
                      fontFamily: FONTS.sans,
                      fontSize: 11,
                      fontWeight: 600,
                      color: p.active ? COLORS.textPrimary : COLORS.textSecondary,
                    }}
                  >
                    {p.t}
                  </div>
                  <div
                    style={{
                      fontFamily: FONTS.mono,
                      fontSize: 9.5,
                      color: p.active ? COLORS.indigo : COLORS.textMuted,
                      marginTop: 2,
                    }}
                  >
                    {p.s}
                  </div>
                </div>
              ))}
            </div>

            {/* Bottom Home Bar */}
            <div
              style={{
                width: 110,
                height: 4,
                borderRadius: 99,
                backgroundColor: '#1E293B',
                margin: '4px auto 0 auto',
              }}
            />
          </div>
        </div>
      </div>
    </SceneFade>
  );
};
