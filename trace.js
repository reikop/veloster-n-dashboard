'use strict';
const sampleDrive = (() => {
  // Closed 30-second trace. Ease the tachometer through each simulated shift.
  const speeds = [
    68, 76, 88, 101, 114, 119, 128, 139, 149, 153, 151, 143, 128, 111, 94, 83, 79, 82, 92, 103, 114, 119, 128,
    134, 130, 118, 103, 89, 76, 69, 68,
  ];
  const shifts = [
    [0, 3],
    [4.25, 4],
    [8.4, 5],
    [12.2, 4],
    [14, 3],
    [20.25, 4],
    [26.5, 3],
  ];
  const rpmPerKmh = [0, 116, 75, 53, 40, 32, 27];

  function sample(t) {
    const i = Math.min(Math.floor(t), 29),
      f = t - i,
      diff = speeds[i + 1] - speeds[i];
    const speed = speeds[i] + f * diff;
    let shift = 0;
    while (shift + 1 < shifts.length && shifts[shift + 1][0] <= t) shift++;
    const [start, gear] = shifts[shift];
    const alpha = Math.min(1, (t - start) / 0.29);
    const from = shift ? shifts[shift - 1][1] : gear;
    const rpm = speed * (rpmPerKmh[from] * (1 - alpha) + rpmPerKmh[gear] * alpha);
    const phase = (t * Math.PI) / 15;
    const throttle =
      Math.max(0, Math.min(98, 30 + 65 * Math.sin(phase * 2 + 0.95) + 5 * Math.cos(phase * 5))) *
      (shift ? alpha : 1);
    const boost = Math.max(0, (throttle - 16) / 69) * (rpm / 5400) ** 0.8;
    return {
      speed: Math.round(speed),
      rpm: Math.round(rpm),
      gear,
      throttle: Math.round(throttle),
      oil: Math.round(98 - 3 * Math.cos(phase)),
      water: Math.round(90 + 2 * Math.sin(phase - 0.1)),
      boost,
      brake: Math.max(0, -diff * 4),
      intake: Math.round(30 - 4 * Math.sin(phase * 2)),
      t,
    };
  }

  return sample;
})();
