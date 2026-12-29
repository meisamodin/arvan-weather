# The forecast radar as a short video (radar_anim.mp4) for the V2Fall bot to post in groups:
# the radar frames of the next 48 h one after another, with the same moving weather as the app —
# rain falling by strength, snow drifting, lightning at the bolts, wind streaks — from fx_HHH.json.
# usage: python3 radar_anim.py OUTDIR
import sys, os, json, math, random, subprocess, shutil
from PIL import Image, ImageDraw, ImageFilter

OUT = sys.argv[1]
W = 720                     # output width (even); height follows the frames
SUB = 9                     # frames drawn per forecast step
FADE = 4                    # of them, the last ones cross-fade into the next step
FPS = 12
MAXH = int(os.environ.get('ANIM_MAXH', 48))

import datetime as dt
idx = json.load(open(os.path.join(OUT, 'index.json')))
# start from now, not from the model run (the run is hours old when the maps are made): past frames are not a forecast
try:
    run_t = dt.datetime.strptime(idx['run'], '%Y-%m-%dT%HZ').replace(tzinfo=dt.timezone.utc)
    H0 = max(0, (dt.datetime.now(dt.timezone.utc) - run_t).total_seconds() / 3600 - 1.5)
except Exception:
    H0 = 0
if os.environ.get('ANIM_H0'): H0 = float(os.environ['ANIM_H0'])
ALL = [h for h in idx.get('radar_steps', []) if h > H0 and os.path.exists(os.path.join(OUT, f'radar_{h:03d}.jpg'))]
VARIANTS = [12, 24, MAXH]          # the bot picks the shortest that covers what was asked («باران ۱۰ ساعت آینده» → 12)
random.seed(7)

def load(h):
    im = Image.open(os.path.join(OUT, f'radar_{h:03d}.jpg')).convert('RGB')
    H = round(im.height * W / im.width / 2) * 2
    im = im.resize((W, H), Image.LANCZOS)
    try: fx = json.load(open(os.path.join(OUT, f'fx_{h:03d}.json')))
    except Exception: fx = None
    return im, fx

class Field:
    def __init__(self, fx, w, h):
        self.ok = bool(fx)
        if not self.ok: return
        b0, b1, b2, b3 = fx['bb']; x0, x1, y0, y1 = fx['box']
        self.L, self.T, self.R, self.B = b0 * w, b1 * h, b2 * w, b3 * h
        self.X = lambda lo: self.L + (lo - x0) / (x1 - x0) * (self.R - self.L)
        self.Y = lambda la: self.T + (y1 - la) / (y1 - y0) * (self.B - self.T)
        self.cw = fx['cell'] / (x1 - x0) * (self.R - self.L); self.ch = fx['cell'] / (y1 - y0) * (self.B - self.T)
        self.cells = []; tot = 0
        for r, row in enumerate(fx['g']):
            for c, q in enumerate(row):
                if q == '0': continue
                sn = q < 'a'; lv = ord(q) - (64 if sn else 96)
                tot += [0, 1, 2.4, 4.2, 6][lv]
                self.cells.append((tot, self.X(x0 + c * fx['cell']), self.Y(y1 - r * fx['cell']), sn, lv))
        self.tot = tot
        self.w = fx.get('w') or []; self.wc = fx.get('wcell', 1.0)
        self.wx = (self.R - self.L) * self.wc / (x1 - x0); self.wy = (self.B - self.T) * self.wc / (y1 - y0)
        self.bolts = [(self.X(b[0]), self.Y(b[1]), b[2] if len(b) > 2 else .5) for b in fx.get('b', [])]
    def pick(self):
        r = random.random() * self.tot; lo, hi = 0, len(self.cells) - 1
        while lo < hi:
            m = (lo + hi) // 2
            if self.cells[m][0] < r: lo = m + 1
            else: hi = m
        return self.cells[lo]
    def wind(self, x, y):
        if not self.w: return 0, 0
        c = min(len(self.w[0]) - 1, max(0, int((x - self.L) / self.wx))); r = min(len(self.w) - 1, max(0, int((y - self.T) / self.wy)))
        return self.w[r][c]

def spawn(F, p, init=False):
    _, x, y, sn, lv = F.pick()
    off = random.random() * F.ch * (1 if init else .3)   # each drop stays inside its own cell: drawn only where the model has rain
    p.update(k='s' if sn else 'r', lv=lv, cx=x, x=x + random.random() * F.cw, y=y + off, life=F.ch - off, d=0, ph=random.random() * 6.28)

def particles(F):
    if not F.ok or not F.cells: return []
    P = [{} for _ in range(min(700, int(F.tot * 2.6)))]
    for p in P: spawn(F, p, True)
    return P

