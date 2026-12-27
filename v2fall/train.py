"""V2Fall model trainer — Arvan Weather's own forecast.

Every night it learns, for each weather station in Iran, how to mix the world's models into one forecast that is
closer to what really happened there:
  • truth   = hourly observations of Iran's synoptic stations (Meteostat bulk data); ERA5 where a station has no data
  • inputs  = the same hours as forecast by every model Open-Meteo keeps an archive of (historical forecast API)
  • learn   = per station and variable: each model's own bias removed (by hour of day for temperature), then weights
              from the recent errors (inverse MSE, shrunk toward equal weights so one lucky week can't dominate),
              checked on the last third of the window that the training never saw
  • output  = weights.json on the branch «v2fall-model»: the app applies it to the live forecasts of the same models

Variables: temperature (also heat and cold), precipitation (rain), snowfall, wind speed. Dust comes from CAMS in the app.
"""
import io, gzip, json, math, os, sys, time, datetime as dt, urllib.request, urllib.parse
import numpy as np

OUT = sys.argv[1] if len(sys.argv) > 1 else 'out'
DAYS = int(os.environ.get('DAYS', '45'))
END = dt.date.today() - dt.timedelta(days=2)
START = END - dt.timedelta(days=DAYS - 1)
MODELS = ['ecmwf_ifs025', 'ecmwf_aifs025_single', 'gfs_seamless', 'gfs_graphcast025', 'icon_seamless', 'gem_seamless',
          'ukmo_seamless', 'meteofrance_seamless', 'jma_seamless', 'cma_grapes_global', 'bom_access_global', 'kma_seamless',
          'ncep_aigfs025']
VARS = {'t': 'temperature_2m', 'p': 'precipitation', 's': 'snowfall', 'w': 'wind_speed_10m'}
UA = {'User-Agent': 'ArvanWeather-V2Fall-trainer/1.0 (github.com/meisamodin/arvan-weather)'}


def get(url, tries=4, raw=False):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120) as r:
                b = r.read()
                return b if raw else json.loads(b)
        except Exception as e:
            err = e
            time.sleep(5 * (i + 1))
    raise err


def stations():
    """Iran's stations with recent hourly data (Meteostat's full list); if that list can't be had, a spread of Iran's
    cities with ERA5 as the truth."""
    out = []
    try:
        b = gzip.decompress(get('https://bulk.meteostat.net/v2/stations/full.json.gz', raw=True))
        allst = json.loads(b); ir = [s for s in allst if s.get('country') == 'IR']
        print(len(allst), 'stations in the list,', len(ir), 'in Iran')
        lim = str(END - dt.timedelta(days=20))
        for s in ir:
            inv = (s.get('inventory') or {}).get('hourly') or {}
            end = str(inv.get('end') or '')
            if end and end < lim: continue
            loc = s.get('location') or {}
            if loc.get('latitude') is None: continue
            out.append({'id': s['id'], 'name': (s.get('name') or {}).get('en', s['id']), 'lat': loc['latitude'], 'lon': loc['longitude'], 'elev': loc.get('elevation')})
        if ir and not out: print('inventory sample:', json.dumps(ir[0].get('inventory'))[:300])
    except Exception as e:
        print('station list failed:', e)
    if True:  # also a spread of Iran's cities (about one per 1.5°), ERA5 as their truth: many more places to learn from
        import re
        html = open(os.path.join(os.path.dirname(__file__), '..', 'index.html'), encoding='utf-8').read()
        rows = re.search(r"const IC_RAW='([^']*)'", html).group(1).split(';')
        seen = set()
        for r in rows:
            n, en, pr, la, lo = r.split('|')[:5]
            key = (round(float(la) / 1.5), round(float(lo) / 1.5))
            if key in seen or any(abs(o['lat'] - float(la)) < 0.4 and abs(o['lon'] - float(lo)) < 0.4 for o in out): continue
            seen.add(key); out.append({'id': 'c-' + en, 'name': en, 'lat': float(la), 'lon': float(lo), 'elev': None})
        print('with cities:', len(out), 'places')
    return out


