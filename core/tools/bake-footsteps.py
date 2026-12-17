"""Generate two original, quiet footstep samples without outside recordings."""
import math
from pathlib import Path
import random
import struct
import sys
import wave

rate = 44100
for name, ms, freq, seed in (("wood", 104, 186, 651), ("stone", 82, 355, 652)):
    rng = random.Random(seed)
    slow = 0.
    pcm = []
    for i in range(round(rate*ms/1000)):
        t = i/rate
        noise = rng.uniform(-1,1)
        slow += .09*(noise-slow)
        thump = math.sin(math.tau*freq*t)
        if name == "wood":
            y = .28*(thump+.33*math.sin(math.tau*422*t))*math.exp(-40*t) + .25*slow*math.exp(-44*t)
        else:
            y = .25*thump*math.exp(-63*t) + .38*(noise-slow)*math.exp(-89*t)
        e=min(1.,t/.003,(ms/1000-t)/.014)
        pcm.append(round(32767*y*e))
    with wave.open(str(Path(sys.argv[1])/(name+".wav")), "wb") as w:
        w.setparams((1,2,rate,0,"NONE","not compressed"))
        w.writeframes(struct.pack(f"<{len(pcm)}h",*pcm))
