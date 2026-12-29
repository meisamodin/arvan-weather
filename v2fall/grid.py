"""V2Fall maps: Arvan Weather's own model drawn over Iran, every 6 hours out to 360 hours.

Inputs: ECMWF's free open data (IFS 0.25°, the physics model, and AIFS, its AI model), the run just published.
The two are mixed with the V2Fall weights learned from Iran's stations (weights.json, branch v2fall-model), and the
temperature gets the stations' learned bias spread over the map. Out: WebP pictures (total rain, total snow at 10:1,
temperature with sea-level pressure lines, wind) + index.json, for the app's viewer and the bot's /v2map.
usage: python grid.py <out dir>
"""
import os, sys, json, math, glob, datetime as dt, urllib.request
import socket, time as _time
socket.setdefaulttimeout(90)   # no download may hang the run (29 Dec: a stuck one held the maps for over an hour)
import numpy as np, xarray as xr
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib import font_manager
from matplotlib.colors import ListedColormap, BoundaryNorm
import cartopy.crs as ccrs, cartopy.feature as cf
import arabic_reshaper
from bidi.algorithm import get_display
from ecmwf.opendata import Client

OUT = sys.argv[1] if len(sys.argv) > 1 else 'maps'
os.makedirs(OUT, exist_ok=True)
STEPS = list(range(0, 361, 6))
STEPS3 = list(range(0, 145, 3)) + list(range(150, 361, 6))  # IFS: every 3 h to 144 h (the radar-like frames use 3 h to 72 h)
BOX = (38, 66, 22.5, 42)  # lon0 lon1 lat0 lat1
fa = lambda s: s  # matplotlib ≥ 3.10 joins and orders Persian itself (reshaping it again printed it backwards)
FD = str.maketrans('0123456789', '۰۱۲۳۴۵۶۷۸۹')

# font
FONT = '/tmp/Vazirmatn.ttf'
if not os.path.exists(FONT):
    urllib.request.urlretrieve('https://github.com/rastikerdar/vazirmatn/raw/master/fonts/ttf/Vazirmatn-Medium.ttf', FONT)
font_manager.fontManager.addfont(FONT)
plt.rcParams['font.family'] = font_manager.FontProperties(fname=FONT).get_name()

# ---- data ----
def get(model, when=None):
    c = Client(source='ecmwf', model=model)
    params = ['tp', '2t', '10u', '10v', 'msl', 'tcc', 'mucape']
    f = f'/tmp/{model}.grib2'
    kw = {'date': when.strftime('%Y%m%d'), 'time': when.hour} if when else {}
    r = c.retrieve(type='fc', step=STEPS3 if model == 'ifs' else STEPS, param=params, target=f, **kw)  # AIFS from the same run as IFS, so the hours line up
    print(model, 'run', r.datetime)
    for kk in ('tp',): pass
    out = {}
    for p, key in [('tp', 'tp'), ('2t', 't2m'), ('10u', 'u10'), ('10v', 'v10'), ('msl', 'msl'), ('tcc', 'tcc'), ('mucape', 'cape')]:
        try:
            ds = xr.open_dataset(f, engine='cfgrib', backend_kwargs={'filter_by_keys': {'shortName': p}, 'indexpath': ''})
            v = ds[list(ds.data_vars)[0]]
            lon = v['longitude'].values; lon = np.where(lon > 180, lon - 360, lon)
            v = v.assign_coords(longitude=lon).sortby('longitude').sortby('latitude')
            v = v.sel(longitude=slice(BOX[0] - 1, BOX[1] + 1), latitude=slice(BOX[2] - 1, BOX[3] + 1))
            # the two models do not share units: rain in metres or in mm (kg/m²), clouds as 0–1 or %
            mx = float(v.max())
            if key == 'tp' and mx > 20: v = v / 1000; print(model, 'tp was in mm → m')
            if key == 'tcc' and mx > 1.5: v = v / 100
            out[key] = v
        except Exception as e:
            print(model, p, 'missing:', e)
    return r.datetime, out

run_ifs, IFS = get('ifs')
try:
    run_ai, AI = get('aifs-single', run_ifs)
    if run_ai != run_ifs: print('AIFS run differs — IFS alone', run_ai, run_ifs); AI = {}
except Exception as e:
    print('AIFS unavailable:', e); AI = {}

# ---- GFS (NOAA, 0.25°), the third model of the maps (29 Dec, owner: «هرچی مدله وصل کن») — the same run as IFS, only
# Iran's box, from NOMADS' filter; rain comes in 6-hour buckets (0-3, 0-6, 6-9, 6-12 …) and is summed back to a total
def get_gfs(run):
    import time, tempfile
    out = {k: [] for k in ('tp', 't2m', 'u10', 'v10', 'msl', 'tcc')}; steps = []; cum = {0: None}; grid = None
    base = 'https://nomads.ncep.noaa.gov/cgi-bin/filter_gfs_0p25.pl?dir=%2Fgfs.{d}%2F{h:02d}%2Fatmos&file=gfs.t{h:02d}z.pgrb2.0p25.f{f:03d}'
    q = ('&var_APCP=on&lev_surface=on&var_TMP=on&lev_2_m_above_ground=on&var_UGRD=on&var_VGRD=on&lev_10_m_above_ground=on'
         '&var_PRMSL=on&lev_mean_sea_level=on&var_TCDC=on&lev_entire_atmosphere=on'
         f'&subregion=&toplat={BOX[3] + 1}&leftlon={BOX[0] - 1}&rightlon={BOX[1] + 1}&bottomlat={BOX[2] - 1}')
    for f in [x for x in STEPS3 if x > 0]:
        u = base.format(d=run.strftime('%Y%m%d'), h=run.hour, f=f) + q; path = f'/tmp/gfs_{f:03d}.grib2'
        for k in range(3):
            try: urllib.request.urlretrieve(u, path); break
            except Exception as e:
                if k == 2: raise
                time.sleep(4 + 6 * k)
        def rd(keys):
            ds = xr.open_dataset(path, engine='cfgrib', backend_kwargs={'filter_by_keys': keys, 'indexpath': ''})
            v = ds[list(ds.data_vars)[0]]; lo = v['longitude'].values; lo = np.where(lo > 180, lo - 360, lo)
            return v.assign_coords(longitude=lo).sortby('longitude').sortby('latitude'), ds
        tp, ds = rd({'shortName': 'tp'})
        # the bucket: GRIB's step range «s-e»
        sr = str(ds['tp'].attrs.get('GRIB_stepRange', '') or getattr(ds, 'attrs', {}).get('GRIB_stepRange', ''))
        try: s0 = int(sr.split('-')[0]) if '-' in sr else (f - (f % 6 or 6))
        except Exception: s0 = f - (f % 6 or 6)
        prev = cum.get(s0); tot = tp.values / 1000 + (0 if prev is None else prev)   # mm → m, like IFS
        cum[f] = tot
        steps.append(f); out['tp'].append(tot)
        out['t2m'].append(rd({'shortName': '2t'})[0].values); out['u10'].append(rd({'shortName': '10u'})[0].values)
        out['v10'].append(rd({'shortName': '10v'})[0].values); out['msl'].append(rd({'shortName': 'prmsl'})[0].values)
        try: out['tcc'].append(rd({'shortName': 'tcc'})[0].values / 100)
        except Exception: out['tcc'].append(np.full_like(out['t2m'][-1], np.nan))
        grid = tp
        time.sleep(0.6)
    st = np.array([np.timedelta64(h, 'h') for h in steps]).astype('timedelta64[ns]')
    return {k: xr.DataArray(np.stack(v), dims=('step', 'latitude', 'longitude'), coords={'step': st, 'latitude': grid.latitude.values, 'longitude': grid.longitude.values})
            for k, v in out.items() if len(v) == len(steps)}
