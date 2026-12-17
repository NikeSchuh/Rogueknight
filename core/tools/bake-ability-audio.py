"""Generate the original T117 combat Foley (fixed 24 kHz mono PCM)."""
import math
import random
import struct
import wave
from pathlib import Path

R = 24000
TAU = math.tau
O = Path(__file__).resolve().parents[1] / "src/main/resources/audio/combat"

def save(name, millis, make, seed):
    rng = random.Random(seed)
    n = R * millis // 1000
    data = []
    lp = 0.0
    for i in range(n):
        t = i / R
        w = rng.uniform(-1, 1)
        lp += .31 * (w - lp)
        x = make(t, w, lp)
        if name != "bow-tension-loop":
            x *= min(1., i / 33, (n-i-1) / 96)
        data.append(round(max(-.98, min(.98, x)) * 32767))
    with wave.open(str(O / f"{name}.wav"), "wb") as file:
        file.setparams((1, 2, R, 0, "NONE", "not compressed"))
        file.writeframes(struct.pack(f"<{n}h", *data))

def wave_at(f, t):
    return math.sin(TAU*f*t)

def chirp(t, floor, delta, k):
    return math.sin(TAU * (floor*t + delta*(1.-math.exp(-k*t))/k))

save("bow-release", 190, lambda t,w,l:
     .52*math.exp(-27*t)*(.67*chirp(t, 121, 190, 33) + .21*wave_at(510,t) + .17*wave_at(893,t))
     + .36*math.exp(-150*t)*(w-l) + .16*math.exp(-55*t)*l, 11701)
save("spell-release", 280, lambda t,w,l:
     .48*(1.-math.exp(-95*t))*math.exp(-11*t)*
     (.47*chirp(t, 413, 260, 8) + .25*chirp(t, 622, 393, 8) + .16*wave_at(1393,t) + .09*wave_at(1920,t))*
     (.83+.17*wave_at(21,t)) + .16*math.exp(-26*t)*l, 11702)

def click(u, w, l, bass, decay):
    if u < 0:
        return 0.
    return (.52*(w-l)*math.exp(-decay*2*u)+.35*wave_at(bass,u)*math.exp(-decay*u)
            +.14*wave_at(bass*2.83,u)*math.exp(-decay*.82*u))

save("spring-arm", 100, lambda t,w,l:
     .60*click(t,w,l,730,125)+.46*click(t-.032,w,l,495,105), 11703)
save("spring-snap", 150, lambda t,w,l:
     .72*click(t,w,l,1020,93)+.45*click(t-.020,w,l,338,62)
     +.25*math.exp(-23*t)*chirp(t,268,220,15), 11704)

# .5s covers an integral number of cycles for every oscillator, including the AM envelope.
save("bow-tension-loop", 500, lambda t,w,l:
     (.62+.33*wave_at(6,t)+.04*wave_at(18,t))*
     (.29*wave_at(104,t)+.19*wave_at(238,t)+.07*wave_at(294,t)+.045*wave_at(426,t)+.02*wave_at(492,t)), 11705)
