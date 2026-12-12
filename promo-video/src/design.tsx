import React from 'react';
import {interpolate, useCurrentFrame} from 'remotion';

export const COLORS = {
  bg: '#000000',
  card: '#0A0D16',
  elevated: '#121726',
  glass: 'rgba(15, 20, 34, 0.78)',
  border: '#1F293D',
  hairline: 'rgba(139, 147, 255, 0.22)',
  indigo: '#8B93FF',
  deepIndigo: '#5658E8',
  teal: '#2DD4BF',
  cyan: '#38BDF8',
  amber: '#FBBF24',
  coral: '#FB7185',
  textPrimary: '#F1F5F9',
  textSecondary: '#94A3B8',
  textMuted: '#64748B',
};

export const FONTS = {
  serif: '"Noto Serif CJK SC", "Liberation Serif", Georgia, serif',
  sans: '"Noto Sans CJK SC", "Liberation Sans", -apple-system, sans-serif',
  mono: '"Noto Sans Mono CJK SC", "DejaVu Sans Mono", monospace',
};

export const NocturnalBackdrop: React.FC<{
  accent?: string;
  accentX?: string;
  accentY?: string;
  intensity?: number;
}> = ({
  accent = COLORS.indigo,
  accentX = '50%',
  accentY = '45%',
  intensity = 0.16,
}) => {
  const frame = useCurrentFrame();
  const breathe = 0.88 + 0.12 * Math.sin((frame / 30) * Math.PI * 0.5);

  return (
    <div
      style={{
        position: 'absolute',
        inset: 0,
        backgroundColor: COLORS.bg,
        overflow: 'hidden',
      }}
    >
      {/* Subtle architectural breathing glow */}
      <div
        style={{
          position: 'absolute',
          inset: '-10%',
          background: `radial-gradient(circle at ${accentX} ${accentY}, ${accent} 0%, transparent 56%)`,
          opacity: intensity * breathe,
          filter: 'blur(36px)',
        }}
      />
      {/* Ultra-fine 80px architectural dot grid */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          backgroundImage:
            'radial-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px)',
          backgroundSize: '64px 64px',
          opacity: 0.55,
        }}
      />
      {/* Subtle vignette */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse at center, transparent 48%, rgba(0,0,0,0.78) 100%)',
        }}
      />
    </div>
  );
};

export const SceneFade: React.FC<{
  durationInFrames: number;
  fadeInFrames?: number;
  fadeOutFrames?: number;
  children: React.ReactNode;
}> = ({durationInFrames, fadeInFrames = 18, fadeOutFrames = 18, children}) => {
  const frame = useCurrentFrame();
  const opacityIn = interpolate(frame, [0, fadeInFrames], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const opacityOut = interpolate(
    frame,
    [durationInFrames - fadeOutFrames, durationInFrames],
    [1, 0],
    {
      extrapolateLeft: 'clamp',
      extrapolateRight: 'clamp',
    },
  );
  return (
    <div
      style={{
        position: 'absolute',
        inset: 0,
        opacity: Math.min(opacityIn, opacityOut),
      }}
    >
      {children}
    </div>
  );
};