try:
    GFS = get_gfs(run_ifs); print('GFS', len(GFS.get('tp', [])), 'steps')
except Exception as e:
    print('GFS unavailable:', e); GFS = {}

# ---- more models for the rain (29 Dec, owner: «GFS sometimes errs — bring all the models»): Canada's GEM (15 km) and
# Germany's ICON (13 km), both open data, the same run, every 3 h to 144 h; rain only (it is what the radar shows).
# Each joins the mix with its own weight from Iran's stations and the radar's scorecard, so a model that errs counts less.
RAINH = [h for h in STEPS3 if 0 < h <= 144]   # to 144 h like IFS's 3-hourly steps, so the mix does not change at the radar's end
T_EXTRA = _time.time()
def _grab(urls, path):
    import time
    if time.time() - T_EXTRA > 20 * 60: raise RuntimeError('the extra models took too long')   # GEM and ICON together: 20 minutes at most
    for u in urls:
        for k in range(2):
            try: urllib.request.urlretrieve(u, path); return u
            except Exception: time.sleep(3)
    raise RuntimeError('none of ' + urls[0])
def _cut(v):
    lo = v['longitude'].values; lo = np.where(lo > 180, lo - 360, lo)
    return v.assign_coords(longitude=lo).sortby('longitude').sortby('latitude').sel(longitude=slice(BOX[0] - 1, BOX[1] + 1), latitude=slice(BOX[2] - 1, BOX[3] + 1))
