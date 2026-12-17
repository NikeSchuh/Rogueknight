"""Generate original Rogueknight combat SFX. No recordings or third-party samples."""
import math
from pathlib import Path
import random
import struct
import sys
import wave

rate = 44100
tau = math.tau
out = Path(sys.argv[1])
durations = {'sword': .19, 'impact': .16, 'dodge': .23, 'hurt': .25}

for number, (cue, duration) in enumerate(durations.items()):
    rng = random.Random(6400 + number)
    slow_noise = softer_noise = 0.
    pcm = []
    for i in range(round(rate * duration)):
        t = i / rate
        noise = rng.uniform(-1, 1)
        slow_noise += .071 * (noise - slow_noise)
        softer_noise += .006 * (noise - softer_noise)
        if cue == 'sword':
            bell = math.sin(tau * (1480*t - 1600*t*t)) + .35 * math.sin(tau * (2250*t - 700*t*t))
            wind = .43 * (noise - slow_noise) * math.exp(-((t-.034)/.034)**2)
            signal = wind + .24 * bell * math.exp(-24*t)
        elif cue == 'impact':
            clank = math.sin(tau * 1790*t) * math.exp(-59*t)
            knock = math.sin(tau * (175*t - 360*t*t)) * math.exp(-31*t)
            signal = .32*clank + .41*knock + .18*(noise - slow_noise)*math.exp(-72*t)
        elif cue == 'dodge':
            whoosh = slow_noise - softer_noise
            pulse = .38 * math.sin(tau * (340*t - 510*t*t))
            signal = (1.1 * whoosh + pulse) * math.exp(-((t-.052)/.052)**2)
        else:
            body = math.sin(tau * (146*t - 190*t*t)) + .26 * math.sin(tau * (270*t-220*t*t))
            signal = .55 * body * math.exp(-12*t) + .38 * (slow_noise - softer_noise) * math.exp(-20*t)
        fade = min(1., t/.005, (duration-t)/.018)
        pcm.append(round(max(-.92, min(.92, signal*fade))*32767))
    with wave.open(str(out/f'{cue}.wav'), 'wb') as audio:
        audio.setparams((1,2,rate,0,'NONE','not compressed'))
        audio.writeframes(struct.pack(f'<{len(pcm)}h',*pcm))
