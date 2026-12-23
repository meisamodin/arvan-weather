# اروان ودر — یادداشت‌های توسعه

## ساختار
- `index.html` — کل اپ (HTML + CSS + JS، بدون کتابخانه خارجی)
- `sw.js` — service worker (کش پوسته اپ برای حالت آفلاین، اعلان‌ها). با هر انتشار مقدار `V` را بالا ببرید.
- `manifest.webmanifest`, `icons/` — PWA و آیکن‌ها (معمولی + maskable)
- `privacy.html` — سیاست حریم خصوصی (لازم برای استورها)
- `dev/tests/smoke.py` — تست Playwright با داده ساختگی (بدون اینترنت): `python3 dev/tests/smoke.py out/`

## نسخه فعلی: 1.18.0 (با هر انتشار VERSION در index.html و V در sw.js بالا برود)

## tools.html
نسخه‌ای از index.html ماه قاسی (meisamodin/mah-ghasi) با این تغییرات: کلید ذخیره‌سازی `aw_tools` (جدا از ماه قاسی، چون هر دو روی یک دامنه‌اند)، فقط ابزارهای فهرست `AWT` (بدون قاعدگی/بارداری/نوزاد)، تب ابزار اجباری، هدر با دکمه بازگشت، رنگ آبی، تم از پارامتر `?th=dark|light`. برای به‌روزرسانی ابزارها، همین وصله‌ها را دوباره روی نسخه جدید ماه قاسی اعمال کنید.

## تم‌ها
`S.theme`: dyn (پویا بر اساس هوا) | dark | oled | light | sys — `applyTheme()`؛ اندازه متن `S.fs` با zoom روی تب‌ها (به‌جز نقشه و رادار).

## تب‌ها (ترتیب کارت‌ها بر اساس اهمیت)
1. اکنون: هشدارها → وضعیت فعلی + خلاصه (با مقایسه دیروز) + اشتراک → بارش ۲ ساعت آینده (minutely_15) → ساعتی ۲۴h → ۱۰ روزه → جزئیات → شاخص‌های روزانه → خورشید و ماه متحرک (ساعت طلایی/آبی، فاز ماه) → کیفیت هوا
2. پیش‌بینی: نمودار ساعتی (۴۸ ساعت / ۱۰ روز؛ دما، بارش، باد، رطوبت، UV، فشار) → جزئیات روزانه
3. کیفیت هوا: شاخص US/EU + توصیه سلامت → آلاینده‌ها (PM2.5، PM10، گرد و غبار، O3، NO2، SO2، CO) → پیش‌بینی ۷۲ ساعته → راهنما
3. رادار: بارش سراسری ایران (شبکه ۰٫۷۵ درجه minutely_15) | رادارهای کشور (RainViewer، ۹ ایستگاه IRIMO) | ماهواره ناسا IMERG (GIBS WMS، ~۷ ساعت تأخیر)
4. نقشه: باد متحرک + ۹ سطح ارتفاع + ۴۸ ساعت؛ لایه‌ها: باد، دما، بارش، گرد و غبار (air-quality API)، ابر، تندباد، زلزله (USGS)، فشار، رطوبت، برف
5. مدل‌ها: انتخاب مدل → اجماع و درجه اطمینان → نمودار مقایسه ۷ روزه → جدول → مدل‌های بدون داده → توضیحات

## منابع داده
- Open-Meteo: forecast, air-quality, geocoding (رایگان، بدون کلید؛ استفاده غیرتجاری رایگان، برای استفاده تجاری اشتراک لازم است)
- RainViewer: فقط رادار ۲ ساعت گذشته، بزرگ‌نمایی حداکثر ۷، طرح رنگ Universal Blue (از ۱ ژانویه ۲۰۲۶ ماهواره و nowcast حذف شد؛ فقط برای استفاده شخصی/آموزشی)
- کاشی نقشه: CARTO dark_all
- نام محل از GPS: BigDataCloud (reverse-geocode-client)

## مدل‌ها
هر مدل جدا درخواست می‌شود تا خطای یک مدل بقیه را خراب نکند. مدل منطقه‌ای خارج از محدوده = مقادیر null → «خارج از محدوده».
فهرست در آرایه `MODELS` داخل index.html.