def _shift(cum, steps, run2, la, lo):
    """a model run at another hour than IFS: its total rain is put on IFS's clock (hours from IFS's run); before its own
    run starts, the mix of the others is its base, so only the rain after that is its own"""
    d = int((run2 - run_ifs).total_seconds() // 3600)
    out = {}
    for h2, c in zip(steps, cum):
        h1 = h2 + d
        if h1 <= 0 or h1 > max(RAINH): continue
        out[h1] = c
    if not out: raise RuntimeError('no common hours')
    hs = sorted(out); base = 0
    if d > 0:
        try: base = IFS['tp'].sel(step=np.timedelta64(d, 'h')).interp(latitude=la, longitude=lo).values
        except Exception: base = 0
    elif d < 0:
        first = {h2: c for h2, c in zip(steps, cum)}.get(-d); base = -first if first is not None else 0
    st = np.array([np.timedelta64(h, 'h') for h in hs]).astype('timedelta64[ns]')
    return xr.DataArray(np.stack([out[h] + base for h in hs]), dims=('step', 'latitude', 'longitude'), coords={'step': st, 'latitude': la, 'longitude': lo})
def get_gem(run):
    # MSC's datamart keeps only today's runs; the IFS run when it is there, else today's newest
    now = dt.datetime.now(dt.timezone.utc); tries = [run.replace(tzinfo=dt.timezone.utc) if run.tzinfo is None else run] + [now.replace(hour=h, minute=0, second=0, microsecond=0) for h in (12, 0)]
    la = IFS['tp'].latitude.values; lo = IFS['tp'].longitude.values
    for r2 in tries:
        if r2 > now: continue
        try:
            cum = []; tot = None; steps = []
            for f in range(3, max(RAINH) + 1, 3):
                p = f'/tmp/gem_{f:03d}.grib2'
                _grab([f'https://dd.weather.gc.ca/today/model_gdps/15km/{r2.hour:02d}/{f:03d}/{r2:%Y%m%d}T{r2.hour:02d}Z_MSC_GDPS_Precip-Accum3h_Sfc_LatLon0.15_PT{f:03d}H.grib2'], p)
                ds = xr.open_dataset(p, engine='cfgrib', backend_kwargs={'indexpath': ''}); v = _cut(ds[list(ds.data_vars)[0]]).interp(latitude=la, longitude=lo)
                b = np.nan_to_num(v.values) / 1000                                      # a 3-hour bucket in mm → m
                tot = b if tot is None else tot + b; cum.append(tot.copy()); steps.append(f)
            print('GEM run', r2)
            return {'tp': _shift(cum, steps, r2.replace(tzinfo=None) if run_ifs.tzinfo is None else r2, la, lo)}
        except Exception as e:
            print('GEM', r2, e)
    raise RuntimeError('no GEM run')
def get_icon(run, la_t, lo_t):
    from scipy.spatial import cKDTree
    R = f'{run:%Y-%m-%dT%H}:00'; B = 'https://opendata.dwd.de/weather/nwp/v1/m/icon/p'
    def one(url):
        _grab([url], '/tmp/icon.grib2')
        ds = xr.open_dataset('/tmp/icon.grib2', engine='cfgrib', backend_kwargs={'indexpath': ''}); return ds[list(ds.data_vars)[0]].values.ravel()
    clat = one(f'{B}/CLAT/r/{R}/s/PT000H00M.grib2'); clon = one(f'{B}/CLON/r/{R}/s/PT000H00M.grib2')
    if np.abs(clat).max() < 3.5: clat, clon = np.degrees(clat), np.degrees(clon)   # radians in some files
    keep = (clat > BOX[2] - 2) & (clat < BOX[3] + 2) & (clon > BOX[0] - 2) & (clon < BOX[1] + 2)
    idx = np.where(keep)[0]; tree = cKDTree(np.c_[clat[idx], clon[idx] * np.cos(np.radians(32))])
    LO_, LA_ = np.meshgrid(lo_t, la_t); _, nn = tree.query(np.c_[LA_.ravel(), LO_.ravel() * np.cos(np.radians(32))]); pick = idx[nn]
    vals = []
    for f in RAINH:
        v = one(f'{B}/TOT_PREC/r/{R}/s/PT{f:03d}H00M.grib2')
        vals.append(v[pick].reshape(LA_.shape) / 1000)                          # kg/m² from the start → m
    st = np.array([np.timedelta64(h, 'h') for h in RAINH]).astype('timedelta64[ns]')
    return {'tp': xr.DataArray(np.stack(vals), dims=('step', 'latitude', 'longitude'), coords={'step': st, 'latitude': la_t, 'longitude': lo_t})}
T_EXTRA = _time.time()
try:
    GEM = get_gem(run_ifs); print('GEM', len(GEM['tp'].step), 'steps')
except Exception as e:
    print('GEM unavailable:', e); GEM = {}
try:
    ICON = get_icon(run_ifs, IFS['tp'].latitude.values, IFS['tp'].longitude.values); print('ICON', len(RAINH), 'steps')
except Exception as e:
    print('ICON unavailable:', e); ICON = {}

# ---- V2Fall weights ----
W = {}
try:
    W = json.load(urllib.request.urlopen('https://raw.githubusercontent.com/meisamodin/arvan-weather/v2fall-model/weights.json', timeout=60))
except Exception as e:
    print('weights unavailable:', e)
def wpair(var):
    g = (W.get('global') or {}).get(var) or {}
    M = W.get('models') or []
    try:
        a = g['w'][M.index('ecmwf_ifs025')]; b = g['w'][M.index('ecmwf_aifs025_single')]
        return a / (a + b), b / (a + b)
    except Exception:
        return 0.6, 0.4
# the radar's own scorecard (verify.py): once a week of airport reports has enough rain in it, each model's rain
# weight also follows how well its rain matched them (half the stations' weight, half its CSI), so the mix keeps learning
VS = {}
try:
    VS = json.load(urllib.request.urlopen('https://raw.githubusercontent.com/meisamodin/arvan-weather/v2fall-verify/summary.json', timeout=30)).get('models') or {}
except Exception as e:
    print('scorecard unavailable:', e)
VK = {'ecmwf_ifs025': 'ifs', 'ecmwf_aifs025_single': 'aifs', 'gfs_seamless': 'gfs', 'gem_seamless': 'gem', 'icon_seamless': 'icon'}
def wof(var, name, d):
    g = (W.get('global') or {}).get(var) or {}; M = W.get('models') or []
    try: w = float(g['w'][M.index(name)]) or d
    except Exception: w = d
    if var == 'p':
        mx = VS.get('mix') or {}; c = (VS.get(VK.get(name, '')) or {}).get('csi')
        if (mx.get('wet_obs') or 0) >= 40 and c is not None:
            cs = [((VS.get(k) or {}).get('csi') or 0) for k in VK.values()]; ws = sum(cs) or 1
            w = 0.5 * w + 0.5 * (c / ws) * 0.55     # 0.55: about what the five models' station weights add up to
    return w
def mix(key, var):
    """IFS, AIFS and GFS, each weighted by how well it did at Iran's stations (weights.json); a step a model lacks is
    left to the others"""
    a = IFS.get(key)
    if a is None: return None
    parts = [(a, wof(var, 'ecmwf_ifs025', .6))]
    for M, name, d in ((AI, 'ecmwf_aifs025_single', .4), (GFS, 'gfs_seamless', .3), (GEM, 'gem_seamless', .3), (ICON, 'icon_seamless', .3)):
        b = M.get(key)
        if b is not None: parts.append((b.interp(latitude=a.latitude, longitude=a.longitude), wof(var, name, d)))
    out = a.copy() * 0; wsum = a.copy() * 0
    for b, w in parts:
        # a model with fewer steps (AIFS: every 6 h) is filled in time between its own steps, so every frame has the
        # same mix (mixing only every other frame made the 3-hourly rain jump); outside its range → NaN, left out below
        bb = b.interp(step=a.step)
        ok = np.isfinite(bb)
        out = out + xr.where(ok, bb * w, 0); wsum = wsum + xr.where(ok, w, 0)
    return xr.where(wsum > 0, out / wsum.where(wsum > 0), a)

TP = mix('tp', 'p'); T2 = mix('t2m', 't'); U = mix('u10', 'w'); V = mix('v10', 'w'); P = mix('msl', 't'); CC = mix('tcc', 't'); CAPE = IFS.get('cape')
lat = T2.latitude.values; lon = T2.longitude.values
LON, LAT = np.meshgrid(lon, lat)

# the stations' learned temperature bias, spread over the map (inverse distance), subtracted
BIAS = np.zeros_like(LON)
try:
    # each station: the weighted mean bias of the mix
    st = []
    for s in W.get('stations', []):
        t = s.get('t');
        if not t or not t.get('b'): continue
        ww = np.array(t['w']); bb = np.array([np.mean(b) for b in t['b']])
        st.append((s['lat'], s['lon'], float((ww * bb).sum() / max(ww.sum(), 1e-9))))
    if st:
        num = np.zeros_like(LON); den = np.zeros_like(LON)
        for la, lo, b in st:
            d2 = (LAT - la) ** 2 + ((LON - lo) * np.cos(np.radians(la))) ** 2
            w = 1 / np.maximum(d2, 0.05) ** 1.5; num += w * b; den += w
        BIAS = np.clip(num / den, -4, 4) * np.exp(-np.min([(LAT - la) ** 2 + (LON - lo) ** 2 for la, lo, _ in st], axis=0) / 8)
        print('bias field from', len(st), 'places, range', round(float(BIAS.min()), 2), round(float(BIAS.max()), 2))
except Exception as e:
    print('bias failed:', e)

# ---- drawing ----
from scipy.ndimage import zoom as _zoom
UP = 4
def up(a):
    # 0.25° cells drawn 4× finer with bilinear smoothing: no blocky squares, the look of the usual model charts
    return _zoom(np.nan_to_num(np.asarray(a, dtype=float)), UP, order=1)
def grid_up():
    return np.linspace(lon.min(), lon.max(), len(lon) * UP), np.linspace(lat.min(), lat.max(), len(lat) * UP)
def cmap(levels, colors):
    return ListedColormap(colors), BoundaryNorm(levels, len(colors))
RAIN_L = [0.2, 1, 2.5, 5, 7.5, 10, 12.5, 15, 17.5, 20, 25, 30, 40, 50, 75, 100, 150, 200, 250, 300, 400, 500]
RAIN_C = ['#d9d9d9', '#a6a6a6', '#7fdc7f', '#3cbe3c', '#1e9632', '#0f7828', '#78c8ff', '#3c96ff', '#1e64e6', '#0a3cb4', '#fff03c', '#ffc81e', '#ff9614', '#ff5a0a', '#e61e0a', '#b40a0a', '#8c0050', '#b4148c', '#dc3cbe', '#f078dc', '#ffb4f0']
SNOW_L = [0.2, 0.5, 1, 2.5, 5, 7.5, 10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 150]
SNOW_C = ['#e6e6e6', '#b4b4b4', '#bee6ff', '#8cc8ff', '#5aa0ff', '#2864f0', '#1e3cc8', '#5a1ea0', '#8c14b4', '#be14c8', '#e628c8', '#ff50c8', '#ff8cdc', '#ffbee6', '#ffdcf0', '#ffffff']
TEMP_L = list(range(-30, 47, 3))
TEMP_C = plt.get_cmap('turbo')(np.linspace(0.02, 0.98, len(TEMP_L) - 1))
STORM_L = [1, 100, 250, 500, 750, 1000, 1500, 2000, 3000]
STORM_C = ['#fff3b0', '#ffd166', '#ffa94d', '#ff7b39', '#f04438', '#c81e5a', '#8e1b7f', '#5b1a99']
WIND_L = [0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 120]
WIND_C = ['#1e293b', '#2c5f8a', '#2a9d8f', '#8ac926', '#ffca3a', '#ff924c', '#ff595e', '#d62828', '#9d0208', '#6a040f', '#370617']

CAP = [('Tehran', 35.69, 51.39), ('Mashhad', 36.30, 59.60), ('Isfahan', 32.65, 51.67), ('Shiraz', 29.59, 52.58), ('Tabriz', 38.08, 46.29), ('Ahvaz', 31.32, 48.67),
       ('Kermanshah', 34.31, 47.07), ('Rasht', 37.28, 49.58), ('Urmia', 37.55, 45.07), ('Zahedan', 29.50, 60.86), ('Kerman', 30.28, 57.08), ('Yazd', 31.90, 54.37),
       ('Bandar Abbas', 27.18, 56.27), ('Sari', 36.56, 53.06), ('Sanandaj', 35.31, 47.00), ('Hamadan', 34.80, 48.51), ('Bushehr', 28.92, 50.84), ('Khorramabad', 33.49, 48.35),
       ('Ardabil', 38.25, 48.29), ('Zanjan', 36.67, 48.48), ('Birjand', 32.87, 59.22), ('Gorgan', 36.84, 54.44), ('Yasuj', 30.67, 51.59), ('Ilam', 33.64, 46.42), ('Bojnurd', 37.47, 57.33)]
RUN = run_ifs
fig = plt.figure(figsize=(9.6, 8.0), dpi=100)
def frame(kind, i, data, extra=None):
    fig.clf()
    ax = fig.add_axes([0.01, 0.09, 0.98, 0.83], projection=ccrs.PlateCarree())
    ax.set_extent(BOX, ccrs.PlateCarree())
    ax.add_feature(cf.LAND.with_scale('50m'), facecolor='#f4f4f2'); ax.add_feature(cf.OCEAN.with_scale('50m'), facecolor='#dfe9f2')
    if kind == 'rain': cm, nm = cmap(RAIN_L, RAIN_C); title, unit = 'Total Precipitation', 'mm'
    elif kind == 'snow': cm, nm = cmap(SNOW_L, SNOW_C); title, unit = 'Total Snow (10:1 ratio)', 'cm'
    elif kind == 'temp': cm, nm = ListedColormap(TEMP_C), BoundaryNorm(TEMP_L, len(TEMP_C)); title, unit = '2 m Temperature & MSLP', '°C / hPa'
    elif kind == 'wind': cm, nm = cmap(WIND_L, WIND_C); title, unit = '10 m Wind Speed', 'km/h'
    elif kind == 'rain6': cm, nm = cmap(RAIN_L[:16], RAIN_C[:15]); title, unit = '6-hour Precipitation', 'mm'
    elif kind == 'cloud': cm, nm = ListedColormap(plt.get_cmap('Greys')(np.linspace(0.05, 0.85, 10))), BoundaryNorm(list(range(0, 101, 10)), 10); title, unit = 'Total Cloud Cover', '%'
    else: cm, nm = cmap(STORM_L, STORM_C); title, unit = 'Thunderstorm Potential (MUCAPE where it rains)', 'J/kg'
    LU, AU = grid_up()
    d = np.ma.masked_less(up(data), RAIN_L[0] if kind in ('rain', 'snow', 'rain6') else 1 if kind == 'storm' else -999)
    ax.pcolormesh(LU, AU, d, cmap=cm, norm=nm, shading='auto', transform=ccrs.PlateCarree(), alpha=.92)
    if extra is not None:
        cs = ax.contour(lon, lat, extra, levels=range(960, 1060, 4), colors='#111', linewidths=.7, transform=ccrs.PlateCarree())
        ax.clabel(cs, fmt='%d', fontsize=7)
    ax.add_feature(cf.COASTLINE.with_scale('50m'), linewidth=.7, edgecolor='#333')
    ax.add_feature(cf.BORDERS.with_scale('50m'), linewidth=.9, edgecolor='#222')
    ax.add_feature(cf.NaturalEarthFeature('cultural', 'admin_1_states_provinces_lines', '10m', facecolor='none'), linewidth=.35, edgecolor='#555')
    for n, la, lo in CAP:
        ax.plot(lo, la, 'o', ms=2.4, color='#111', transform=ccrs.PlateCarree())
        ax.text(lo + .12, la + .1, fa(n), fontsize=7.5, color='#111', transform=ccrs.PlateCarree())
    if kind in ('rain', 'snow'):
        mx = float(np.nanmax(data)); j = np.unravel_index(np.nanargmax(np.where((LON > 44) & (LON < 63.5) & (LAT > 25) & (LAT < 39.8), data, -1)), data.shape)
        ax.text(LON[j], LAT[j], f'{data[j]:.0f}', fontsize=8, weight='bold', color='#000', transform=ccrs.PlateCarree())
    valid = RUN + dt.timedelta(hours=STEPS[i])
    fig.text(0.985, 0.955, f'V2Fall · {title} ({unit})', ha='right', fontsize=13, weight='bold')
    fig.text(0.985, 0.925, 'Learned blend of ECMWF IFS + AIFS, bias-corrected with Iran\'s stations', ha='right', fontsize=8.5, color='#444')
    fig.text(0.015, 0.955, f'Init {RUN:%HZ %d %b %Y}  ·  Hour {STEPS[i]}', ha='left', fontsize=10)
    fig.text(0.015, 0.925, f'Valid {valid:%HZ %a %d %b %Y}  ·  Tehran {valid + dt.timedelta(hours=3.5):%H:%M}', ha='left', fontsize=9, color='#444')
    cax = fig.add_axes([0.06, 0.045, 0.88, 0.02])
    cb = fig.colorbar(plt.cm.ScalarMappable(norm=nm, cmap=cm), cax=cax, orientation='horizontal')
    cb.ax.tick_params(labelsize=7)
    fig.text(0.5, 0.008, 'Arvan Weather · V2Fall model', ha='center', fontsize=8, color='#666')
    p = os.path.join(OUT, f'{kind}_{STEPS[i]:03d}.jpg')
    fig.savefig('/tmp/f.png', dpi=100)
    from PIL import Image
    Image.open('/tmp/f.png').convert('RGB').save(p, 'JPEG', quality=80, optimize=True, progressive=True)  # JPEG: Telegram and every phone take it

from matplotlib.path import Path as _Path
BOLT = _Path([(0.15, 1.0), (-0.35, 0.05), (0.0, 0.05), (-0.2, -1.0), (0.45, 0.2), (0.08, 0.2), (0.4, 1.0), (0.15, 1.0)])  # a lightning-bolt marker
RADAR_L = [0.1, 0.3, 0.6, 1, 2, 3, 5, 8, 12, 20, 30]
RADAR_C = ['#7fd4ff', '#38a8ff', '#1f6fff', '#21c45d', '#a3e635', '#facc15', '#fb923c', '#ef4444', '#be123c', '#a21caf']
SNOWR_C = ['#e0f2fe', '#c7d2fe', '#a5b4fc', '#c084fc', '#e879f9', '#f0abfc', '#fbcfe8', '#ffffff', '#ffffff', '#ffffff']
def radar_frame(h, rate, cloud, t2, cape):
    fig.clf()
    ax = fig.add_axes([0.01, 0.09, 0.98, 0.83], projection=ccrs.PlateCarree())
    ax.set_extent(BOX, ccrs.PlateCarree())
    ax.add_feature(cf.LAND.with_scale('50m'), facecolor='#1c2533'); ax.add_feature(cf.OCEAN.with_scale('50m'), facecolor='#0c1422')
    if cloud is not None:
        ax.imshow(np.dstack([np.ones_like(cloud), np.ones_like(cloud), np.ones_like(cloud), np.clip(cloud / 100, 0, 1) * 0.55]), origin='lower', extent=[lon.min(), lon.max(), lat.min(), lat.max()], transform=ccrs.PlateCarree(), interpolation='bilinear')
    snow = t2 < 1
    nm = BoundaryNorm(RADAR_L, len(RADAR_C))
    LU, AU = grid_up(); rate = up(rate); snow = up(snow.astype(float)) > 0.5
    ax.pcolormesh(LU, AU, np.ma.masked_where((rate < RADAR_L[0]) | snow, rate), cmap=ListedColormap(RADAR_C), norm=nm, shading='auto', transform=ccrs.PlateCarree())
    ax.pcolormesh(LU, AU, np.ma.masked_where((rate < RADAR_L[0]) | ~snow, rate), cmap=ListedColormap(SNOWR_C), norm=nm, shading='auto', transform=ccrs.PlateCarree())
    if cape is not None:
        # 28 Dec: winter storms over the Zagros and Iraq flash with little CAPE (100–300 J/kg); «>400 and >0.8 mm/h» marked
        # one point while the whole band was lightning — now storm energy where it really rains, and a bolt, not a star
        cu = up(cape)
        m = ((cu >= 100) & (rate >= 0.5)) | ((cu >= 300) & (rate >= 0.25))
        yy, xx = np.where(m)
        if len(yy):
            # one bolt per ~0.6° box, the strongest there, so a long band gets bolts along all of it (not 60 in one corner)
            seen = {}
            for y_, x_ in zip(yy, xx):
                key = (int(AU[y_, x_] / 0.6) if AU.ndim == 2 else int(AU[y_] / 0.6), int(LU[y_, x_] / 0.6) if LU.ndim == 2 else int(LU[x_] / 0.6))
                v = cu[y_, x_] * rate[y_, x_]
                if key not in seen or v > seen[key][0]: seen[key] = (v, y_, x_)
            pts = sorted(seen.values(), reverse=True)[:90]
            px = [LU[y_, x_] if LU.ndim == 2 else LU[x_] for _, y_, x_ in pts]; py = [AU[y_, x_] if AU.ndim == 2 else AU[y_] for _, y_, x_ in pts]
            ax.scatter(px, py, marker=BOLT, s=150, color='#fde047', edgecolors='#713f12', linewidths=.6, transform=ccrs.PlateCarree(), zorder=6)
    ax.add_feature(cf.COASTLINE.with_scale('50m'), linewidth=.7, edgecolor='#94a3b8')
    ax.add_feature(cf.BORDERS.with_scale('50m'), linewidth=.9, edgecolor='#cbd5e1')
    ax.add_feature(cf.NaturalEarthFeature('cultural', 'admin_1_states_provinces_lines', '10m', facecolor='none'), linewidth=.35, edgecolor='#64748b')
    for n, la, lo in CAP:
        ax.plot(lo, la, 'o', ms=2.4, color='#e2e8f0', transform=ccrs.PlateCarree())
        ax.text(lo + .12, la + .1, fa(n), fontsize=7.5, color='#e2e8f0', transform=ccrs.PlateCarree())
    valid = RUN + dt.timedelta(hours=h)
    fig.patch.set_facecolor('#0b1220')
    fig.text(0.985, 0.955, 'V2Fall · Forecast Radar (clouds, rain, snow, lightning)', ha='right', fontsize=13, weight='bold', color='#f1f5f9')
    fig.text(0.985, 0.925, '3-hour precipitation rate (mm/h) · blue to red rain, purple/white snow · yellow bolt = thunderstorm risk', ha='right', fontsize=8.5, color='#94a3b8')
    fig.text(0.015, 0.955, f'Init {RUN:%HZ %d %b %Y}  ·  Hour {h}', ha='left', fontsize=10, color='#e2e8f0')
    fig.text(0.015, 0.925, f'Valid {valid:%HZ %a %d %b}  ·  Tehran {valid + dt.timedelta(hours=3.5):%H:%M}', ha='left', fontsize=9, color='#94a3b8')
    cax = fig.add_axes([0.06, 0.045, 0.88, 0.02]); cb = fig.colorbar(plt.cm.ScalarMappable(norm=nm, cmap=ListedColormap(RADAR_C)), cax=cax, orientation='horizontal'); cb.ax.tick_params(labelsize=7, colors='#cbd5e1')
    fig.text(0.5, 0.008, 'Arvan Weather · V2Fall model', ha='center', fontsize=8, color='#94a3b8')
    fig.savefig('/tmp/f.png', dpi=100, facecolor=fig.get_facecolor())
    from PIL import Image
    Image.open('/tmp/f.png').convert('RGB').save(os.path.join(OUT, f'radar_{h:03d}.jpg'), 'JPEG', quality=80, optimize=True, progressive=True)
    fig.patch.set_facecolor('white')

# ---- 29 Dec (owner: «ابرها مثل اگه بارون بودن بارونی نشون بده، جای بارون بیشتر شدیدتر؛ اول یه نمونه عکس بده») ----
# Forecast radar, style 2: soft white clouds by cover, rain as a smooth radar field (light green → yellow → orange → red →
# purple, feathered edges, stronger = more colour), snow in its own icy palette, mixed rain/snow pink, bolts where storms.
# Built only for a sample (SAMPLE=1) until the owner approves it.
from scipy.ndimage import gaussian_filter as _gf, zoom as _zm
from matplotlib.colors import LinearSegmentedColormap as _LSC
R2 = _LSC.from_list('r2', [(0, '#9be7a1'), (.12, '#3fbf5f'), (.28, '#1f9d3a'), (.42, '#f6e05e'), (.56, '#f59e0b'), (.7, '#ef4444'), (.84, '#b91c1c'), (1, '#c026d3')])
S2 = _LSC.from_list('s2', [(0, '#bfe3ff'), (.35, '#7cc4ff'), (.6, '#c7d2fe'), (.8, '#e9d5ff'), (1, '#ffffff')])
M2 = _LSC.from_list('m2', [(0, '#fbcfe8'), (1, '#db2777')])
def _smooth(a, sig=1.1):
    return _gf(_zm(np.nan_to_num(np.asarray(a, dtype=float)), UP, order=3), sig * UP / 2)
BOLTS = {}
def radar_frame2(h, rate, cloud, t2, cape, name, u=None, v_=None):
    bolts = BOLTS.setdefault(h, [])
    fig.clf()
    ax = fig.add_axes([0.01, 0.12, 0.98, 0.80], projection=ccrs.PlateCarree())
    ax.set_extent(BOX, ccrs.PlateCarree())
    ax.add_feature(cf.LAND.with_scale('50m'), facecolor='#243142'); ax.add_feature(cf.OCEAN.with_scale('50m'), facecolor='#0f1b2d')
    ext = [lon.min(), lon.max(), lat.min(), lat.max()]
    if cloud is not None:
        c = np.clip(_smooth(cloud, 1.6) / 100, 0, 1)
        ax.imshow(np.dstack([np.full_like(c, .93), np.full_like(c, .95), np.full_like(c, .98), (c ** 1.3) * .62]), origin='lower', extent=ext, transform=ccrs.PlateCarree(), interpolation='bilinear', zorder=2)
    r = np.clip(_smooth(rate, 0.9), 0, None); tt = _smooth(t2, 1.0)
    # intensity on a log scale: 0.1 mm/h → 0, 30 mm/h → 1; transparency grows from 0.08 to 1 mm/h, so the edges feather
    v = np.clip(np.log10(np.maximum(r, 1e-3) / 0.1) / np.log10(300), 0, 1)
    a = np.clip((r - 0.08) / 0.9, 0, 1) ** .8 * .95
    snow = np.clip((0.5 - tt) / 1.5, 0, 1); mix = np.clip(1 - np.abs(tt - 0.8) / 1.0, 0, 1) * (1 - snow)
    rgb = R2(v)[..., :3] * (1 - snow[..., None]) + S2(v)[..., :3] * snow[..., None]
    rgb = rgb * (1 - mix[..., None] * .6) + M2(v)[..., :3] * (mix[..., None] * .6)
    ax.imshow(np.dstack([rgb, a]), origin='lower', extent=ext, transform=ccrs.PlateCarree(), interpolation='bilinear', zorder=3)
    if cape is not None:
        cu = up(cape); ru = up(rate)
        # bolts only where a thunderstorm is really likely: strong instability with convective-strength rain (owner: «دقیق باشه، الکی نزنه»)
        m = ((cu >= 500) & (ru >= 1.5)) | ((cu >= 1000) & (ru >= 0.8))
        yy, xx = np.where(m)
        if len(yy):
            LU, AU = grid_up(); seen = {}
            for y_, x_ in zip(yy, xx):
                key = (int(AU[y_] / 0.9), int(LU[x_] / 0.9)); w = cu[y_, x_] * ru[y_, x_]
                if key not in seen or w > seen[key][0]: seen[key] = (w, y_, x_)
            pts = sorted(seen.values(), reverse=True)[:25]; bolts[:] = [[round(float(LU[x_]), 2), round(float(AU[y_]), 2), round(min(1.0, w / 3000), 2)] for w, y_, x_ in pts]
            ax.scatter([LU[x_] for _, _, x_ in pts], [AU[y_] for _, y_, _ in pts], marker=BOLT, s=110, color='#fde047', edgecolors='#422006', linewidths=.6, transform=ccrs.PlateCarree(), zorder=6)
    ax.add_feature(cf.COASTLINE.with_scale('50m'), linewidth=.7, edgecolor='#cbd5e1', zorder=4)
    ax.add_feature(cf.BORDERS.with_scale('50m'), linewidth=1, edgecolor='#e2e8f0', zorder=4)
    ax.add_feature(cf.NaturalEarthFeature('cultural', 'admin_1_states_provinces_lines', '10m', facecolor='none'), linewidth=.35, edgecolor='#94a3b8', zorder=4)
    for n, la, lo in CAP:
        ax.plot(lo, la, 'o', ms=2.6, color='#f8fafc', transform=ccrs.PlateCarree(), zorder=5)
        ax.text(lo + .12, la + .1, fa(n), fontsize=7.5, color='#f8fafc', transform=ccrs.PlateCarree(), zorder=5, path_effects=[__import__('matplotlib.patheffects', fromlist=['x']).withStroke(linewidth=2, foreground='#0b1220')])
    valid = RUN + dt.timedelta(hours=h)
    fig.patch.set_facecolor('#0b1220')
    fig.text(0.985, 0.955, 'V2Fall · Forecast Radar', ha='right', fontsize=14, weight='bold', color='#f1f5f9')
    fig.text(0.985, 0.925, 'clouds · rain by strength · snow · lightning', ha='right', fontsize=9, color='#94a3b8')
    fig.text(0.015, 0.955, f'Tehran {valid + dt.timedelta(hours=3.5):%a %d %b  %H:%M}', ha='left', fontsize=11, color='#e2e8f0', weight='bold')
    fig.text(0.015, 0.925, f'+{h} h from the {RUN:%HZ %d %b} run · rain = mean rate of the 3 h before', ha='left', fontsize=9, color='#94a3b8')
    for i_, (cm_, lab) in enumerate([(R2, 'rain  mm/h'), (S2, 'snow')]):
        cx = fig.add_axes([0.06 + i_ * 0.47, 0.06, 0.41, 0.018]); cx.imshow(np.linspace(0, 1, 256)[None, :], aspect='auto', cmap=cm_); cx.set_yticks([])
        cx.set_xticks([0, 64, 128, 192, 255]); cx.set_xticklabels(['0.1', '0.4', '1.7', '7', '30'] if i_ == 0 else ['light', '', 'moderate', '', 'heavy'], fontsize=7, color='#cbd5e1')
        for sp in cx.spines.values(): sp.set_visible(False)
        fig.text(0.06 + i_ * 0.47, 0.085, lab, fontsize=8, color='#e2e8f0')
    fig.text(0.5, 0.008, 'Arvan Weather · V2Fall model', ha='center', fontsize=8, color='#94a3b8')
    fig.savefig('/tmp/f2.png', dpi=110, facecolor=fig.get_facecolor())
    from PIL import Image
    Image.open('/tmp/f2.png').convert('RGB').save(name, 'JPEG', quality=86, optimize=True, progressive=True)
    fig.patch.set_facecolor('white')
    # for the app's moving weather on the radar: where it rains/snows and how hard (0.5° cells), the bolts and the wind,
    # and where the map sits in the picture (fractions from the top-left)
    try:
        bb = ax.get_position(); G = []
        LA_, LO_ = (lat, lon) if r.shape == (len(lat), len(lon)) else (np.linspace(lat.min(), lat.max(), r.shape[0]), np.linspace(lon.min(), lon.max(), r.shape[1]))  # r is drawn 4× finer
        for la in np.arange(BOX[3] - .25, BOX[2], -.5):
            yi = int(np.abs(LA_ - la).argmin()); row = ''
            for lo in np.arange(BOX[0] + .25, BOX[1], .5):
                xi = int(np.abs(LO_ - lo).argmin()); rr = float(r[yi, xi]); sn = float(snow[yi, xi])
                lv = 0 if rr < .12 else 1 if rr < .6 else 2 if rr < 2.5 else 3 if rr < 8 else 4
                row += '0' if not lv else ('ABCD' if sn > .5 else 'abcd')[lv - 1]
            G.append(row)
        W = []
        if u is not None:
            for la in np.arange(BOX[3] - .5, BOX[2], -1.0):
                yi = int(np.abs(lat - la).argmin())
                W.append([[round(float(u[yi, int(np.abs(lon - lo).argmin())]), 1), round(float(v_[yi, int(np.abs(lon - lo).argmin())]), 1)] for lo in np.arange(BOX[0] + .5, BOX[1], 1.0)])
        json.dump({'h': h, 'box': list(BOX), 'bb': [round(bb.x0, 4), round(1 - bb.y1, 4), round(bb.x1, 4), round(1 - bb.y0, 4)], 'cell': .5, 'g': G, 'wcell': 1.0, 'w': W, 'b': bolts},
                  open(name.replace('radar_', 'fx_').rsplit('.', 1)[0] + '.json', 'w'), separators=(',', ':'))
    except Exception as e:
        print('fx', h, e)
SAMPLE = os.environ.get('SAMPLE') == '1'

steps = [int(s / np.timedelta64(1, 'h')) for s in TP.step.values]
tp0 = None; prev_tp = None; TPH = {}; RADAR = []
SAMP = []
for h in steps:
    k = steps.index(h)
    if h <= 72:
        tpx = TP.isel(step=k).values * 1000; TPH[h] = tpx
        rate = np.clip(tpx - TPH.get(h - 3, tpx), 0, None) / 3
        cc = np.clip(CC.isel(step=k).values * (100 if float(CC.isel(step=k).max()) <= 1.01 else 1), 0, 100) if CC is not None else None
        cp = None
        if CAPE is not None:
            try: cp = CAPE.isel(step=min(k, len(CAPE.step) - 1)).values
            except Exception: cp = None
        if SAMPLE:
            if h > 0: SAMP.append((float((rate > 0.3).sum()) + float(((rate > 0.3) & (T2.isel(step=k).values < 274)).sum()) * 3, h, rate, cc, T2.isel(step=k).values - 273.15, cp, U.isel(step=k).values if U is not None else None, V.isel(step=k).values if V is not None else None))
            continue
        if h > 0:
            radar_frame2(h, rate, cc, T2.isel(step=k).values - 273.15, cp, os.path.join(OUT, f'radar_{h:03d}.jpg'), U.isel(step=k).values if U is not None else None, V.isel(step=k).values if V is not None else None); RADAR.append(h)  # style 2 (owner approved the sample, 29 Dec)
    if SAMPLE: continue
    if h % 6 or h not in STEPS: continue
    i = STEPS.index(h)
    tp = TP.isel(step=k).values * 1000  # m → mm, accumulated from the start
    t2 = T2.isel(step=k).values - 273.15 - BIAS * math.exp(-h / 240)  # the learned bias fades with lead time
    # snow 10:1 from each 6 h of rain that fell cold (all below 0.5 °C, half up to 2 °C)
    if tp0 is None: snow = np.zeros_like(tp); last = tp.copy()
    else:
        inc = np.clip(tp - last, 0, None); frac = np.clip((2 - t2) / 1.5, 0, 1); snow = snow + inc * frac; last = tp.copy()
    tp0 = tp
    frame('rain', i, tp)
    frame('snow', i, snow)
    frame('temp', i, t2, P.isel(step=k).values / 100 if P is not None else None)
    ws = np.hypot(U.isel(step=k).values, V.isel(step=k).values) * 3.6
    frame('wind', i, ws)
    rain6 = np.clip(tp - (prev_tp if prev_tp is not None else tp), 0, None); prev_tp = tp
    frame('rain6', i, rain6)
    if CC is not None: frame('cloud', i, np.clip(CC.isel(step=k).values * (100 if float(CC.isel(step=k).max()) <= 1.01 else 1), 0, 100))
    if CAPE is not None:
        try:
            cp = CAPE.isel(step=min(k, len(CAPE.step) - 1)).values
            frame('storm', i, np.where(rain6 > 0.5, cp, 0))
        except Exception as e: print('storm frame', e)
    print('hour', h, 'done', flush=True)
# ---- the radar's forecast at Iran's weather stations (airports' METAR), for v2fall/verify.py: every 3-hourly frame,
# the rain rate of the mix and of each model alone (mm/h, the 3 hours before), and whether a bolt is drawn near —
# so the radar can be scored against what the stations really reported, model by model
if not SAMPLE and RADAR:
    try:
        req = urllib.request.Request('https://aviationweather.gov/api/data/metar?bbox=%s,%s,%s,%s&hours=3&format=json' % (24, 43.5, 40.5, 64), headers={'User-Agent': 'V2Fall/1.0'})
        M = json.load(urllib.request.urlopen(req, timeout=60)); seen = {}
        for m in M:
            k = m.get('icaoId'); la_, lo_ = m.get('lat'), m.get('lon')
            if k and la_ is not None and lo_ is not None and BOX[2] <= la_ <= BOX[3] and BOX[0] <= lo_ <= BOX[1]: seen[k] = (round(float(la_), 3), round(float(lo_), 3))
        def rate_at(da, h, yi, xi):
            if da is None: return None
            try:
                a1 = da.sel(step=np.timedelta64(h, 'h'), method=None) if np.timedelta64(h, 'h') in da.step.values else da.interp(step=np.timedelta64(h, 'h'))
                a0 = da.sel(step=np.timedelta64(h - 3, 'h')) if np.timedelta64(h - 3, 'h') in da.step.values else (da.interp(step=np.timedelta64(h - 3, 'h')) if h > 3 else None)
                v1 = float(a1.values[yi, xi]) if a1.ndim == 2 else float(a1.interp(latitude=lat[yi], longitude=lon[xi]))
                v0 = 0.0 if a0 is None else (float(a0.values[yi, xi]) if a0.ndim == 2 else float(a0.interp(latitude=lat[yi], longitude=lon[xi])))
                v = max(0.0, (v1 - v0) * 1000 / 3)
                return None if not math.isfinite(v) else round(v, 3)
            except Exception:
                return None
        def onto(da):  # a model on its own grid → the mix's grid
            if da is None: return None
            try: return da.interp(latitude=lat, longitude=lon)
            except Exception: return None
        Mi, Ma, Mg, Me, Mc = IFS.get('tp'), onto(AI.get('tp')), onto(GFS.get('tp')), onto(GEM.get('tp')), onto(ICON.get('tp'))
        S = {}
        for k, (la_, lo_) in seen.items():
            yi = int(np.abs(lat - la_).argmin()); xi = int(np.abs(lon - lo_).argmin()); F = {}
            for h in RADAR:
                b = any(abs(x[0] - lo_) <= .6 and abs(x[1] - la_) <= .6 for x in BOLTS.get(h, []))
                F[str(h)] = [rate_at(TP, h, yi, xi), rate_at(Mi, h, yi, xi), rate_at(Ma, h, yi, xi), rate_at(Mg, h, yi, xi), 1 if b else 0, rate_at(Me, h, yi, xi), rate_at(Mc, h, yi, xi)]
            S[k] = {'la': la_, 'lo': lo_, 'f': F}
        json.dump({'run': RUN.strftime('%Y-%m-%dT%HZ'), 'cols': ['mix', 'ifs', 'aifs', 'gfs', 'bolt', 'gem', 'icon'], 'st': S}, open(os.path.join(OUT, 'stn_fc.json'), 'w'), separators=(',', ':'))
        print('station forecasts:', len(S), 'stations')
    except Exception as e:
        print('station forecasts failed:', e)

if SAMPLE:
    os.makedirs(OUT, exist_ok=True)
    for _, h, rate, cc, t2, cp, u_, v2_ in sorted(SAMP, key=lambda x: -x[0])[:4]:
        radar_frame2(h, rate, cc, t2, cp, os.path.join(OUT, f'radar_{h:03d}.jpg'), u_, v2_)
        os.replace(os.path.join(OUT, f'radar_{h:03d}.jpg'), os.path.join(OUT, f'new_{h:03d}.jpg'))
        radar_frame(h, rate, cc, t2, cp); os.replace(os.path.join(OUT, f'radar_{h:03d}.jpg'), os.path.join(OUT, f'old_{h:03d}.jpg'))
    print('sample frames:', sorted(os.listdir(OUT))); sys.exit(0)
# ---- the daily field for the app's map (every 0.25° cell, not only the cities): high, low, rain, snow, wind gusts
# per Tehran day, one byte each — v2f_daily.bin, described in index.json «daily»
DAILY = None
try:
    la_ok = (lat >= 24) & (lat <= 40.5); lo_ok = (lon >= 43.5) & (lon <= 64)
    la_s = lat[la_ok]; ordr = np.argsort(la_s); lo_s = lon[lo_ok]
    cut = lambda a: np.asarray(a)[np.ix_(la_ok, lo_ok)][ordr]
    acc = {}; last_tp = None
    for k, h in enumerate(steps):
        valid = RUN + dt.timedelta(hours=h); day = (valid + dt.timedelta(hours=3.5)).strftime('%Y-%m-%d')
        t2 = cut(T2.isel(step=k).values - 273.15 - BIAS * math.exp(-h / 240))
        ws = cut(np.hypot(U.isel(step=k).values, V.isel(step=k).values) * 3.6)
        tp = cut(TP.isel(step=k).values * 1000)
        inc = np.zeros_like(tp) if last_tp is None else np.clip(tp - last_tp, 0, None); last_tp = tp
        frac = np.clip((2 - t2) / 1.5, 0, 1)
        a = acc.setdefault(day, {'hi': t2.copy(), 'lo': t2.copy(), 'p': np.zeros_like(tp), 's': np.zeros_like(tp), 'w': ws.copy(), 'h': [], 'u': np.zeros_like(tp), 'v': np.zeros_like(tp)})
        a['u'] += cut(U.isel(step=k).values); a['v'] += cut(V.isel(step=k).values)
        a['hi'] = np.maximum(a['hi'], t2); a['lo'] = np.minimum(a['lo'], t2); a['p'] += inc; a['s'] += inc * frac; a['w'] = np.maximum(a['w'], ws); a['h'].append(h)
    keep = [d for d, a in acc.items() if a['h'][-1] - a['h'][0] >= 12]
    enc = {'hi': lambda x: np.round((x + 40) * 2), 'lo': lambda x: np.round((x + 40) * 2), 'p': lambda x: np.round(40 * np.log1p(x)), 's': lambda x: np.round(40 * np.log1p(x)), 'w': lambda x: np.round(x)}
    buf = bytearray()
    for d in keep:
        for v in ['hi', 'lo', 'p', 's', 'w']:
            buf += np.clip(np.nan_to_num(enc[v](acc[d][v]), nan=255), 0, 254).astype(np.uint8).tobytes()
    open(os.path.join(OUT, 'v2f_daily.bin'), 'wb').write(bytes(buf))
    # the day's mean wind (m/s, east and north), for the moving wind on the app's map: a second file so the first keeps its layout
    uvb = bytearray()
    for d in keep:
        for c in 'uv':
            uvb += np.clip(np.nan_to_num(np.round((acc[d][c] / max(1, len(acc[d]['h'])) + 64) * 2), nan=255), 0, 254).astype(np.uint8).tobytes()
    open(os.path.join(OUT, 'v2f_dailyuv.bin'), 'wb').write(bytes(uvb))
    DAILY = {'file': 'v2f_daily.bin', 'lat0': float(la_s[ordr][0]), 'lon0': float(lo_s[0]), 'dlat': float(abs(lat[1] - lat[0])), 'dlon': float(abs(lon[1] - lon[0])),
             'ny': int(la_ok.sum()), 'nx': int(lo_ok.sum()), 'days': keep, 'vars': ['hi', 'lo', 'p', 's', 'w'],
             'enc': {'hi': 'b/2-40', 'lo': 'b/2-40', 'p': 'expm1(b/40)', 's': 'expm1(b/40)', 'w': 'b'},
             'uv': {'file': 'v2f_dailyuv.bin', 'vars': ['u', 'v'], 'enc': 'b/2-64 m/s'}}
    print('daily field:', len(keep), 'days', DAILY['ny'], 'x', DAILY['nx'], len(buf), 'bytes')
except Exception as e:
    print('daily field failed:', e)
json.dump({'model': 'V2Fall', 'ext': 'jpg', 'daily': DAILY, 'run': RUN.strftime('%Y-%m-%dT%HZ'), 'steps': [h for h in STEPS if h in steps], 'radar_steps': RADAR, 'radar_fx': 1, 'kinds': ['radar', 'rain', 'snow', 'rain6', 'temp', 'cloud', 'storm', 'wind'],
           'made': dt.datetime.now(dt.timezone.utc).strftime('%Y-%m-%dT%H:%MZ'), 'inputs': ['ECMWF IFS 0.25°', 'ECMWF AIFS'] if AI else ['ECMWF IFS 0.25°']},
          open(os.path.join(OUT, 'index.json'), 'w'))
print('maps:', len(glob.glob(os.path.join(OUT, '*.jpg'))))
