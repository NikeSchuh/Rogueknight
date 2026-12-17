"""Generate scene-local T124 storyboard plates and bell. Run at repo root with Pillow."""
from pathlib import Path
import math
import random
import struct
import wave
from PIL import Image, ImageDraw, ImageOps

assets = Path("core/src/main/resources")
out = assets / "cinematics/nightmare"
out.mkdir(exist_ok=True, parents=True)
original = Image.open(assets / "title/hearth.png").convert("RGB").resize((320, 180), Image.Resampling.NEAREST)
cold = ImageOps.colorize(ImageOps.grayscale(original), "#090d18", "#839ebf")
d = ImageDraw.Draw(cold)
d.polygon([(18,128),(24,121),(30,124),(34,117),(42,122),(48,118),(60,123),(65,129)], fill="#222b3c")
d.line([(24,128),(55,128)], fill="#526172")
d.line([(32,126),(45,126)], fill="#313b4b")
def save(img, name):
    img.save(out / (name + ".png"), optimize=True)

def elin(d, x, y, reach=False):
    def p(points, fill):
        d.polygon([(x+a,y+b) for a,b in points], fill)
    p([(-5,1),(-14,28),(10,28),(5,5)], "#1c2942")
    p([(-3,4),(-10,26),(2,26),(2,8)], "#37506e")
    p([(-6,-11),(2,-13),(8,-8),(8,3),(4,7),(-8,7),(-9,-5)], "#8a382f")
    p([(-5,-10),(2,-11),(5,-7),(0,-6),(-3,1),(-7,1)], "#c0694b")
    p([(1,-7),(7,-6),(7,-1),(4,1),(0,-1)], "#f0bf9c")
    if reach:
        p([(-5,7),(-14,5),(-19,1),(-20,4),(-15,10),(-5,12)], "#668194")
        d.point((x-20,y+2), fill="#e9b38e")

def veyr(d, x, y, seize=False):
    def p(points, fill):
        d.polygon([(x+a,y+b) for a,b in points], fill)
    p([(-5,0),(-19,9),(-26,38),(19,38),(15,12),(6,2)], "#0b111c")
    p([(-4,3),(-16,11),(-20,33),(-13,31),(-10,14)], "#2b384d")
    p([(-8,-14),(-6,-20),(5,-20),(9,-14),(7,-6),(3,-3),(-5,-4),(-9,-9)], "#11141d")
    p([(-8,-14),(-6,-19),(4,-19),(7,-16),(-5,-16),(-7,-12)], "#8190a3")
    d.line([(x-7,y-12),(x-4,y-12)], fill="#b5d4de")
    d.line([(x+1,y-12),(x+4,y-12)], fill="#b5d4de")
    if seize:
        p([(-14,10),(-30,13),(-48,3),(-50,5),(-32,18),(-17,15)], "#43536b")
        d.line([(x-49,y+4),(x-54,y+4),(x-55,y+7)], fill="#9ea8b5")

save(cold, "01-ash")
im=cold.copy(); d=ImageDraw.Draw(im); elin(d,108,100); veyr(d,192,87); save(im,"02-offer")
im=cold.copy(); d=ImageDraw.Draw(im); elin(d,115,98,True); veyr(d,164,92,True); save(im,"03-seizure")
im=cold.copy(); d=ImageDraw.Draw(im); elin(d,119,97,True); veyr(d,168,88,True)
d.line([(104,102),(92,111),(94,114),(89,120)], fill="#b6494d")
save(im,"04-thread")
im=Image.new("RGB",(320,180),"#0d1320"); d=ImageDraw.Draw(im)
d.rectangle((152,22,166,45), fill="#36415b")
d.polygon([(154,41),(165,41),(175,58),(175,89),(185,102),(185,110),(135,110),(135,102),(144,89),(144,58)], fill="#535f77")
d.line([(141,102),(179,102)],fill="#899ab0",width=2)
d.ellipse((154,110,166,121),fill="#91a2bc")
save(im,"05-second-stroke")
im=original.copy(); d=ImageDraw.Draw(im)
d.polygon([(79,133),(134,133),(153,153),(99,153)], fill="#493238")
d.polygon([(77,116),(94,116),(105,133),(87,137),(77,130)], fill="#695a50")
d.polygon([(82,131),(134,131),(151,148),(98,148)],fill="#663744")
d.line([(98,152),(150,152)], fill="#a46957")
save(im,"06-waking")

rng = random.Random(124)
with wave.open(str(out / "iron-bell.wav"), "wb") as file:
    rate = 22050
    file.setparams((1, 2, rate, 0, "NONE", "not compressed"))
    frames = bytearray()
    for n in range(rate * 6 // 5):
        t = n / rate
        tap = min(1.0, t / .004) * min(1.0, (1.2-t) / .09)
        sample = tap * (
            .32*math.sin(math.tau*187*t)*math.exp(-3.2*t) +
            .22*math.sin(math.tau*321*t)*math.exp(-3.8*t) +
            .15*math.sin(math.tau*502*t)*math.exp(-6.0*t) +
            .09*math.sin(math.tau*802*t)*math.exp(-9.0*t) +
            .012*rng.uniform(-1,1)*math.exp(-90*t))
        frames.extend(struct.pack("<h",round(32767 * sample)))
    file.writeframes(frames)
