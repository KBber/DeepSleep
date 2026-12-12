import React from 'react';
import {Composition} from 'remotion';
import {DeepSleepPromo} from './DeepSleepPromo';

export const RemotionRoot: React.FC = () => {
  return (
    <Composition
      id="DeepSleepPromo"
      component={DeepSleepPromo}
      durationInFrames={960}
      fps={30}
      width={1920}
      height={1080}
    />
  );
};
