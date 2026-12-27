# GFS 0.25° GRIB2 (cut to the region) → WPS intermediate files, so WPS needs no GRIB2 support (ungrib is not used).
# usage: python gfs2int.py <dir with gfs.fXXX files> <cycle YYYYMMDDHH> <out dir>
import sys, os, glob, datetime as dt
import numpy as np, xarray as xr
import pywinter.winter as pyw

src, cyc, out = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)
t0 = dt.datetime.strptime(cyc, '%Y%m%d%H')

def ds(path, **kw):
    return xr.open_dataset(path, engine='cfgrib', backend_kwargs={'filter_by_keys': kw, 'indexpath': ''})

def flip(a):  # GFS rows go north → south; pywinter wants south → north
    return np.asarray(a)[..., ::-1, :]

for f in sorted(glob.glob(os.path.join(src, 'gfs.f*'))):
    h = int(f.rsplit('.f', 1)[1])
    when = (t0 + dt.timedelta(hours=h)).strftime('%Y-%m-%d_%H')
    p = ds(f, typeOfLevel='isobaricInhPa')
    lev = p['isobaricInhPa'].values
    keep = [i for i, l in enumerate(lev) if l >= 10]  # 10 hPa and down
    lev = lev[keep]
    lat = p['latitude'].values; lon = p['longitude'].values
    geo = pyw.Geo0(float(lat.min()), float(lon.min()), float(abs(lat[1] - lat[0])), float(abs(lon[1] - lon[0])))
    F = []
    plev_pa = (lev * 100).astype(float)
    def v3(name, var):
        F.append(pyw.V3dp(name, flip(p[var].values[keep]), plev_pa))
    v3('TT', 't'); v3('UU', 'u'); v3('VV', 'v'); v3('RH', 'r'); v3('GHT', 'gh')
    s2 = ds(f, typeOfLevel='heightAboveGround', level=2, stepType='instant')
    s10 = ds(f, typeOfLevel='heightAboveGround', level=10, stepType='instant')
    sf = ds(f, typeOfLevel='surface', stepType='instant')
    ms = ds(f, typeOfLevel='meanSea')
    F.append(pyw.V2d('TT', flip(s2['t2m'].values)))
    F.append(pyw.V2d('RH', flip(s2['r2'].values)))
    F.append(pyw.V2d('UU', flip(s10['u10'].values)))
    F.append(pyw.V2d('VV', flip(s10['v10'].values)))
    F.append(pyw.V2d('PSFC', flip(sf['sp'].values)))
    F.append(pyw.V2d('PMSL', flip(ms['prmsl'].values)))
    F.append(pyw.V2d('SKINTEMP', flip(sf['t'].values)))
    F.append(pyw.V2d('SOILHGT', flip(sf['orog'].values)))
    F.append(pyw.V2d('LANDSEA', flip(sf['lsm'].values)))
    F.append(pyw.V2d('SEAICE', flip(sf['ci'].values) if 'ci' in sf else np.zeros_like(flip(sf['t'].values))))
    if 'sdwe' in sf: F.append(pyw.V2d('SNOW', flip(np.nan_to_num(sf['sdwe'].values))))
    # soil: four layers 0-10, 10-40, 40-100, 100-200 cm
    try:
        sl = ds(f, typeOfLevel='depthBelowLandLayer')
        sm = np.nan_to_num(sl['soilw'].values, nan=0.25); st = sl['st'].values
        skin = flip(sf['t'].values)
        st = np.where(np.isnan(st), sf['t'].values[None], st)
        lay = ['000010', '010040', '040100', '100200']
        F.append(pyw.Vsl('SM', flip(sm[:4]), lay))
        F.append(pyw.Vsl('ST', flip(st[:4]), lay))
    except Exception as e:
        print('soil fields missing:', e)
    pyw.cinter('FILE', when, geo, F, out + '/')
    print('wrote', when, len(F), 'fields')
