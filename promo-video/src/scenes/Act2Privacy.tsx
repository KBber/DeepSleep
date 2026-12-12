import React from 'react';
import {interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {COLORS, FONTS, NocturnalBackdrop, SceneFade} from '../design';

const PILLS = [
  {label: 'ZERO INTERNET PERMISSION', sub: '无联网权限'},
  {label: 'NO CLOUD · NO ACCOUNTS', sub: '零云端上传'},
  {label: '100% ON-DEVICE NEURAL AI', sub: '全端侧推理'},
];

export const Act2Privacy: React.FC<{durationInFrames: number}> = ({
  durationInFrames,
}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const emblemScale = spring({
    frame: Math.max(0, frame - 8),
    fps,
    config: {damping: 20, stiffness: 70},
  });

  const headlineOpacity = interpolate(frame, [16, 44], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const headlineY = interpolate(frame, [16, 46], [24, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const zhOpacity = interpolate(frame, [38, 66], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const orbitAngle = (frame / fps) * 24;

  return (
    <SceneFade durationInFrames={durationInFrames} fadeInFrames={20} fadeOutFrames={20}>
      <NocturnalBackdrop accent={COLORS.teal} accentX="50%" accentY="36%" intensity={0.18} />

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
        {/* Minimalist On-Device Privacy Shield Emblem */}
        <div
          style={{
            marginBottom: 42,
            transform: `scale(${0.85 + 0.15 * emblemScale})`,
            opacity: emblemScale,
          }}
        >
          <svg width={136} height={136} viewBox="0 0 136 136">
            <defs>
              <linearGradient id="shieldGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor={COLORS.teal} stopOpacity="0.95" />
                <stop offset="100%" stopColor={COLORS.indigo} stopOpacity="0.85" />
              </linearGradient>
            </defs>
            <circle
              cx={68}
              cy={68}
              r={62}
              fill="rgba(45, 212, 191, 0.05)"
              stroke={COLORS.teal}
              strokeOpacity={0.28}
              strokeWidth={1}
              strokeDasharray="4 6"
              transform={`rotate(${orbitAngle} 68 68)`}
            />
            <path
              d="M68 24 L102 38 V66 C102 89 87 106 68 113 C49 106 34 89 34 66 V38 L68 24 Z"
              fill="rgba(10, 13, 22, 0.9)"
              stroke="url(#shieldGrad)"
              strokeWidth={2.2}
            />
            {/* Minimalist local chip core inside shield */}
            <rect
              x={55}
              y={54}
              width={26}
              height={26}
              rx={5}
              fill="rgba(45, 212, 191, 0.14)"
              stroke={COLORS.teal}
              strokeWidth={1.6}
            />
            <circle cx={68} cy={67} r={4.5} fill={COLORS.teal} />
          </svg>
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 62,
            fontWeight: 400,
            color: COLORS.textPrimary,
            letterSpacing: '-0.015em',
            opacity: headlineOpacity,
            transform: `translateY(${headlineY}px)`,
          }}
        >
          Your bedroom is not a cloud server.
        </div>

        <div
          style={{
            fontFamily: FONTS.serif,
            fontSize: 30,
            fontWeight: 300,
            color: COLORS.textSecondary,
            letterSpacing: '0.16em',
            marginTop: 18,
            opacity: zhOpacity,
          }}
        >
          卧室，不应属于云端。
        </div>

        {/* Hairline Architectural Spec Pills */}
        <div
          style={{
            display: 'flex',
            gap: 24,
            marginTop: 56,
          }}
        >
          {PILLS.map((pill, idx) => {
            const p = spring({
              frame: Math.max(0, frame - (64 + idx * 12)),
              fps,
              config: {damping: 22, stiffness: 85},
            });
            return (
              <div
                key={pill.label}
                style={{
                  opacity: p,
                  transform: `translateY(${(1 - p) * 20}px)`,
                  backgroundColor: COLORS.card,
                  border: `1px solid ${COLORS.border}`,
                  borderRadius: 16,
                  padding: '18px 28px',
                  display: 'flex',
                  flexDirection: 'column',
                  alignItems: 'center',
                  gap: 6,
                  minWidth: 270,
                }}
              >
                <span
                  style={{
                    fontFamily: FONTS.mono,
                    fontSize: 13,
                    letterSpacing: '0.12em',
                    color: COLORS.teal,
                    fontWeight: 600,
                  }}
                >
                  {pill.label}
                </span>
                <span
                  style={{
                    fontFamily: FONTS.sans,
                    fontSize: 15,
                    color: COLORS.textSecondary,
                  }}
                >
                  {pill.sub}
                </span>
              </div>
            );
          })}
        </div>
      </div>
    </SceneFade>
  );
};