def draw(base, F, P, t, flashes):
    im = base.copy()
    if not F.ok: return im
    lay = Image.new('RGBA', im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(lay)
    sc = (F.R - F.L) / 1000 * 1.5
    for p in P:
        u, _ = F.wind(p['x'], p['y'])
        if p['k'] == 'r':
            vy = (2.2 + p['lv'] * .9) * sc * 1.6; vx = u * .05 * sc * 1.6
            p['x'] += vx; p['y'] += vy; p['d'] += vy
            L = (3 + p['lv'] * 1.6) * sc
            a = int(255 * (.38 + p['lv'] * .1)); col = (191, 219, 254, a) if p['lv'] > 2 else (224, 242, 254, a)
            d.line([(p['x'], p['y']), (p['x'] - vx * L / vy, p['y'] - L)], fill=col, width=2 if p['lv'] > 2 else 1)
        else:
            p['ph'] += .3; vy = (.35 + p['lv'] * .12) * sc * 1.6
            p['x'] += (math.sin(p['ph']) * .5 + u * .03) * sc; p['y'] += vy; p['d'] += vy
            rr = (.8 + p['lv'] * .3) * max(1, sc)
            d.ellipse([p['x'] - rr, p['y'] - rr, p['x'] + rr, p['y'] + rr], fill=(255, 255, 255, int(255 * (.6 + p['lv'] * .08))))
        if p['d'] > p['life'] or not (p['cx'] <= p['x'] <= p['cx'] + F.cw): spawn(F, p)
    # lightning: a glow and a jagged stroke
    for (x, y, s) in F.bolts:
        if random.random() < .07 + s * .05: flashes.append([x, y, s, 0])
    keep = []
    for f in flashes:
        x, y, s, a = f; e = 1 - a / 4
        if e <= 0: continue
        R = (22 + s * 26) * sc
        for k in range(6, 0, -1):
            rr = R * k / 6
            d.ellipse([x - rr, y - rr, x + rr, y + rr], fill=(255, 245, 200, int(40 * e * (1 - k / 7))))
        if a < 2:
            pts = [(x, y - R * .9)]; rx, ry = pts[0]
            for _ in range(6):
                rx += (random.random() - .5) * 10 * sc; ry += R * .16; pts.append((rx, ry))
            d.line(pts, fill=(255, 255, 255, int(240 * (1 - a / 2))), width=2)
        f[3] += 1; keep.append(f)
    flashes[:] = keep
    lay = lay.crop((int(F.L), int(F.T), int(F.R), int(F.B)))
    im.paste(lay, (int(F.L), int(F.T)), lay)
    return im

def make(steps, span):
    sub = max(SUB, int(100 / len(steps)))   # short spans play slower, so the video is at least ~8 s
    tmp = os.path.join('/tmp', 'radar_anim'); shutil.rmtree(tmp, ignore_errors=True); os.makedirs(tmp)
    n = 0; flashes = []
    prev = None
    for i, h in enumerate(steps):
        base, fx = load(h)
        F = Field(fx, *base.size); P = particles(F)
        nxt = load(steps[i + 1])[0] if i + 1 < len(steps) else None
        reps = sub * (2 if i == 0 else 1)          # hold the first frame a little longer
        for j in range(reps):
            fr = draw(base, F, P, j, flashes)
            if nxt is not None and j >= reps - FADE:
                fr = Image.blend(fr, nxt, (j - (reps - FADE) + 1) / (FADE + 1))
            fr.save(os.path.join(tmp, f'{n:05d}.jpg'), quality=90); n += 1
    for j in range(sub * 2):                       # and the last one
        fr = draw(base, F, P, j, flashes); fr.save(os.path.join(tmp, f'{n:05d}.jpg'), quality=90); n += 1

    out = os.path.join(OUT, 'radar_anim.mp4' if span == MAXH else f'radar_anim_{span}.mp4')
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-framerate', str(FPS), '-i', os.path.join(tmp, '%05d.jpg'),
                    '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '24', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', '-an', out], check=True)
    print('anim', span, 'h:', n, 'frames', os.path.getsize(out), 'bytes', steps[0], '→', steps[-1], 'h')
    return {'file': os.path.basename(out), 'from': steps[0], 'to': steps[-1], 'hours': span, 'frames': n}

meta = {'run': idx.get('run'), 'h0': round(H0, 1), 'made': dt.datetime.now(dt.timezone.utc).strftime('%Y-%m-%dT%H:%MZ'), 'v': []}
for span in VARIANTS:
    st = [h for h in ALL if h <= H0 + span + 1.5]
    if len(st) >= 3: meta['v'].append(make(st, span))
if meta['v']:
    big = meta['v'][-1]; meta.update({'from': big['from'], 'to': big['to']})
    json.dump(meta, open(os.path.join(OUT, 'radar_anim.json'), 'w'))
else:
    print('anim: not enough radar frames')
