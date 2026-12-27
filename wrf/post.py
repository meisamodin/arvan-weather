# WRF output → small tiles of 1°×1° (points every 0.25°) with hourly temperature, rain, wind and clouds, for the app.
# usage: python post.py <run dir with wrfout_d01_*> <cycle YYYYMMDDHH> <out dir>
import sys, os, glob, json, datetime as dt
import numpy as np
from netCDF4 import Dataset
from scipy.interpolate import griddata

run, cyc, out = sys.argv[1], sys.argv[2], sys.argv[3]
files = sorted(glob.glob(os.path.join(run, 'wrfout_d01_*')))
T2, RAIN, WS, CLD, times = [], [], [], [], []
lat = lon = None
for f in files:
    d = Dataset(f)
    if lat is None: lat = d['XLAT'][0].data; lon = d['XLONG'][0].data
    for k in range(d.dimensions['Time'].size):
        tm = b''.join(d['Times'][k].data).decode()
        times.append(tm.replace('_', 'T')[:13])
        T2.append(d['T2'][k].data - 273.15)
        RAIN.append(d['RAINC'][k].data + d['RAINNC'][k].data)
        WS.append(np.hypot(d['U10'][k].data, d['V10'][k].data) * 3.6)
        CLD.append(d['CLDFRA'][k].data.max(axis=0) * 100 if 'CLDFRA' in d.variables else np.zeros_like(lat))
    d.close()
RAIN = np.array(RAIN); RAIN = np.diff(RAIN, axis=0, prepend=RAIN[:1]).clip(0)  # hourly amounts
pts = np.c_[lon.ravel(), lat.ravel()]
glat = np.arange(np.ceil(lat.min() * 4) / 4, lat.max(), 0.25); glon = np.arange(np.ceil(lon.min() * 4) / 4, lon.max(), 0.25)
GX, GY = np.meshgrid(glon, glat)
tri = None
def regrid(a):
    return griddata(pts, a.ravel(), (GX, GY), method='linear')
grids = {n: np.array([regrid(x) for x in v]) for n, v in (('t', T2), ('p', RAIN), ('w', WS), ('c', CLD))}
os.makedirs(out, exist_ok=True)
tiles = {}
for i, la in enumerate(glat):
    for j, lo in enumerate(glon):
        if np.isnan(grids['t'][0, i, j]): continue
        key = f'{int(np.floor(la))}_{int(np.floor(lo))}'
        tiles.setdefault(key, {})[f'{la:.2f},{lo:.2f}'] = {
            't': [round(float(x), 1) for x in grids['t'][:, i, j]],
            'p': [round(float(x), 2) for x in grids['p'][:, i, j]],
            'w': [round(float(x)) for x in grids['w'][:, i, j]],
            'c': [round(float(x)) for x in grids['c'][:, i, j]]}
meta = {'run': cyc, 'times': times, 'step': 0.25, 'model': 'WRF Arvan (Iran, 18 km, from GFS)'}
for k, v in tiles.items():
    json.dump({**meta, 'pts': v}, open(os.path.join(out, k + '.json'), 'w'), separators=(',', ':'))
json.dump({**meta, 'tiles': sorted(tiles), 'bbox': [float(lat.min()), float(lon.min()), float(lat.max()), float(lon.max())]}, open(os.path.join(out, 'index.json'), 'w'), separators=(',', ':'))
print(len(tiles), 'tiles,', len(times), 'hours')