def observations(sid):
    """hourly obs → {iso hour: (temp, prcp, snow-ish, wind km/h)}"""
    if sid.startswith('c-'): return {}
    try:
        b = gzip.decompress(get(f'https://bulk.meteostat.net/v2/hourly/{sid}.csv.gz', raw=True)).decode()
    except Exception:
        return {}
    o = {}
    lo = str(START)
    for line in b.splitlines():
        c = line.split(',')
        if len(c) < 11 or c[0] < lo: continue
        k = c[0] + 'T' + c[1].zfill(2)
        f = lambda x: float(x) if x not in ('', None) else math.nan
        o[k] = (f(c[2]), f(c[5]), math.nan, f(c[8]))  # temp °C, prcp mm, —, wspd km/h
    return o


def forecasts(lat, lon):
    q = {'latitude': lat, 'longitude': lon, 'start_date': str(START), 'end_date': str(END), 'timezone': 'GMT',
         'hourly': ','.join(VARS.values()), 'models': ','.join(MODELS), 'wind_speed_unit': 'kmh'}
    return get('https://historical-forecast-api.open-meteo.com/v1/forecast?' + urllib.parse.urlencode(q))


def era5(lat, lon):
    q = {'latitude': lat, 'longitude': lon, 'start_date': str(START), 'end_date': str(END), 'timezone': 'GMT',
         'hourly': ','.join(VARS.values()), 'models': 'era5_seamless', 'wind_speed_unit': 'kmh'}
    return get('https://archive-api.open-meteo.com/v1/archive?' + urllib.parse.urlencode(q))


