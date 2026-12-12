import React from 'react';
import {interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {COLORS, FONTS, NocturnalBackdrop, SceneFade} from '../design';

const CLIP_WAVE = [
  0.18, 0.25, 0.42, 0.68, 0.86, 0.74, 0.52, 0.35, 0.62, 0.91, 0.78, 0.48,
  0.29, 0.22, 0.54, 0.82, 0.95, 0.71, 0.44, 0.31, 0.58, 0.66, 0.41, 0.24,
  0.19, 0.16, 0.28, 0.36, 0.22, 0.14,
];

export const Act4MorningClarity: React.FC<{durationInFrames: number}> = ({
  durationInFrames,
}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const headerOpacity = interpolate(frame, [6, 30], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const leftCardSpring = spring({
    frame: Math.max(0, frame - 14),
    fps,
    config: {damping: 22, stiffness: 65},
  });

  const rightCardSpring = spring({
    frame: Math.max(0, frame - 30),
    fps,
    config: {damping: 22, stiffness: 65},
  });

  // Animated circular Quietness Score gauge sweeping 0 -> 94
  const scoreProgress = spring({
    frame: Math.max(0, frame - 26),
    fps,
    config: {damping: 24, stiffness: 45},
  });
  const scoreVal = Math.round(94 * scoreProgress);
  const ringRadius = 64;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - (scoreVal / 100));

  // Animated waveform playback sweep on transcript card
  const playSweep = interpolate(frame, [50, 180], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  // Subtle Lissajous OLED pixel drift for bedtime clock card
  const driftX = Math.sin((frame / fps) * 1.4) * 6;
  const driftY = Math.cos((frame / fps) * 1.1) * 5;

  return (
    <SceneFade durationInFrames={durationInFrames} fadeInFrames={18} fadeOutFrames={20}>
      <NocturnalBackdrop accent={COLORS.teal} accentX="34%" accentY="54%" intensity={0.18} />

      <div
        style={{
          position: 'absolute',
          inset: 0,
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'center',
          padding: '0 130px',
          gap: 44,
        }}
      >
        {/* Top Editorial Header */}
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'flex-end',
            opacity: headerOpacity,
          }}
        >
          <div>
            <div
              style={{
                fontFamily: FONTS.mono,
                fontSize: 14,
                letterSpacing: '0.26em',
                color: COLORS.teal,
                marginBottom: 12,
              }}
            >
              MORNING INSIGHTS &amp; OLED CRAFT
            </div>
            <div
              style={{
                fontFamily: FONTS.serif,
                fontSize: 52,
                color: COLORS.textPrimary,
                letterSpacing: '-0.015em',
              }}
            >
              Wake up to clarity, not noise.
            </div>
          </div>
          <div
            style={{
              fontFamily: FONTS.serif,
              fontSize: 24,
              fontWeight: 300,
              color: COLORS.textSecondary,
              letterSpacing: '0.12em',
              paddingBottom: 6,
            }}
          >
            晨起所见，皆是清澈洞察。
          </div>
        </div>

        {/* Two Floating Architectural Showcase Cards */}
        <div style={{display: 'flex', gap: 36, alignItems: 'stretch'}}>
          {/* Left Card: Morning Sleep Acoustic Report */}
          <div
            style={{
              flex: 1.45,
              backgroundColor: COLORS.card,
              border: `1px solid ${COLORS.border}`,
              borderRadius: 28,
              padding: '32px 34px',
              display: 'flex',
              flexDirection: 'column',
              gap: 24,
              opacity: leftCardSpring,
              transform: `translateY(${(1 - leftCardSpring) * 32}px)`,
              boxShadow: '0 24px 70px rgba(0,0,0,0.65)',
            }}
          >
            {/* Report Header + Circular Quietness Score Ring */}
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
                    fontSize: 22,
                    fontWeight: 600,
                    color: COLORS.textPrimary,
                  }}
                >
                  夜间睡眠声学报告 · Sleep Acoustic Report
                </div>
                <div
                  style={{
                    fontFamily: FONTS.mono,
                    fontSize: 13,
                    color: COLORS.textMuted,
                    marginTop: 6,
                  }}
                >
                  23:18 — 07:06 · 7h 48m · Ambient Floor -56 dBFS
                </div>
              </div>

              {/* Circular Quietness Ring Gauge */}
              <div style={{display: 'flex', alignItems: 'center', gap: 16}}>
                <div style={{position: 'relative', width: 146, height: 146}}>
                  <svg width={146} height={146} viewBox="0 0 146 146">
                    <circle
                      cx={73}
                      cy={73}
                      r={ringRadius}
                      fill="none"
                      stroke={COLORS.elevated}
                      strokeWidth={9}
                    />
                    <circle
                      cx={73}
                      cy={73}
                      r={ringRadius}
                      fill="none"
                      stroke={COLORS.teal}
                      strokeWidth={9}
                      strokeLinecap="round"
                      strokeDasharray={ringCircumference}
                      strokeDashoffset={ringOffset}
                      transform="rotate(-90 73 73)"
                    />
                  </svg>
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <span
                      style={{
                        fontFamily: FONTS.mono,
                        fontSize: 36,
                        fontWeight: 700,
                        color: COLORS.teal,
                      }}
                    >
                      {scoreVal}
                    </span>
                    <span
                      style={{
                        fontFamily: FONTS.sans,
                        fontSize: 12,
                        color: COLORS.textSecondary,
                      }}
                    >
                      深睡静谧
                    </span>
                  </div>
                </div>
              </div>
            </div>

            {/* 5-Minute Night Acoustic Energy Timeline */}
            <div
              style={{
                backgroundColor: '#050811',
                border: `1px solid ${COLORS.border}`,
                borderRadius: 18,
                padding: '16px 20px',
              }}
            >
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  marginBottom: 10,
                  fontFamily: FONTS.sans,
                  fontSize: 12,
                  color: COLORS.textMuted,
                }}
              >
                <span>夜间声压曲线与梦话事件时间轴</span>
                <span style={{color: COLORS.amber}}>● 琥珀立柱 = 疑似梦话</span>
              </div>
              <svg width="100%" height={86} viewBox="0 0 820 86">
                <line x1={0} y1={78} x2={820} y2={78} stroke={COLORS.border} strokeWidth={1.2} />
                {/* Smooth ambient acoustic curve */}
                <path
                  d="M 0 66 Q 90 62 160 65 T 310 56 T 460 64 T 610 52 T 740 65 L 820 63"
                  fill="none"
                  stroke={COLORS.indigo}
                  strokeOpacity={0.65}
                  strokeWidth={2.5}
                />
                {/* Event spikes */}
                {[
                  {x: 245, h: 52, c: COLORS.amber},
                  {x: 262, h: 36, c: COLORS.cyan},
                  {x: 495, h: 64, c: COLORS.amber},
                  {x: 642, h: 42, c: COLORS.cyan},
                ].map((ev, i) => {
                  const spikeGrowth = spring({
                    frame: Math.max(0, frame - (42 + i * 8)),
                    fps,
                    config: {damping: 18, stiffness: 90},
                  });
                  const curH = ev.h * spikeGrowth;
                  return (
                    <rect
                      key={ev.x}
                      x={ev.x}
                      y={78 - curH}
                      width={8}
                      height={curH}
                      rx={4}
                      fill={ev.c}
                    />
                  );
                })}
              </svg>
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  fontFamily: FONTS.mono,
                  fontSize: 11,
                  color: COLORS.textMuted,
                  marginTop: 4,
                }}
              >
                <span>23:18</span>
                <span>01:42</span>
                <span>03:18</span>
                <span>05:30</span>
                <span>07:06</span>
              </div>
            </div>

            {/* Offline ASR Transcribed Clip Card */}
            <div
              style={{
                backgroundColor: COLORS.elevated,
                border: `1px solid ${COLORS.hairline}`,
                borderRadius: 18,
                padding: '18px 22px',
                display: 'flex',
                flexDirection: 'column',
                gap: 12,
              }}
            >
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                }}
              >
                <div style={{display: 'flex', alignItems: 'center', gap: 12}}>
                  <span
                    style={{
                      fontFamily: FONTS.mono,
                      fontSize: 16,
                      fontWeight: 700,
                      color: COLORS.textPrimary,
                    }}
                  >
                    03:18:42
                  </span>
                  <span
                    style={{
                      fontFamily: FONTS.sans,
                      fontSize: 12,
                      color: COLORS.amber,
                      backgroundColor: 'rgba(251, 191, 36, 0.14)',
                      padding: '3px 10px',
                      borderRadius: 8,
                    }}
                  >
                    疑似梦话 · 4.2s · VAD 91%
                  </span>
                </div>
                <span
                  style={{
                    fontFamily: FONTS.mono,
                    fontSize: 11,
                    color: COLORS.teal,
                  }}
                >
                  LOCAL VOSK ASR · OFFLINE
                </span>
              </div>

              {/* Waveform progress bar */}
              <svg width="100%" height={34} viewBox="0 0 600 34">
                {CLIP_WAVE.map((amp, i) => {
                  const frac = i / CLIP_WAVE.length;
                  const h = Math.max(4, amp * 30);
                  return (
                    <rect
                      key={i}
                      x={i * 20}
                      y={(34 - h) / 2}
                      width={11}
                      height={h}
                      rx={5.5}
                      fill={frac <= playSweep ? COLORS.amber : COLORS.indigo}
                      fillOpacity={frac <= playSweep ? 0.95 : 0.45}
                    />
                  );
                })}
              </svg>

              <div
                style={{
                  backgroundColor: '#070B14',
                  borderRadius: 12,
                  padding: '10px 14px',
                  fontFamily: FONTS.sans,
                  fontSize: 15,
                  color: COLORS.textPrimary,
                }}
              >
                离线转写：「明天早上的会议别忘了带那份设计稿……」
              </div>
            </div>
          </div>

          {/* Right Card: Burn-in-Safe Dim OLED Bedside Clock */}
          <div
            style={{
              flex: 0.72,
              backgroundColor: '#000000',
              border: `1px solid ${COLORS.border}`,
              borderRadius: 28,
              padding: '34px 28px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'space-between',
              alignItems: 'center',
              opacity: rightCardSpring,
              transform: `translateY(${(1 - rightCardSpring) * 36}px)`,
              boxShadow: '0 24px 70px rgba(0,0,0,0.75)',
            }}
          >
            <div
              style={{
                fontFamily: FONTS.mono,
                fontSize: 12,
                letterSpacing: '0.2em',
                color: COLORS.textMuted,
              }}
            >
              OLED BEDSIDE CLOCK · 2% LUM
            </div>

            {/* Drifting Ultra-Dim Clock */}
            <div
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                transform: `translate(${driftX}px, ${driftY}px)`,
              }}
            >
              <div
                style={{
                  fontFamily: FONTS.mono,
                  fontSize: 96,
                  fontWeight: 200,
                  letterSpacing: '0.04em',
                  color: 'rgba(168, 162, 158, 0.72)',
                  lineHeight: 1,
                }}
              >
                02:14
              </div>
              <div
                style={{
                  fontFamily: FONTS.sans,
                  fontSize: 15,
                  color: 'rgba(120, 113, 108, 0.7)',
                  marginTop: 14,
                }}
              >
                12月12日 星期六
              </div>
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 8,
                  marginTop: 28,
                  fontFamily: FONTS.sans,
                  fontSize: 13,
                  color: 'rgba(120, 113, 108, 0.78)',
                }}
              >
                <span
                  style={{
                    width: 8,
                    height: 8,
                    borderRadius: 99,
                    backgroundColor: 'rgba(139, 147, 255, 0.65)',
                    display: 'inline-block',
                  }}
                />
                端侧静默守护中 · 本晚 3 段
              </div>
            </div>

            <div
              style={{
                width: '100%',
                borderTop: `1px solid ${COLORS.border}`,
                paddingTop: 18,
                textAlign: 'center',
                fontFamily: FONTS.sans,
                fontSize: 13,
                color: COLORS.textMuted,
                lineHeight: 1.6,
              }}
            >
              Lissajous Pixel-Shift 防烧屏
              <br />
              纯黑 #000000 守护夜间暗视觉
            </div>
          </div>
        </div>
      </div>
    </SceneFade>
  );
};
