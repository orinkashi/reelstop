// Reads the GPX files written by the watch app (sir/). No screen code here.
function metres(a, b) {
  const r = Math.PI / 180, x = Math.sin((b[0] - a[0]) * r / 2), y = Math.sin((b[1] - a[1]) * r / 2);
  return 2 * 6371000 * Math.asin(Math.sqrt(x * x + Math.cos(a[0] * r) * Math.cos(b[0] * r) * y * y));
}

/** -> {type, start, m, ms, km: [active ms at 1 km, 2 km…], segs: [[lat, lon]…] per part between pauses} or null */
function parseRun(gpx) {
  const segs = [], km = [];
  let m = 0, ms = 0, first = null;
  for (const part of gpx.split('<trkseg>').slice(1)) {
    const seg = [];
    let last = 0;
    for (const p of part.matchAll(/<trkpt lat="([-\d.]+)" lon="([-\d.]+)">.*?<time>([^<]+)</g)) {
      const ll = [+p[1], +p[2]], t = Date.parse(p[3]);
      if (first === null) first = t;
      if (seg.length) {
        m += metres(seg[seg.length - 1], ll);
        ms += t - last;
        while (m >= (km.length + 1) * 1000) km.push(ms);
      }
      seg.push(ll); last = t;
    }
    if (seg.length) segs.push(seg);
  }
  if (segs.reduce((n, s) => n + s.length, 0) < 2) return null;
  const start = /<metadata><time>([^<]+)/.exec(gpx), exact = /<!-- sir m=([\d.]+) ms=(\d+) -->/.exec(gpx);
  return {
    type: gpx.includes('<type>cycling') ? 'cycling' : 'running',
    start: start ? Date.parse(start[1]) : first,
    m: exact ? +exact[1] : m, ms: exact ? +exact[2] : ms, km, segs
  };
}

/** Marks the runs that beat an earlier time over the same whole kilometres: run.record = {km, ms, old}. */
function markRecords(runs) {
  const best = {};
  for (const r of [...runs].sort((a, b) => a.start - b.start)) {
    r.record = null;
    for (let n = r.km.length; n >= 1; n--) {
      const k = r.type + n, t = r.km[n - 1], old = best[k];
      if (old !== undefined && t >= old) continue;
      best[k] = t;
      if (old !== undefined && !r.record && Math.floor(old / 1000) > Math.floor(t / 1000)) r.record = { km: n, ms: t, old };
    }
  }
}

function fmtTime(ms) {
  const s = Math.floor(ms / 1000), h = Math.floor(s / 3600), two = n => String(n).padStart(2, '0');
  return (h ? h + ':' + two(Math.floor(s % 3600 / 60)) : two(Math.floor(s / 60))) + ':' + two(s % 60);
}
/** [value, unit] */
function speed(type, m, ms) {
  const unit = type === 'cycling' ? 'km/h' : 'min/km';
  if (m < 50 || ms <= 0) return ['--', unit];
  if (type === 'cycling') return [(m / ms * 3600).toFixed(1), unit];
  const s = Math.floor(ms / m);
  return [Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'), unit];
}
if (typeof module !== 'undefined') module.exports = { parseRun, markRecords, fmtTime, speed };
