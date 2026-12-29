"""The V2Fall radar's scorecard (owner, 29 Dec: «دقیق باشه تا بشه مرجع»).

Every 3 hours: what Iran's airports really reported (METAR: rain, drizzle, snow, showers, thunder) in the 3 hours
that just ended, against what the radar forecast for those 3 hours (stn_fc.json of the latest maps, branch
v2fall-maps) — the mix and each model alone (IFS, AIFS, GFS), and the thunder bolts. Counts are kept by day and by
lead time; summary.json gives the last 7 days: how many rains the radar caught (POD), how many of its rains were
false (FAR), the critical success index (CSI) and plain agreement.
usage: python verify.py <work dir with the v2fall-verify branch checked out>
"""
import os, sys, json, re, datetime as dt, urllib.request

D = sys.argv[1] if len(sys.argv) > 1 else 'verify'
os.makedirs(D, exist_ok=True)
H = os.path.join(D, 'history.json')
hist = json.load(open(H)) if os.path.exists(H) else {'done': [], 'days': {}}

def get(u, t=60):
    return json.load(urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'V2Fall/1.0'}), timeout=t))

now = dt.datetime.now(dt.timezone.utc)
vt = now.replace(minute=0, second=0, microsecond=0); vt -= dt.timedelta(hours=vt.hour % 3)   # the 3-hour window that just ended
if (now - vt).total_seconds() < 50 * 60: vt -= dt.timedelta(hours=3)                          # give late reports time to arrive
key = vt.strftime('%Y-%m-%dT%HZ')
if key in hist['done']:
    print('already scored', key); sys.exit(0)

fc = get('https://raw.githubusercontent.com/meisamodin/arvan-weather/v2fall-maps/stn_fc.json?t=%d' % now.timestamp())
run = dt.datetime.strptime(fc['run'], '%Y-%m-%dT%HZ').replace(tzinfo=dt.timezone.utc)
h = int((vt - run).total_seconds() // 3600)
if h < 3 or h > 72 or h % 3:
    print('no forecast frame for', key, 'run', fc['run'], 'h', h); sys.exit(0)
lead = '0-24' if h <= 24 else '24-48' if h <= 48 else '48-72'

M = get('https://aviationweather.gov/api/data/metar?bbox=24,43.5,40.5,64&hours=5&format=json')
WET = re.compile(r'(?<![A-Z])(?:[-+]|VC)?(?:SH|TS|FZ)?(?:RA|DZ|SN|SG|PL|GR|GS|UP)')
obs = {}
for m in M:
    k = m.get('icaoId'); t = m.get('obsTime') or 0
    if not k: continue
    try: ot = dt.datetime.fromtimestamp(int(t), dt.timezone.utc)
    except Exception: continue
    if not (vt - dt.timedelta(hours=3) < ot <= vt + dt.timedelta(minutes=10)): continue
    wx = ' '.join(x for x in str(m.get('wxString') or '').split() if not x.startswith('VC') and not x.startswith('RE'))
    o = obs.setdefault(k, {'n': 0, 'wet': False, 'ts': False}); o['n'] += 1
    if WET.search(wx): o['wet'] = True
    if 'TS' in wx: o['ts'] = True

cols = fc['cols']; day = vt.strftime('%Y-%m-%d')
DAY = hist['days'].setdefault(day, {})
n = 0
for k, s in fc['st'].items():
    o = obs.get(k)
    if not o or o['n'] < 2: continue   # a station that reported once or not at all in the window says too little
    f = s['f'].get(str(h))
    if not f: continue
    n += 1
    for i, name in enumerate(cols):
        if name == 'bolt' or i >= len(f): continue
        v = f[i]
        if v is None: continue
        c = DAY.setdefault(lead, {}).setdefault(name, [0, 0, 0, 0])   # hit, miss, false alarm, correct no
        w = v >= 0.1
        c[0 if (w and o['wet']) else 1 if (o['wet'] and not w) else 2 if w else 3] += 1
    t = DAY.setdefault(lead, {}).setdefault('bolt', [0, 0, 0, 0])
    b = bool(f[cols.index('bolt')])
    t[0 if (b and o['ts']) else 1 if (o['ts'] and not b) else 2 if b else 3] += 1

hist['done'] = (hist['done'] + [key])[-400:]
for d in sorted(hist['days'])[:-60]: del hist['days'][d]
json.dump(hist, open(H, 'w'), separators=(',', ':'))
print('scored', key, 'h', h, 'stations', n)

# the last 7 days, every lead together and by lead
def score(c):
    a, b, f, z = c; tot = a + b + f + z
    return {'n': tot, 'wet_obs': a + b, 'pod': round(a / (a + b), 3) if a + b else None, 'far': round(f / (a + f), 3) if a + f else None,
            'csi': round(a / (a + b + f), 3) if a + b + f else None, 'acc': round((a + z) / tot, 3) if tot else None}
days = sorted(hist['days'])[-7:]
S = {'at': now.strftime('%Y-%m-%dT%H:%MZ'), 'days': len(days), 'from': days[0] if days else '', 'models': {}, 'lead': {}}
for name in cols:
    tot = [0, 0, 0, 0]
    for d in days:
        for L, by in hist['days'][d].items():
            c = by.get(name)
            if c:
                tot = [x + y for x, y in zip(tot, c)]
                S['lead'].setdefault(L, {}).setdefault(name, [0, 0, 0, 0])
                S['lead'][L][name] = [x + y for x, y in zip(S['lead'][L][name], c)]
    S['models'][name] = score(tot)
S['lead'] = {L: {k: score(v) for k, v in by.items()} for L, by in S['lead'].items()}
json.dump(S, open(os.path.join(D, 'summary.json'), 'w'), ensure_ascii=False, indent=1)
print(json.dumps(S['models'], ensure_ascii=False))