## نکات
- همه داده‌ها و تنظیمات در localStorage با پیشوند `aw.`
- کش داده هر شهر ۱۰ دقیقه؛ مدل‌ها ۳۰ دقیقه
- هشدارها از پیش‌بینی ۷۲ ساعت + کیفیت هوا محاسبه می‌شوند (تابع `alerts()`)

## 1.4.0
- تب «سفر» (`renderTravel`): هوای مسیر (نقاط هر ~۴۵ کیلومتر، ETA با سرعت میانگین)، ۱۰ جاده/گردنه (`ROADS`)، کوهستان و اسکی (`PEAKS` با پارامتر elevation)، سواحل (`BEACHES`، marine API؛ برای خزر ممکن است داده نباشد)، لینک منابع رسمی (۱۴۱، irimo، airnow)
- پیش‌بینی ۱۶ روزه (روزهای ۱۱+ کم‌رنگ)؛ اقلیم و رکوردها از archive API (۳۰ سال، کش ۳۰ روزه در `aw.clim.<id>`)؛ کشاورزی (خاک، ET0، سرمازدگی، درجه-روز)
- `startFX` افکت متحرک (باران/برف/رعد/ستاره/ابر/آفتاب) پشت hero و در نمای تمام‌صفحه؛ کارت استوری PNG ۱۰۸۰×۱۹۲۰
- خلاصه صبحگاهی: Periodic Background Sync در sw.js (فقط PWA نصب‌شده روی Chrome اندروید)، تنظیمات در Cache `aw-cfg`
- store/feature-graphic-1024x500.png

## 1.5 – 1.6
- تب مدل‌ها دو نما دارد (`S.mdView`): «نقشه‌های مدل» به سبک WeatherBell (`renderWB`؛ شبکه ۱٫۵ درجه ۳۶–۶۶E، ۲۰–۴۴N، temporal_resolution=hourly_6، خطوط هم‌مقدار با marching squares، H/L، پیکان باد، مقایسه دو مدل) و «مقایسه برای شهر»
- بارش سراسری: شبکه ریز ۰٫۳ درجه برای غرب کشور (`IRW`) روی شبکه درشت؛ `RAIN_CITIES` شامل شهرهای غربی؛ دکمه‌های نمای منطقه
- منبع پیش‌بینی (`S.src`): best | blend (میانگین ۵ مدل `BLEND`) | یک مدل خاص؛ norm() انتهای null را حذف می‌کند
- طراحی: پس‌زمینه شناور (body::before/after)، کارت‌های شیشه‌ای با انیمیشن ورود، نوار پایین شناور، دمای گرادیانی

## 1.7
- اولین اجرا (`FIRST_RUN` → `onboard()`): انتخاب موقعیت/شهر؛ پرچم `aw.onb`
- شهر خانه `S.home` (برنامه با آن باز می‌شود) و ترتیب شهرها با ▲▼
- بازخورد: ایمیل با اطلاعات فنی خودکار (`techInfo()`)
- آفلاین: `offSave/offGet` (کلید `aw.off.*`) برای بارش سراسری، جاده‌ها، کوهستان، سواحل، باد ارتفاعات، کشاورزی؛ نوار «آفلاین هستید»

## 1.8 – 1.9
- کارت «دما و بارش شهرهای کشور» (`IRC` ۶۰ شهر): کمینه/بیشینه و نمای بارش سال آبی (archive، از ۱ مهر) با مقایسه پارسال؛ زدن روی شهر → `openStats` (بارش تجمعی امسال/پارسال/میانگین، بارش سالانه از ۱۳۷۰، رکوردها، روند دما). همین آمار برای شهر فعلی در تب پیش‌بینی (`fillRainStats`). کش `aw.off.st.*`
- `skyBand()`: نوار آسمان بالای صفحه بر اساس ساعت گوشی (موقعیت خورشید/ماه، سلام صبح/ظهر/عصر/شب، شمارش تا طلوع/غروب)؛ با برگشت به اپ دوباره رسم می‌شود
- `exCard()`: شاخص سلامت هوا برای ورزش هوازی (۰–۱۰۰، احساس دما، شرجی، باد، بارش، UV، AQI، گرد و غبار) با گیج متحرک و بهترین بازه ۲ ساعته

