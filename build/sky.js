/* The sky over the campus on /home-draft-1: where the sun and moon really are at Ropar, and the weather there.
   Weather comes from Open-Meteo (free, no key, CC BY 4.0). Nothing about the visitor is sent, only the campus's own position. */
var SKY = (function(){
'use strict';
var R = Math.PI / 180, LAT = 30.97, LON = 76.47, KEY = 'thirtyatrpr_sky', SEEN = 'thirtyatrpr_seen_air', data = null, asked = 0, seen = null;
var URL_ = 'https://api.open-meteo.com/v1/forecast?latitude=' + LAT + '&longitude=' + LON + '&timezone=Asia%2FKolkata&past_days=1&forecast_days=7', F = 'temperature_2m,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m,visibility';

/* ---- sun and moon: Meeus's formulas with their main terms, the moon seen from Ropar rather than the Earth's
   centre, and both lifted by the air near the horizon. Good to about a twentieth of a degree. x is east, y up, z south ---- */
function place(ra, dec, d, far){   // far: distance in Earth radii, when it is near enough to matter
  var H = R * (280.46062 + 360.98564737 * d + LON) - ra, f = R * LAT;
  var az = Math.atan2(Math.sin(H), Math.cos(H) * Math.sin(f) - Math.tan(dec) * Math.cos(f)) + Math.PI, alt = Math.asin(Math.sin(f) * Math.sin(dec) + Math.cos(f) * Math.cos(dec) * Math.cos(H));
  if(far) alt -= Math.asin(Math.cos(alt) / far);
  var h = alt / R; if(h > -2) alt += R * Math.max(0, 1.02 / Math.tan(R * (h + 10.3 / (h + 5.11))) / 60) * Math.min(1, (h + 2) / 1.2);
  return { alt: alt / R, az: az, dir: [Math.sin(az) * Math.cos(alt), Math.sin(alt), -Math.cos(az) * Math.cos(alt)] };
}
function days(iso, t){ var p = iso.split('-'); return Date.UTC(+p[0], p[1] - 1, +p[2], 0, t - 330) / 864e5 - 10957.5; }   // since noon on 1 January 2000, in Greenwich
// The star sphere: where its three axes point over Ropar (towards 0 h, 6 h and the pole), as the columns of a turn.
function sphere(d){
  var s = R * (280.46062 + 360.98564737 * d + LON), f = R * LAT, S = Math.sin(s), C = Math.cos(s), sf = Math.sin(f), cf = Math.cos(f);
  return [-S, C * cf, C * sf, C, S * cf, S * sf, 0, sf, -cf];
}
// The star list as this year's directions: the Earth's axis has swung about a third of a degree since the list's year.
function stars(){
  var T = (Date.now() / 864e5 - 10957.5) / 365.25, pts = [], lines = [], names = [];
  STARS.forEach(function(c){
    var v = c[1].map(function(s){ var a = R * s[0] * 15, d = R * s[1], q = a + R * T * (46.1 + 20.04 * Math.sin(a) * Math.tan(d)) / 3600; d += R * T * 20.04 * Math.cos(a) / 3600; return [Math.cos(d) * Math.cos(q), Math.cos(d) * Math.sin(q), Math.sin(d), s[2], s[3] || 0]; }), m = [0, 0, 0];
    v.forEach(function(s){ if(s[3] < 9) pts.push.apply(pts, s); for(var i = 0; i < 3; i++) m[i] += s[i] / v.length; });
    c[2].forEach(function(r){ for(var i = 1; i < r.length; i++) lines.push.apply(lines, v[r[i - 1]].concat(v[r[i]])); });
    if(c[0]) names.push({ name: c[0], dir: m });
  });
  return { pts: pts, lines: lines, names: names };
}
function bodies(iso, t){   // t: minutes after midnight in India
  var d = days(iso, t), e = R * 23.4397;
  var S = function(x){ return Math.sin(R * x); }, C = function(x){ return Math.cos(R * x); };
  var M = 357.52911 + .98560028 * d, L = R * (280.46646 + .98564736 * d + 1.9146 * S(M) + .02 * S(2 * M) - .0057);
  var sun = place(Math.atan2(Math.sin(L) * Math.cos(e), Math.cos(L)), Math.asin(Math.sin(e) * Math.sin(L)), d);
  var D = 297.85019 + 12.19074912 * d, N = 134.9634 + 13.06499295 * d, A = 93.27209 + 13.22935024 * d;   // elongation, anomaly, distance from the node
  var l = R * (218.31645 + 13.17639648 * d + 6.2888 * S(N) + 1.274 * S(2 * D - N) + .6583 * S(2 * D) + .2136 * S(2 * N) - .1851 * S(M) - .1143 * S(2 * A) + .0588 * S(2 * D - 2 * N) + .0571 * S(2 * D - M - N) + .0533 * S(2 * D + N) + .0458 * S(2 * D - M) - .0409 * S(M - N) - .0347 * S(D) - .0304 * S(M + N));
  var b = R * (5.1281 * S(A) + .2806 * S(N + A) + .2777 * S(N - A) + .1732 * S(2 * D - A) + .0554 * S(2 * D - N + A) + .0463 * S(2 * D - N - A) + .0326 * S(2 * D + A));
  var far = (385001 - 20905 * C(N) - 3699 * C(2 * D - N) - 2956 * C(2 * D) - 570 * C(2 * N)) / 6378;
  var moon = place(Math.atan2(Math.sin(l) * Math.cos(e) - Math.tan(b) * Math.sin(e), Math.cos(l)), Math.asin(Math.sin(b) * Math.cos(e) + Math.cos(b) * Math.sin(e) * Math.sin(l)), d, far);
  moon.lit = (1 - (sun.dir[0] * moon.dir[0] + sun.dir[1] * moon.dir[1] + sun.dir[2] * moon.dir[2])) / 2;
  return { sun: sun, moon: moon };
}

/* ---- colours by the sun's height: sunlight, soft light, top of the sky, horizon, glow round the sun ---- */
var STEPS = [
  [-18, [.2, .23, .38], [.36, .38, .58], [.03, .04, .15], [.13, .14, .34], [0, 0, 0]],
  [-8, [.17, .18, .3], [.4, .4, .62], [.09, .1, .32], [.38, .3, .55], [.3, .12, .12]],
  [-2, [.3, .16, .12], [.5, .43, .6], [.2, .2, .5], [.96, .5, .42], [.75, .3, .08]],
  [3, [.85, .45, .2], [.52, .46, .58], [.3, .4, .74], [1, .68, .44], [.6, .32, .08]],
  [10, [.85, .62, .36], [.52, .53, .62], [.3, .57, .92], [.98, .86, .68], [.32, .2, .06]],
  [24, [.68, .61, .48], [.54, .59, .69], [.2, .58, .98], [.74, .91, 1], [.1, .08, .04]]
];
function mix(a, b, k){ return a.map(function(v, i){ return v + (b[i] - v) * k; }); }
function css(c){ return 'rgb(' + c.map(function(v){ return Math.round(Math.max(0, Math.min(1, v)) * 255); }).join() + ')'; }
function light(iso, t, w){
  var o = bodies(iso, t), a = o.sun.alt, i = 0; while(i < STEPS.length - 2 && a > STEPS[i + 1][0]) i++;
  var k = Math.max(0, Math.min(1, (a - STEPS[i][0]) / (STEPS[i + 1][0] - STEPS[i][0]))), c = STEPS[i].slice(1).map(function(v, q){ return mix(v, STEPS[i + 1][q + 1], k); });
  var g = Math.max(0, w.cloud - .45) / .55, dull = Math.max(g * (w.rain ? 1 : .8), w.fog * .85), y = Math.max(.1, (c[3][0] + c[3][1] + c[3][2]) / 3), moon = o.moon.alt > 0 ? o.moon.lit : 0;
  c[0] = c[0].map(function(v){ return v * (1 - dull * .82) * (a < -6 ? .45 + .55 * moon : 1); }); c[1] = mix(c[1], c[1].map(function(){ return (c[1][0] + c[1][1] + c[1][2]) / 3 * (w.storm ? .8 : w.rain ? .95 : 1.06); }), dull);
  c[2] = mix(c[2], [y * .55, y * .6, y * .68], dull); c[3] = mix(c[3], w.fog > g ? [y * .9, y * .91, y * .92] : [y * .76, y * .8, y * .86], dull); c[4] = c[4].map(function(v){ return v * (1 - dull); });
  // Shadows fall from the sun, then from the moon; with neither up, a soft light from above.
  var s = a > -3 ? o.sun.dir : o.moon.alt > 6 ? o.moon.dir : [-.45, .75, .5], h = Math.hypot(s[0], s[2]) || 1, up = Math.max(.12, s[1]), n = Math.hypot(h, up);
  return { dir: [s[0] / n, up / n, s[2] / n], sun: c[0], amb: c[1], top: c[2], low: c[3], halo: c[4], sunAt: o.sun.dir, moonAt: o.moon.dir, alt: a, sky: [css(c[2]), css(c[3])],
    night: Math.max(0, Math.min(1, (3 - a) / 7)), up: a > -.83, az: o.sun.az, moonAlt: o.moon.alt, moonAz: o.moon.az, moonLit: o.moon.lit, eq: sphere(days(iso, t)) };
}

/* ---- weather ---- */
function name(c){ return c >= 95 ? 'Thunderstorm' : c === 65 || c === 67 || c === 82 ? 'Heavy rain' : c === 63 || c === 81 ? 'Rain' : c >= 61 ? 'Light rain' : c >= 51 ? 'Drizzle' : c >= 45 ? 'Fog' : c === 3 ? 'Cloudy' : c === 2 ? 'Partly cloudy' : c === 1 ? 'Mostly clear' : 'Clear'; }
function shape(v){
  var c = v.weather_code || 0, vis = v.visibility == null ? 2e4 : v.visibility, d = R * ((v.wind_direction_10m || 0) + 180), kmh = v.wind_speed_10m || 0, s = kmh / 3.6, foggy = c === 45 || c === 48 || vis < 1000, near = v.near, hazy = near && !foggy && c < 51 && vis <= 5100;
  return { cloud: Math.max((v.cloud_cover || 0) / 100, c >= 51 ? .75 : 0), rain: c >= 95 ? 1 : { 'Heavy rain': 1, Rain: .7, 'Light rain': .42, Drizzle: .22 }[name(c)] || 0, storm: c >= 95,
    fog: Math.max(foggy ? .6 : 0, .95 * Math.max(0, Math.min(1, 1 - Math.log(Math.max(vis, 50) / 200) / 3.91))),   // 200 m hides nearly everything, 10 km nothing
     wind: [Math.sin(d) * s, -Math.cos(d) * s], gust: (v.wind_gusts_10m || kmh * 1.4) / 3.6, kmh: v.wind_speed_10m == null ? null : Math.round(kmh), gustKmh: v.wind_gusts_10m ? Math.round(v.wind_gusts_10m) : null,
    from: ['north', 'north-east', 'east', 'south-east', 'south', 'south-west', 'west', 'north-west'][Math.round((v.wind_direction_10m || 0) / 45) % 8], temp: v.temperature_2m == null ? null : Math.round(v.temperature_2m), name: foggy && c < 51 ? 'Fog' : hazy ? (v.damp >= 80 ? 'Mist' : 'Haze') : name(c), live: true };
}
var CALM = { cloud: .18, rain: 0, storm: false, fog: 0, wind: [1.6, .6], gust: 2.5, kmh: null, temp: null, name: '', live: false };
var TRY = [null, ['Clear', 0, 5, 6, 2e4], ['Clouds', 2, 55, 14, 2e4], ['Light rain', 61, 85, 10, 9e3], ['Thunderstorm', 95, 100, 38, 5e3], ['Haze', 0, 10, 4, 2500], ['Fog', 45, 60, 3, 250], ['Windy', 1, 30, 45, 2e4]], tried = 0;
function at(iso, t, now){
  if(tried){ var p = TRY[tried], w = shape({ weather_code: p[1], cloud_cover: p[2], wind_speed_10m: p[3], wind_direction_10m: 300, visibility: p[4] }); w.name = p[0]; w.trial = true; return w; }
  if(!data) return CALM;
  // Now: the forecast's own visibility misses most winter haze, so what Chandigarh airport measured in the last two hours counts instead.
  if(now && data.current && Date.now() - data.got < 36e5) return shape(seen && Math.abs(Date.now() - seen.t) < 72e5 ? Object.assign({}, data.current, { visibility: seen.vis, damp: seen.damp, near: true, weather_code: seen.vis >= 1000 && /^4[58]$/.test(data.current.weather_code) ? 3 : data.current.weather_code }) : data.current);
  var h = data.hourly, i = h.time.indexOf(iso + 'T' + ('0' + Math.min(23, Math.round(t / 60))).slice(-2) + ':00'), v = {};
  if(i < 0 || h.weather_code[i] == null) return CALM;
  F.split(',').forEach(function(k){ v[k] = h[k][i]; }); return shape(v);
}
var AIR = 'https://mesonet.agron.iastate.edu/api/1/currents.json?station=VICG&network=IN__ASOS';   // Chandigarh airport's reports, kept by Iowa State University: free, no key
function look(done){
  try { var c = JSON.parse(localStorage.getItem(SEEN)); if(c && c.vis >= 0) seen = c; } catch(e){}
  fetch(AIR, { credentials: 'omit', referrerPolicy: 'no-referrer' }).then(function(r){ if(!r.ok) throw 0; return r.json(); }).then(function(j){
    var o = j.data && j.data[0]; if(!o || typeof o.vsby !== 'number' || !o.utc_valid) return; seen = { t: Date.parse(o.utc_valid), vis: Math.round(o.vsby * 1609.34), damp: o.relh || 0 }; try { localStorage.setItem(SEEN, JSON.stringify(seen)); } catch(e){} done();
  }).catch(function(){});
}
// A saved forecast can still cover a whole day after its current reading expires.
var saved, pending = false;
function temperatures(iso){
  var h = (data || saved || {}).hourly;
  if(!h || !h.temperature_2m) return null;
  var i = h.time.indexOf(iso + 'T00:00'), out = [];
  if(i < 0) return null;
  for(var n = 0; n < 24; n++){
    var v = h.temperature_2m[i + n];
    if(h.time[i + n] !== iso + 'T' + ('0' + n).slice(-2) + ':00' || typeof v !== 'number' || !isFinite(v)) return null;
    out.push(v);
  }
  return out;
}
function load(done){
  if(!data){ try { var c = JSON.parse(localStorage.getItem(KEY)); if(c && c.hourly && c.hourly.time){ saved = c; if(Date.now() - c.got < 9e5) data = c; } } catch(e){} if(data){ look(done); return done(); } }
  if(Date.now() - asked < 9e5 || (data && Date.now() - data.got < 9e5)) return; asked = Date.now(); look(done);
  pending = true; fetch(URL_ + '&current=' + F + '&hourly=' + F, { credentials: 'omit', referrerPolicy: 'no-referrer' }).then(function(r){ if(!r.ok) throw 0; return r.json(); }).then(function(j){
    pending = false; if(!j.hourly || !j.hourly.time) return done(); data = { got: Date.now(), current: j.current, hourly: j.hourly }; try { localStorage.setItem(KEY, JSON.stringify(data)); } catch(e){} done();
  }).catch(function(){ pending = false; done(); });   // no weather: the page keeps its plain clear sky
}
return { temperatures: temperatures, pending: function(){ return pending; }, light: light, stars: stars, place: place, days: days, at: at, load: load, bodies: bodies, next: function(){ tried = (tried + 1) % TRY.length; }, live: function(){ tried = 0; } };
})();
