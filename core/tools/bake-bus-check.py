"""Generate original, quiet 44.1 kHz mono PCM test cues for the four buses."""
from pathlib import Path
import math
import random
import struct
import sys
import wave

out = Path(sys.argv[1])
rate = 44100
rng = random.Random(6202)
tau = math.tau
for name in ("music", "ambience", "interface", "combat", "boss-warning"):
    samples = []
    for i in range(round(rate * .44)):
        t = i / rate
        if name == "music":
            amp = .14 * (math.sin(tau * 220*t) + .36 * math.sin(tau * 330*t)) * math.exp(-3*t)
        elif name == "ambience":
            amp = .15 * math.sin(tau * 145*t) * (.5 + .35 * math.sin(tau * 7*t))
            amp += .035 * rng.uniform(-1, 1)
        elif name == "interface":
            amp = .19 * math.sin(tau * (880*t + 640*t*t)) * math.exp(-11*t)
        elif name == "boss-warning":
            phase = tau * (640*t + 140*t*t)
            amp = .24 * (math.sin(phase) + .27 * math.sin(2*phase)) * math.exp(-2.2*t)
        else:
            amp = (.21 * math.sin(tau * (105*t - 62*t*t)) + .07 * rng.uniform(-1, 1)) * math.exp(-8*t)
        envelope = min(1, t/.018, (.44-t)/.048) if name == "boss-warning" else min(1, t/.012, (.44-t)/.032)
        samples.append(round(amp * envelope * 32767))
    with wave.open(str(out / f"{name}.wav"), "wb") as w:
        w.setparams((1, 2, rate, 0, "NONE", "not compressed"))
        w.writeframes(struct.pack(f"<{len(samples)}h", *samples))