## 1.10 – 1.12
- رعد و برق: EUMETView WMS لایه `mtg_fd:li_afa` + `mtg_fd:ir105_hrfi` (`ltSetup`)
- رادار رسمی کرمانشاه: تصویر `kermanshahmet.ir/Contents/Ftp/radarpic/8sri.png` در `OFF_RADARS` (برای افزودن رادار رسمی دیگر یک ردیف اضافه کنید)
- `OREC`: رکوردهای رسمی ۲۷ شهر (IRIMO از طریق جدول‌های اقلیمی ویکی‌پدیا) در صفحه آمار
- تغییر نام شهر (✏️) و نام‌گذاری GPS بر اساس نزدیک‌ترین شهر شناخته‌شده
- نقشه‌های مدل v2: انتخاب ساعت پیش‌بینی (`WB_LEADS` تا ۳۶۰ ساعت، محدود به `WB_MAXD` هر مدل)، نمای «combo» = ارتفاع و ناهنجاری ۵۰۰ روی اروپا تا آسیا (`WB_BIG` شبکه ۴ درجه) + فشار و بارش ۶ ساعته روی ایران (`WB_BB`)

## 1.13 – 1.18
- محدودیت API: `omGate/omWeight/omOn429` (تخمین وزن هر درخواست، صف دقیقه‌ای ~۴۸۰، توقف ساعتی، ذخیره زمان توقف در `aw.omcool`)؛ کلید اختیاری `S.omKey` → دامنه‌های customer-*
- پشتیبان: `metForecast()` از api.met.no (locationforecast/complete) به ساختار D تبدیل می‌شود (`D.src='met'`)
- آمار ۳۰ ساله: `cityStats` در ۳ بخش ۱۰ ساله، کش ۲۰ روزه `aw.off.st3.*`؛ کارت اقلیم از همان داده؛ بارگذاری با دکمه
- اکنون: خلاصه هشدارها، چیپ‌های سریع، ساعتی با طلوع/غروب و بارش و باد، روزها قابل‌کلیک، pull-to-refresh، شخصی‌سازی کارت‌ها `S.hide`
- پیش‌بینی: خلاصه ۷ روز، نوار ساعتی هر روز، بازه ۴۸ساعت/۷روز/همه، نمودار نقطه شبنم و دید
- کیفیت هوا: توصیه گروه‌ها، پیش‌بینی ۴ روزه، رتبه‌بندی شهرها (`loadAQC`)
- رادار: کارت بارش ۲ ساعته، شفافیت، صاعقه روی نقشه (`S.ltOv`)؛ نقشه: لایه احساس دما و CAPE، تمام‌صفحه
- سفر: کاوشگر مکان‌ها با Overpass (`loadPOI`، دسته‌ها `POI_C`) و نقشه داخلی `poiMap`؛ دوربین‌ها `S.cams`
- مدل‌ها: ۱۵ مدل و ۲۷ پارامتر، پیش‌بینی گروهی ensemble-api (`fillEns`)

## v1.23.0
- City search: built-in list of 616 Iranian cities (`IC_RAW`): 484 county centres (coordinates from GeoNames, via sajaddp/list-of-cities-in-Iran county-centers) + 132 towns from babaie774/iran-geography-data (MIT, filtered within 320 km of province centre). Local hits first, Open-Meteo geocoder results inside Iran snapped to local names (6 km), old saved names like «قلعه آب دانان» auto-renamed.
- Radar «بارش سراسری»: grids lightened (IR 1.5°, west .75° → 154+117 locations), storm vars fetched in the same request, cached frame painted first, queue countdown via `OM.onWait`. Map grid requests are now cancellable (`getJSON(url,ms,chk)`), so the map tab no longer eats the per-minute quota after leaving it — this was the cause of the endless «در حال دریافت».
- Lightning view: model storm-mass layer (cloud cover + CAPE + ⚡ thunder codes, now/+3…+12h), per-source status, city list of forecast thunder; latest LI frame requested without TIME.