def fit(X, y, hours=None, kind='t'):
    """X: (n, M) forecasts, y: (n,) truth. Returns weights, per-model bias (by 8 three-hour bins for temperature),
    and scores on the held-out last third."""
    n, M = X.shape
    ok_m = np.array([np.isfinite(X[:, j]).mean() > 0.6 for j in range(M)])
    good = np.isfinite(y)
    if good.sum() < 72 or ok_m.sum() < 2: return None
    cut = int(np.flatnonzero(good)[int(good.sum() * 0.67)])
    tr = good.copy(); tr[cut:] = False
    te = good.copy(); te[:cut] = False
    bins = (hours // 3) if (kind == 't' and hours is not None) else np.zeros(n, int)
    nb = 8 if kind == 't' else 1

    def biases(mask):
        B = np.zeros((M, nb))
        if kind in ('t', 'w'):
            for j in range(M):
                for k in range(nb):
                    m = mask & (bins == k) & np.isfinite(X[:, j])
                    if m.sum() > 5: B[j, k] = np.mean(X[m, j] - y[m])
        return B

    def scale(mask):  # precipitation / wind: multiplicative correction per model
        S = np.ones(M)
        if kind in ('p', 's'):
            for j in range(M):
                m = mask & np.isfinite(X[:, j])
                a, b = X[m, j].sum(), y[m].sum()
                if a > 0.5 and b > 0.1: S[j] = float(np.clip(b / a, 0.3, 3))
        return S

    def corrected(B, S):
        Xc = X * S[None, :] - B[np.arange(M)[None, :], bins[:, None]] if kind in ('t', 'w') else X * S[None, :]
        return Xc

    def weights(Xc, mask):
        if kind in ('p', 's'):  # daily totals
            d = np.arange(n) // 24
            err = np.array([np.nanmean([(np.nansum(Xc[mask & (d == k), j]) - np.nansum(y[mask & (d == k)])) ** 2 for k in np.unique(d[mask])]) if ok_m[j] else np.inf for j in range(M)])
        else:
            err = np.array([np.nanmean((Xc[mask, j] - y[mask]) ** 2) if ok_m[j] else np.inf for j in range(M)])
        w = np.where(np.isfinite(err), 1 / np.maximum(err, 1e-3) ** 1.5, 0)
        if w.sum() == 0: return None
        w = w / w.sum()
        eq = ok_m / ok_m.sum()
        a = 0.5 if kind in ('p', 's') else 0.75
        return a * w + (1 - a) * eq  # shrink toward equal: robust to a lucky few days

    def mix(Xc, w):
        Z = np.where(np.isfinite(Xc), Xc, np.nan)
        ww = np.where(np.isfinite(Z), w[None, :], 0)
        return np.nansum(np.nan_to_num(Z) * ww, axis=1) / np.maximum(ww.sum(1), 1e-9)

    B, S = biases(tr), scale(tr)
    Xc = corrected(B, S)
    w = weights(Xc, tr)
    if w is None: return None
    rmse = lambda a, m: float(np.sqrt(np.nanmean((a[m] - y[m]) ** 2)))
    v2f = mix(Xc, w)
    singles = {MODELS[j]: rmse(X[:, j], te) for j in range(M) if ok_m[j]}
    best = min(singles, key=singles.get)
    trained_best = min((MODELS[j] for j in range(M) if ok_m[j]), key=lambda m: rmse(X[:, MODELS.index(m)], tr))
    score = {'v2fall': round(rmse(v2f, te), 3), 'best': best, 'best_rmse': round(singles[best], 3),
             'mean_rmse': round(rmse(np.nanmean(X, axis=1), te), 3), 'pick': trained_best, 'pick_rmse': round(singles[trained_best], 3), 'n': int(te.sum())}
    # final fit on the whole window
    B, S = biases(good), scale(good)
    w = weights(corrected(B, S), good)
    return {'w': [round(float(x), 4) for x in w], 'b': [[round(float(x), 2) for x in r] for r in B] if kind in ('t', 'w') else None,
            's': [round(float(x), 3) for x in S] if kind in ('p', 's') else None, 'score': score}


def main():
    st = stations()
    print(len(st), 'stations in Iran with recent hourly data')
    res, agg = [], {k: [] for k in VARS}
    for i, s in enumerate(st):
        try:
            obs = observations(s['id'])
            fc = forecasts(s['lat'], s['lon'])
        except Exception as e:
            print('skip', s['id'], e); continue
        H = fc['hourly']; times = [t[:13] for t in H['time']]
        hours = np.array([int(t[11:13]) for t in times])
        truth_src = 'station'
        Y = {k: np.array([obs.get(t, (math.nan,) * 4)[idx] for t in times], float) for idx, k in enumerate(['t', 'p', 's', 'w'])}
        if np.isfinite(Y['t']).mean() < 0.3:
            try:
                e = era5(s['lat'], s['lon'])['hourly']; truth_src = 'era5'
                for k, v in VARS.items(): Y[k] = np.array([x if x is not None else math.nan for x in e[v]], float)
            except Exception:
                continue
        else:  # stations rarely report snowfall: take ERA5's for snow
            try:
                e = era5(s['lat'], s['lon'])['hourly']; Y['s'] = np.array([x if x is not None else math.nan for x in e['snowfall']], float)
            except Exception:
                pass
        r = {'id': s['id'], 'name': s['name'], 'lat': round(s['lat'], 3), 'lon': round(s['lon'], 3), 'elev': s['elev'], 'truth': truth_src}
        for k, v in VARS.items():
            X = np.array([[x if x is not None else math.nan for x in H.get(f'{v}_{m}', [None] * len(times))] for m in MODELS], float).T
            f = fit(X, Y[k], hours, k)
            if f: r[k] = f; agg[k].append(f)
        res.append(r)
        if i % 10 == 0: print(i, s['name'], truth_src, {k: r[k]['score'] for k in VARS if k in r})
        time.sleep(0.8)
    glob = {}
    for k, L in agg.items():
        if not L: continue
        W = np.mean([x['w'] for x in L], axis=0)
        glob[k] = {'w': [round(float(x), 4) for x in W / W.sum()],
                   'v2fall_rmse': round(float(np.mean([x['score']['v2fall'] for x in L])), 3),
                   'best_rmse': round(float(np.mean([x['score']['best_rmse'] for x in L])), 3),
                   'mean_rmse': round(float(np.mean([x['score']['mean_rmse'] for x in L])), 3),
                   'pick_rmse': round(float(np.mean([x['score'].get('pick_rmse', x['score']['best_rmse']) for x in L])), 3),
                   'places': len(L)}
    os.makedirs(OUT, exist_ok=True)
    meta = {'model': 'V2Fall', 'trained': dt.datetime.now(dt.timezone.utc).strftime('%Y-%m-%dT%H:%MZ'), 'window': [str(START), str(END)], 'models': MODELS,
            'vars': VARS, 'global': glob, 'stations': res}
    json.dump(meta, open(os.path.join(OUT, 'weights.json'), 'w'), separators=(',', ':'))
    print('stations trained:', len(res)); print(json.dumps(glob, indent=1))


if __name__ == '__main__':
    main()
