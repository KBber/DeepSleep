import React from 'react';
import {AbsoluteFill, Audio, Sequence, staticFile} from 'remotion';
import {Act1Intro} from './scenes/Act1Intro';
import {Act2Privacy} from './scenes/Act2Privacy';
import {Act3MonitorShowcase} from './scenes/Act3MonitorShowcase';
import {Act4MorningClarity} from './scenes/Act4MorningClarity';
import {Act5Outro} from './scenes/Act5Outro';

export const DeepSleepPromo: React.FC = () => {
  return (
    <AbsoluteFill style={{backgroundColor: '#000000'}}>
      <Audio src={staticFile('ambient.wav')} volume={0.92} />

      {/* Act 1: 0.0s - 5.5s (frames 0..165) */}
      <Sequence from={0} durationInFrames={165}>
        <Act1Intro durationInFrames={165} />
      </Sequence>

      {/* Act 2: 5.5s - 11.5s (frames 165..345) */}
      <Sequence from={165} durationInFrames={180}>
        <Act2Privacy durationInFrames={180} />
      </Sequence>

      {/* Act 3: 11.5s - 19.5s (frames 345..585) */}
      <Sequence from={345} durationInFrames={240}>
        <Act3MonitorShowcase durationInFrames={240} />
      </Sequence>

      {/* Act 4: 19.5s - 26.5s (frames 585..795) */}
      <Sequence from={585} durationInFrames={210}>
        <Act4MorningClarity durationInFrames={210} />
      </Sequence>

      {/* Act 5: 26.5s - 32.0s (frames 795..960) */}
      <Sequence from={795} durationInFrames={165}>
        <Act5Outro durationInFrames={165} />
      </Sequence>
    </AbsoluteFill>
  );
};
