import React from 'react';
import {interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {COLORS, FONTS, NocturnalBackdrop, SceneFade} from '../design';

export const Act1Intro: React.FC<{durationInFrames: number}> = ({
  durationInFrames,
}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const ringProgress = spring({
    frame,
    fps,
    config: {damping: 26, stiffness: 42, mass: 1.4},
  });

  const titleOpacity = interpolate(frame, [18, 48], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const titleY = interpolate(frame, [18, 52], [24, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const zhOpacity = interpolate(frame, [42, 72], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const zhY = interpolate(frame, [42, 72], [16, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const subOpacity = interpolate(frame, [88, 118], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const breathScale = 1 + 0.035 * Math.sin((frame / fps) * Math.PI * 0.7);

  return (
    <SceneFade durationInFrames={durationInFrames} fadeInFrames={20} fadeOutFrames={22}>
      <NocturnalBackdrop accent={COLORS.indigo} accentX="50%" accentY="48%" intensity={0.22} />

      {/* Minimalist breathing concentric acoustic horizon rings */}
      <svg
        width={1920}
        height={1080}
        viewBox="0 0 1920 1080"
        style={{position: 'absolute', inset: 0}}
      >
        {[210, 320, 440, 580].map((baseR, idx) => {
          const r = baseR * (0.72 + 0.28 * ringProgress) * breathScale;
          const alpha = (0.26 - idx * 0.052) * ringProgress;
          return (
            <circle
              key={baseR}
              cx={960}
              cy={540}
              r={r}
              fill="none"
              stroke={idx === 0 ? COLORS.teal : COLORS.indigo}
              strokeOpacity={alpha}
              strokeWidth={idx === 0 ? 1.5 : 1}
              strokeDasharray={idx === 2 ? '6 10' : undefined}
            />
          );
        })}

        {/* Subtle horizontal acoustic horizon line */}
        <line
          x1={960 - 420 * ringProgress}
          y1={540}
          x2={960 + 420 * ringProgress}
          y2={540}
          stroke={COLORS.indigo}
          strokeOpacity={0.14}
          strokeWidth={1}
        />
      </svg>

      {/* Editorial Centerpiece Typography */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          padding: '0 140px',
          textAlign: 'center',
        }}
      >
        <div
          style={{
            fontFamily: FONTS.mono,
            fontSize: 15,
            letterSpacing: '0.32em',
            color: COLORS.teal,
            textTransform: 'uppercase',
            marginBottom: 28,
            opacity: titleOpacity,
          }}
        >
          DEEPSLEEP · NOCTURNAL ACOUSTICS
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 64,
            fontWeight: 400,
            color: COLORS.textPrimary,
            letterSpacing: '-0.015em',
            lineHeight: 1.22,
            opacity: titleOpacity,
            transform: `translateY(${titleY}px)`,
          }}
        >
          One-third of your life happens in silence.
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 32,
            fontWeight: 300,
            color: COLORS.textSecondary,
            letterSpacing: '0.14em',
            marginTop: 22,
            opacity: zhOpacity,
            transform: `translateY(${zhY}px)`,
          }}
        >
          人生三分之一的时间，在寂静中发生。
        </div>

        <div
          style={{
            fontFamily: FONTS.sans,
            fontSize: 20,
            fontWeight: 300,
            color: COLORS.textMuted,
            marginTop: 52,
            letterSpacing: '0.06em',
            opacity: subOpacity,
          }}
        >
          Listen to what your sleep is quietly telling you.
        </div>
      </div>
    </SceneFade>
  );
};
