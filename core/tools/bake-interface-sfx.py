"""Generate original low-volume menu sounds (mono PCM, 44.1 kHz)."""
import math
from pathlib import Path
import struct
import sys
import wave

rate = 44100
for name, ms, start, end in (("select", 86, 510, 750), ("cancel", 93, 560, 330), ("failed", 112, 190, 130)):
    duration = ms / 1000
    samples = []
    for i in range(round(rate*duration)):
        t=i/rate
        f = t * start + ((end-start)/(2*duration))*t*t
        phase=math.tau*f
        wobble=1. if name != "failed" else .70+.30*math.cos(math.tau*24*t)
        env=min(1.,t/.004,(duration-t)/.018)*math.exp(-12*t)
        effect=.23*wobble*env*(math.sin(phase)+.28*math.sin(phase*2))
        samples.append(round(effect*32767))
    with wave.open(str(Path(sys.argv[1])/(name+".wav")), "wb") as w:
        w.setparams((1,2,rate,0,"NONE","not compressed"))
        w.writeframes(struct.pack(f"<{len(samples)}h",*samples))
