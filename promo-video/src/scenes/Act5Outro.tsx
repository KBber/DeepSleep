import React from 'react';
import {interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {COLORS, FONTS, NocturnalBackdrop, SceneFade} from '../design';

export const Act5Outro: React.FC<{durationInFrames: number}> = ({
  durationInFrames,
}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const logoSpring = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: {damping: 20, stiffness: 62},
  });

  const textOpacity = interpolate(frame, [24, 54], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const ctaSpring = spring({
    frame: Math.max(0, frame - 52),
    fps,
    config: {damping: 22, stiffness: 75},
  });

  return (
    <SceneFade durationInFrames={durationInFrames} fadeInFrames={20} fadeOutFrames={28}>
      <NocturnalBackdrop accent={COLORS.indigo} accentX="50%" accentY="44%" intensity={0.24} />

      <div
        style={{
          position: 'absolute',
          inset: 0,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          textAlign: 'center',
        }}
      >
        {/* Crescent Moon & Glowing Soundwave Emblem */}
        <div
          style={{
            transform: `scale(${0.82 + 0.18 * logoSpring})`,
            opacity: logoSpring,
            marginBottom: 28,
          }}
        >
          <svg width={132} height={132} viewBox="0 0 132 132">
            <defs>
              <linearGradient id="moonGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor={COLORS.indigo} />
                <stop offset="100%" stopColor={COLORS.teal} />
              </linearGradient>
            </defs>
            <circle
              cx={66}
              cy={66}
              r={60}
              fill="rgba(10, 13, 22, 0.9)"
              stroke="url(#moonGrad)"
              strokeOpacity={0.45}
              strokeWidth={1.6}
            />
            <path
              d="M72 30 A30 30 0 1 0 100 72 A24 24 0 0 1 72 30 Z"
              fill={COLORS.indigo}
              fillOpacity={0.92}
            />
            {/* Minimalist acoustic wave inside crescent */}
            {[
              {x: 68, h: 16},
              {x: 76, h: 28},
              {x: 84, h: 20},
              {x: 92, h: 34},
              {x: 100, h: 18},
            ].map((bar, i) => {
              const wave = 0.85 + 0.15 * Math.sin((frame / fps) * 3 + i * 0.9);
              const bh = bar.h * wave;
              return (
                <rect
                  key={bar.x}
                  x={bar.x - 16}
                  y={74 - bh / 2}
                  width={3.6}
                  height={bh}
                  rx={1.8}
                  fill={COLORS.teal}
                />
              );
            })}
          </svg>
        </div>

        {/* Architectural Wordmark */}
        <div
          style={{
            fontFamily: FONTS.sans,
            fontSize: 82,
            fontWeight: 600,
            letterSpacing: '-0.02em',
            color: COLORS.textPrimary,
            opacity: logoSpring,
          }}
        >
          DeepSleep
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 28,
            fontWeight: 300,
            color: COLORS.textSecondary,
            letterSpacing: '0.08em',
            marginTop: 14,
            opacity: textOpacity,
          }}
        >
          100% Offline Sleep Acoustics for Android
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 22,
            fontWeight: 300,
            color: COLORS.textMuted,
            letterSpacing: '0.18em',
            marginTop: 12,
            opacity: textOpacity,
          }}
        >
          纯离线 · 开源 · 致敬每一个深睡之夜
        </div>

        {/* Clean GitHub CTA Pill */}
        <div
          style={{
            marginTop: 48,
            opacity: ctaSpring,
            transform: `translateY(${(1 - ctaSpring) * 18}px)`,
            display: 'flex',
            alignItems: 'center',
            gap: 16,
            backgroundColor: COLORS.card,
            border: `1px solid ${COLORS.hairline}`,
            borderRadius: 999,
            padding: '15px 34px',
            boxShadow: '0 16px 48px rgba(86, 88, 232, 0.22)',
          }}
        >
          <span
            style={{
              width: 10,
              height: 10,
              borderRadius: 99,
              backgroundColor: COLORS.teal,
              display: 'inline-block',
            }}
          />
          <span
            style={{
              fontFamily: FONTS.mono,
              fontSize: 20,
              fontWeight: 500,
              color: COLORS.textPrimary,
              letterSpacing: '0.03em',
            }}
          >
            github.com/KBber/DeepSleep
          </span>
          <span
            style={{
              fontFamily: FONTS.mono,
              fontSize: 13,
              color: COLORS.indigo,
              backgroundColor: 'rgba(139, 147, 255, 0.14)',
              padding: '4px 12px',
              borderRadius: 99,
            }}
          >
            FREE · OPEN SOURCE · v1.1.0
          </span>
        </div>
      </div>
    </SceneFade>
  );
};