## v1.24.0
- `nowObsCheck()`: when the model says dry "now", samples the latest RainViewer tile (z7, ±6 km, alpha>40, ≥15% of pixels) and the nearest METAR within 45 km (wx RA/DZ/SN/SH/TS/GR/PL, <90 min). If either shows precipitation, `D.current` is overridden (`_ov`, original code in `_mc`), a banner explains the correction, nowcast text adapts, and page rain/snow FX start. Requires RainViewer tile CORS (createImageBitmap + getImageData).

## v1.25.0 — Android app
- `android/`: native WebView wrapper (package `ir.arvanping.arvanweather`, adapted from Lunar cycle's). Web files are bundled into `assets/www` by `.github/workflows/android.yml`; auto-update from `update.json` (main + dl branch + GitHub Pages), never forced.
- Bridge `MGNative` (same names as Lunar cycle): `wxCfg(json)` (city lat/lon/name, unit, morning on/time, rain/severe alerts, optional Open-Meteo key), `widget(json)` (fresh numbers after each load), `reqNotif`, `notify`, `share`, `saveFile`…
- `WxJob` (Java): every ~30 min (inexact alarm) fetches Open-Meteo for the chosen city → widgets (`WxWidget` 2×2, `WxWidgetWide` 4×2 with 5 hours), «بارش نزدیک است» (minutely_15, once per 3 h), severe weather in 24 h (thunder, gusts ≥60, ≥40°C, frost, heavy snow; once per kind per day), morning summary at `mtime`.
- Web: settings rows `#appSet` (in app only), APK download row and an install bar `#apkBar` for website visitors on Android (again after 3 days if dismissed).
- `stats.html`: downloads from GitHub releases + jsDelivr.
- Signing: repo secrets KEYSTORE_B64, KEYSTORE_PASS, KEY_ALIAS (without them the workflow builds a debug APK artifact only, no release).

## v1.26.0
- «هشدارهای من» (`RULES`, `S.rules`, `myCard/myHits/myEdit`): user rules (temp below/above, daily rain, gusts, UV, any snow, AQI) checked over 48 h on the Now tab (card key `my`); sent to the app in `wxCfg.rules` and checked in `WxJob` in the background (one notification per rule per day).
- Forecast tab: «مقایسه با شهر دیگر» (`cmpCard/cmpFill`, 7 days, cache 30 min `aw.cmp.*`) and «۳۰ روز گذشته» (`pastCard/pastFill`, forecast API past_days=31, cache 6 h `aw.past30.*`).
- App: tomorrow's summary in the evening (`eve`, `etime`, alarm `aw.evening`), «بارش بند می‌آید» (`stop`), AQI>150 alert (`aqi`, air-quality API).
- App: optional temperature in the status bar (`bar`, ongoing silent notification 799 with a drawn number icon, channel aw_bar).

## v1.27.0
- Now tab: «بهترین زمان برای…» (`ACTS`, `actScore`, `plCard`, card key `pl`; 10 activities scored hour by hour for 48 h, best 3 windows) and «زلزله‌های نزدیک» (`eqCard/eqFill`, key `eq`; USGS 7 days, ≤300 km, uses `loadEQ`/`hav`).
- Forecast tab: «هوای یک روز در گذشته» (`hisCard/hisGo`, archive API from 1940).
- App: nearby earthquake alert (`quake`; USGS 2.5_day, M4+, ≤250 km, last 3 h, once per quake).

## v1.28.0
- Source «🧠 ترکیب هوشمند» (`S.src='smart'`, `SMART` weights, `SM_URL`, `smartBlend`): weighted mean of 7 models (ECMWF IFS .27, AIFS .23, UKMO .14, ICON .13, GFS .09, GraphCast .08, ARPEGE .06); weights renormalised when a model has no value.
- More single-model sources in settings: GraphCast, ECMWF HRES 9 km, UKMO Global 10 km (`ukmo_global_deterministic_10km` also added to `MODELS`).
- Now tab «اتفاق‌نظر مدل‌ها» (`agCard/agFill`, card key `ag`, cache 30 min `aw.agree.*`): for 4 days, max-temp range across the 7 models, how many give rain/snow, and a confidence level.

## 1.30.0 — 50 big features
- Language: `S.lang` ('fa'|'en', also `?lang=`). A head script (dev/i18n-head.js, inlined) patches Intl/toLocale* to en (Gregorian, Latin digits), sets dir=ltr and translates every Persian text run in the DOM with `en.json` (1480 UI strings + city/province names) via MutationObserver; `window.awT()` for strings sent to native. New code uses `T(fa,en)`.
- Onboarding: language step (`obLang`) → city (old sheet) → alerts + tips (`obN`).
- Updates: web banner compares `VERSION` of a fresh index.html; "What's new" sheet (`NEWS`, `seenVer`); settings: version, check update (APP.checkUpdate), transfer link `#cfg=` (no API keys), deep link `?city=lat,lon,name`, high contrast `S.hc`, reduce motion `S.rm`, settings search, keyboard shortcuts.
- Now tab: `sx` advanced indices (CAPE/LI thunder, fog, heat index/WBGT, wet-bulb, wind chill, pressure swing, snow line, cloud base, precip type 48h) and `lx` life & energy (sleep, car frost, snow day, solar kWh/kWp, drone/kite, HDD/CDD, sunburn time) from one cached request `x130.<id>`.
- Forecast tab: tools (read aloud TTS, 16-day CSV, city link), `py` this day in 10 years + possible record, `oc` occasions, `as` sky calendar + moon month, `fl` GloFAS flood, `td` tides (Gulf coast only), `eo` NASA EONET, `kp` NOAA Kp, `rg` rain gauge diary (`rgLog`). Travel tab: trip weather by date (forecast ≤16 d, else 10-year climate).
- App: cfg gets `lang`, `cm` (commute times), `more` (up to 4 other cities). WxJob: English notifications (`EN`, `TR`), history `nlog` (bridge `nlog()`), commute alert 20–100 min before, severe alerts for other cities, `days` for the new 4×1 widget (WxWidgetDays) and 1×1 widget (WxWidgetMini); bridge `widgetDays()`.
- Tests: smoke.py now answers the language step, mocks flood/EONET/SWPC/tides and runs an English pass (`EN_LEFT` = Persian text left untranslated).

## 1.32.0 — accuracy pack (50 more)
- `vf` verification: Previous Runs API per model (`pr.<id>`, 6 h), 24 h-forecast MAE + rain hit rate over 10 days, forecast change since yesterday's run, yesterday forecast vs actual; `S.localSkill` reweights `SMART` by local MAE (`skill.<id>`).
- Model run times from `api.open-meteo.com/data/<model>/static/meta.json`; reloads when a newer run lands.
- `obc`: IDW of nearest 3 METARs, bias-corrected next 12 h (e-folding 6 h), personal correction `pcorr.<id>` (6 h), TAF of nearest airport decoded.
- `prb`: GEFS+ECMWF ENS (82 members, `ens82.<id>`): P(rain≥1/≥10), frost, 35°+, gust 50+, snow, 10–90% high, daily confidence, 7-day total percentiles, rain-at-hour query.
- `sy` (`x132.<id>`): 500 hPa trough/ridge, cold front, inversion (BLH<300 m, calm, warm 925), hail, 3 h flash flood, road ice (soil 0 cm), dust storm, snow depth & SLR, model sounding 1000–300 hPa, 15-min 24 h chart with slider, auto discussion.
- `an`: per-day anomaly/percentile vs 10-year ±7 days, 90-day drought index; wind rose; exact elevation per city (`c.elev` → `&elevation=`).
- WxJob: tomorrow-forecast-change alert (`fcm_<date>`, ≥4° or +40% rain), hail (96/99), night fog (RH≥97, wind<8), 8° drop in 6 h.

## 1.34.0 — design tools, more models, everyday guide
- Design: card fold by tapping h3 (`fold`), long-press = pin to top (`pins`), sticky quick-jump bar (`#jump`, ≥6 cards), `S.simple` hides `PRO` cards, `S.cpt` compact, pull-to-refresh, swipe tabs (`S.swipe`), back-to-top. `decorate()` runs after renderAll/go.
- Models: +ARPEGE World/Europe, JMA GSM, KMA GDPS, GEM Global, NOAA AIGFS in MODELS (+srcSel); ICON-EU note (covers W/central Iran); ENS_M +MOGREPS-G, ACCESS-GE, AIFS ENS; `S.src='mega'` = 11-model consensus via BLEND (mutated on load); probabilities now GEFS+ENS+ICON EPS+GEM (`ens143.<id>`); local skill shown next to model chips.
- `ev` everyday guide: 30 indices from `x130` cache + D + AQ + `py` archive cache; each can be hidden via `S.hide` key `e_<key>`.

## 1.36.0 — detail pack
- `dtLoad` (`x136.<id>[&models]`): 16-day hourly with 24 variables, respects a single-model source and `c.elev`.
- Forecast tab: `mg` meteogram SVG (7 days, 6 px/hour: temp/dew/feels, precip bars + prob, cloud high/mid/low bands, wind arrows every 3 h + gust, pressure, night shading; tap = `hourInfo`), `pf` written period forecast (4 periods × 7 days), full hourly table sheet `fullSheet()` (17 columns, CSV of all variables), `xs` cross-section from `syLoad` (6 h × 6 levels), `mn` 10-year monthly normals from `py.<id>`, `ct` all-cities table (one multi-location request, ≤12 cities).
- Air tab: `pol` 4-day pollutant chart with cleanest 3 h and worst hour.

## 1.38.0 — all models + professional indices
- MODELS: +ICON Global, GFS Global, ECMWF IFS 9 km and 13 regional models (ICON-D2, AROME, UKV, JMA MSM, KMA LDPS, HRDPS, HRRR, NBM, NAM, HARMONIE, KNMI, MET Nordic, ICON-CH1); ENS_M +ICON Global, ICON-EU, GEFS 0.5, ECMWF ENS 0.4. Unknown ids only fail their own fetch.
- `px` card (`pxLoad` → `x138.<id>`, 49 hourly vars incl. pressure levels, soil layers, GTI with tilt=|lat|; falls back to a smaller set on 400): ~42 indices in 8 groups (thermal comfort/health, instability, fire, agriculture/soil, energy, aviation, astronomy, construction). Formulas: Humidex, Thom DI, Missenard, THI, K-index, Total Totals, SWEAT, 850–500 shear, ventilation index, Fosberg FFWI, Angström, Chandler BI, FAO-56 ET₀, VPD, De Martonne, density altitude, etc.

## 1.40.0 — 3D design
- `S.d3` (default on, html.d3): glass-depth cards with layered shadows and a pointer-following light (`--mx/--my`), mouse tilt (rAF), extruded hero temperature (stacked drop-shadows), floating tab bar with raised active button, 3D chips/buttons/switches, rounded dark sheets (light-theme overrides), shimmer skeletons, `#d3bg` blurred depth blobs (gyro parallax on Android).
- `icon3()` replaces `icon()` when d3: shared defs (sun/moon radial gradients, volumetric cloud gradients, glossy drops, bolt) + drop-shadow filter; keeps `.drop/.flake/.bolt` animations.
- Reduce motion (`S.rm`/OS) disables tilt and animations.

## 1.42.0 — look + use
- Look: Vazirmatn (jsdelivr, `S.font`), accent palette `S.acc` (--acc/--acc2/--acc3), icon packs `S.ipack` (3d/flat/emoji; flat kept in `window.__flatIcon`), haptics `S.hap` (APP.vibrate or navigator.vibrate).
- Now tab (`v142Now` after hero): weather stories (`stories()`, 5.2 s slides, tap halves), `gz` dashboard (compass needle, arc gauges, 3D moon with mask terminator), `hb3` 3D 24 h bars, `ask` offline question parser (`askAnswer`: day words/weekdays, rain/snow/when/wind/pollution/wear/temp/fog).
- Settings: data saver `S.saver` (replaces heavy *Fill with a load link), offline pack for ≤15 cities into `cache.<id>` (`offAt`), `.ics` export of alert days.
