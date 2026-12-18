// רייטינג 2K, web version (for iPhone and any browser).
// Reads the same JSON files the scraper publishes on the repository's `data` branch.
import { sortMovers } from "./sorter.js";

const REPO = "elinadavbeck2012-cpu/2k-Ratings";
const DATA = `https://raw.githubusercontent.com/${REPO}/data`;
const APK = `https://github.com/${REPO}/releases/latest/download/2K-Ratings.apk`;
const POSITIONS = ["PG", "SG", "SF", "PF", "C"];
const ERAS = { current: "נוכחי", classic: "קלאסי", alltime: "כל הזמנים" };

const S = {
  meta: null, current: [], history: null, eras: { classic: null, alltime: null }, photos: null,
  movers: {}, status: "loading", lastSync: Number(localStorage.getItem("lastSync") || 0),
  top: { era: "current", pos: "All", attr: "ovr" }, moversSort: "rating", query: "",
};

// ---------- data ----------
async function getJSON(path) {
  const bust = Math.floor(Date.now() / 60000); // new URL each minute, so the CDN copy is fresh
  const r = await fetch(`${DATA}/${path}.json?t=${bust}`, { cache: "no-store" });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(`HTTP ${r.status}`);
  return r.json();
}

async function sync() {
  S.status = "syncing"; paintBanner();
  try {
    const meta = await getJSON("meta/state");
    if (!meta) { S.status = "unpublished"; render(); return; }
    const sameCurrent = S.meta && S.meta.currentVersion === meta.currentVersion && S.current.length;
    const sameEras = S.meta && S.meta.erasVersion === meta.erasVersion;
    S.meta = meta;
    if (!sameCurrent) {
      const [cur, hist] = await Promise.all([getJSON("current/latest"), getJSON("history/current")]);
      S.current = cur?.players || [];
      S.history = hist;
      S.movers = {};
    }
    if (!sameEras) { S.eras = { classic: null, alltime: null }; loadEras(); }
    if (!S.photos || S.photosVersion !== meta.headshotsVersion) {
      getJSON("headshots/all").then((d) => { S.photos = d; S.photosVersion = meta.headshotsVersion; render(); }).catch(() => {});
    }
    if (!localStorage.getItem("lastSeenUpdate")) localStorage.setItem("lastSeenUpdate", meta.latestUpdate || "");
    S.status = "ok";
    S.lastSync = Date.now(); localStorage.setItem("lastSync", String(S.lastSync));
  } catch (e) {
    S.status = navigator.onLine === false ? "offline" : (S.meta ? "offline" : "error");
  }
  render();
}

let erasLoading = null;
function loadEras() {
  if (erasLoading) return erasLoading;
  erasLoading = Promise.all(["classic", "alltime"].map(async (e) => {
    try { S.eras[e] = (await getJSON(`eras/${e}`))?.players || []; } catch { S.eras[e] = S.eras[e] || null; }
  })).then(() => { erasLoading = null; render(); });
  return erasLoading;
}

async function loadMovers(id) {
  if (S.movers[id]) return S.movers[id];
  try {
    const doc = await getJSON(`updates/${id}`);
    S.movers[id] = doc || { id, movers: [], label: "" };
  } catch { S.movers[id] = { id, movers: [], label: "", failed: true }; }
  return S.movers[id];
}

const players = (era) => (era === "current" ? S.current : S.eras[era] || []);
const findPlayer = (era, id) => players(era).find((p) => p.id === id);

// ---------- formatting ----------
const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const parseDate = (iso) => (iso ? new Date(`${iso.slice(0, 10)}T12:00:00`) : null);
const pad = (n) => String(n).padStart(2, "0");
function fmtDate(iso) {
  const d = parseDate(iso); if (!d || isNaN(d)) return "תאריך יעודכן";
  return `${pad(d.getDate())}.${pad(d.getMonth() + 1)}.${d.getFullYear()}`;
}
function shortDate(iso) { const d = parseDate(iso); return d && !isNaN(d) ? `${d.getDate()}.${d.getMonth() + 1}` : esc(iso); }
function daysUntil(iso) {
  const d = parseDate(iso); if (!d) return null;
  const t = new Date(); t.setHours(12, 0, 0, 0);
  return Math.round((d - t) / 86400000);
}
function eventName(label = "") {
  const l = label.toLowerCase();
  if (l.includes("launch")) return "רייטינג השקה";
  if (l.includes("all-star")) return "סוף שבוע האולסטאר";
  if (l.includes("playoffs")) return "פלייאוף, סיבוב ראשון";
  if (l.includes("semifinal")) return "חצי גמר אזורי";
  if (l.includes("conference finals")) return "גמר אזורי";
  if (l.includes("finals")) return "גמר ה-NBA";
  return "עדכון רייטינג";
}
const tier = (r) => (r >= 90 ? "elite" : r >= 80 ? "green" : r >= 70 ? "blue" : "gray");
const badge = (r, cls = "") => `<span class="badge ${tier(r)} ${cls}">${r ?? "?"}</span>`;
function chg(c) {
  if (c == null) return "";
  const cls = c > 0 ? "up" : c < 0 ? "down" : "same";
  return `<span class="chg ${cls}" dir="ltr">${c > 0 ? "+" : ""}${c}</span>`;
}
const counts = (up, down) => `<div class="stats"><span><b class="cu">▲ ${up}</b> עלו</span><span><b class="cd">▼ ${down}</b> ירדו</span></div>`;
// Player photo (ESPN). Small resized copy in lists; initials when there is no photo.
function photo(p, cls = "") {
  const id = S.photos?.ids?.[p.id];
  const ini = esc((p.n || "").split(/\s+/).map((w) => w[0] || "").slice(0, 2).join(""));
  if (!id) return `<span class="av ${cls}"><i>${ini}</i></span>`;
  const full = `${S.photos.base}${id}.png`;
  const src = cls === "xl" ? full
    : `https://a.espncdn.com/combiner/i?img=/i/headshots/nba/players/full/${id}.png&w=120&h=88`;
  return `<span class="av ${cls}"><i>${ini}</i><img src="${src}" alt="" loading="lazy" decoding="async"
    onerror="this.src!=='${full}'?this.src='${full}':this.remove()"></span>`;
}
const bdi = (s) => `<bdi>${esc(s)}</bdi>`;
const posText = (p) => (p || []).join("/");
const eraTag = (e) => `<span class="tag era-${e}">${ERAS[e]}</span>`;
const statusTag = (official) => `<span class="tag ${official ? "official" : "expected"}">${official ? "רשמי" : "צפוי"}</span>`;
const fold = (s) => s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[’'`.]/g, "").toLowerCase();

// ---------- screens ----------
function title(t, kicker = "NBA 2K27") { return `<header class="title"><div class="kicker">${kicker}</div><h1>${t}</h1></header>`; }
function backBar(t) { return `<div class="backbar"><button class="back" data-back>‹ חזרה</button><span>${t}</span></div>`; }
const empty = (msg) => `<div class="empty">${msg}</div>`;

function schedule() { return S.meta?.schedule || []; }
function nextUpdate() { return schedule().find((e) => e.status !== "past"); }
function latestEntry() {
  const id = S.meta?.latestUpdate; return schedule().find((e) => e.date === id) || (id ? { date: id, label: "" } : null);
}

function viewHome() {
  if (!S.meta) return title("רייטינג 2K") + (S.status === "loading" || S.status === "syncing" ? empty("טוען נתונים...") : "");
  const latest = latestEntry(), next = nextUpdate();
  const seen = localStorage.getItem("lastSeenUpdate");
  const fresh = latest && seen && seen !== latest.date;
  const doc = latest && S.movers[latest.date];
  if (latest && !doc) loadMovers(latest.date).then(() => route() === "home" && render());
  const ms = doc?.movers || [];
  const up = ms.filter((m) => m.new > m.old).length, down = ms.filter((m) => m.new < m.old).length;
  const days = next ? daysUntil(next.date) : null;
  const top5 = [...S.current].sort((a, b) => b.o - a.o).slice(0, 5);
  return `${title("רייטינג 2K")}
  ${fresh ? `<button class="card newupdate" data-go="#/movers/${latest.date}">🔔 עדכון רייטינג חדש ב-2K זמין!<small>הקישו לצפייה בטבלת השינויים</small></button>` : ""}
  ${latest ? `<section class="card hero">
    <div class="row"><span class="dim b grow">העדכון האחרון</span>${statusTag(true)}</div>
    <div class="big">${fmtDate(latest.date)}</div>
    <div class="dim">${eventName(latest.label)}</div>
    ${doc ? `${counts(up, down)}` : ""}
    <button class="btn" data-go="#/movers/${latest.date}">Top Rating Movers של העדכון</button>
  </section>` : ""}
  <section class="card">
    <div class="row"><span class="dim b grow">העדכון הבא</span>${next ? statusTag(next.official) : ""}</div>
    ${next ? `<div class="big">${fmtDate(next.date)}</div><div class="dim">${eventName(next.label)}</div>
      ${days != null ? `<div class="gold b">${days > 1 ? `בעוד ${days} ימים` : days === 1 ? "מחר" : days === 0 ? "היום" : "באיחור, ממתינים לעדכון"}</div>` : ""}
      <div class="dim small">בדרך כלל ביום חמישי, בין 19:00 ל-20:00 (שעון ישראל)</div>`
      : `<div class="big">אין עדכון מתוכנן כרגע</div>`}
  </section>
  <section class="card">
    <div class="row"><span class="dim b grow">הכי גבוהים עכשיו</span><button class="link" data-go="#/top">לטופ 100 ›</button></div>
    ${top5.map((p, i) => playerRow(p, "current", i + 1)).join("")}
  </section>`;
}

function playerRow(p, era, rank, value = p.o, extra = "") {
  return `<button class="prow" data-go="#/player/${era}/${encodeURIComponent(p.id)}">
    <span class="rank">${rank}</span>${badge(value)}${photo(p)}
    <span class="pinfo"><span class="pname">${bdi(p.n)}</span><span class="psub">${bdi(p.t)} · ${posText(p.p)}${extra}</span></span>
  </button>`;
}

function viewTop() {
  const t = S.top;
  const catalog = S.meta?.catalog || [];
  if (t.era !== "current" && t.attr !== "ovr") t.attr = "ovr";
  let list = players(t.era);
  if (t.era !== "current" && !S.eras[t.era]) { loadEras(); return title("טופ 100") + controlsTop(catalog) + empty("טוען..."); }
  const idx = t.attr === "ovr" ? -1 : catalog.findIndex((c) => c.key === t.attr);
  const val = (p) => (idx < 0 ? p.o : p.a?.[idx]);
  list = list.filter((p) => t.pos === "All" || (p.p || [])[0] === t.pos) // primary position only
    .filter((p) => val(p) != null)
    .sort((a, b) => val(b) - val(a) || b.o - a.o || (a.n < b.n ? -1 : 1)).slice(0, 100);
  return title("טופ 100") + controlsTop(catalog) +
    (list.length ? `<section class="list">${list.map((p, i) =>
      playerRow(p, t.era, i + 1, val(p), idx >= 0 ? ` · OVR ${p.o}` : "")).join("")}</section>` : empty("אין שחקנים להצגה"));
}

function controlsTop(catalog) {
  const t = S.top;
  const chips = (name, items, cur) => `<div class="chips">${items.map(([v, l]) =>
    `<button class="chip ${v === cur ? "on" : ""}" data-set="${name}" data-val="${v}">${l}</button>`).join("")}</div>`;
  const cats = [...new Set(catalog.map((c) => c.category))];
  return `<div class="controls">
    ${chips("era", Object.entries(ERAS), t.era)}
    ${chips("pos", [["All", "הכל"], ...POSITIONS.map((p) => [p, p])], t.pos)}
    <label class="select ${t.era !== "current" ? "disabled" : ""}">
      <span>מיון לפי</span>
      <select id="attr" ${t.era !== "current" ? "disabled" : ""}>
        <option value="ovr" ${t.attr === "ovr" ? "selected" : ""}>Overall</option>
        ${cats.map((cat) => `<optgroup label="${esc(cat)}">${catalog.filter((c) => c.category === cat).map((c) =>
          `<option value="${esc(c.key)}" ${t.attr === c.key ? "selected" : ""}>${esc(c.name)}</option>`).join("")}</optgroup>`).join("")}
      </select>
    </label>
    ${t.era !== "current" ? `<div class="dim small">דירוג לפי אטריביוטים זמין רק לשחקנים הנוכחיים</div>` : ""}
  </div>`;
}

function viewSchedule() {
  const sch = schedule();
  if (!sch.length) return title("לוח עדכונים") + empty("אין עדיין לוח עדכונים");
  const past = sch.filter((e) => e.status === "past").reverse(), fut = sch.filter((e) => e.status !== "past");
  const row = (e) => {
    const isPast = e.status === "past";
    const inner = `<span class="sdate">${fmtDate(e.date)}</span><span class="grow"><span class="b">${eventName(e.label)}</span>
      ${isPast ? `<span class="dim small">הקישו לטבלת השינויים</span>` : ""}</span>
      ${isPast ? `<span class="chev">‹</span>` : statusTag(e.official)}`;
    return isPast ? `<button class="srow" data-go="#/movers/${e.date}">${inner}</button>` : `<div class="srow">${inner}</div>`;
  };
  return title("לוח עדכונים") +
    (fut.length ? `<h2>הבאים</h2><section class="card list">${fut.map(row).join("")}</section>` : "") +
    `<h2>עדכונים שהיו</h2><section class="card list">${past.map(row).join("")}</section>
    <p class="dim small pad">2K לא מכריזה מראש על תאריכים, לכן תאריכים עתידיים מסומנים "צפוי". בדרך כלל יש עדכון כל שבועיים ביום חמישי בערב.</p>`;
}

function viewMovers(id) {
  const doc = S.movers[id];
  if (!doc) { loadMovers(id).then(() => render()); return backBar("Top Rating Movers") + empty("טוען..."); }
  if (id === S.meta?.latestUpdate) localStorage.setItem("lastSeenUpdate", id);
  const sorted = sortMovers(doc.movers || [], S.moversSort);
  const up = sorted.filter((m) => m.new > m.old).length;
  const entry = schedule().find((e) => e.date === id);
  return backBar("Top Rating Movers") + `
  <header class="title"><div class="kicker">${fmtDate(id)}</div><h1>${eventName(entry?.label || doc.label)}</h1></header>
  <div class="seg">
    <button class="${S.moversSort === "rating" ? "on" : ""}" data-sort="rating">לפי רייטינג</button>
    <button class="${S.moversSort === "change" ? "on" : ""}" data-sort="change">לפי גודל השינוי</button>
  </div>
  <div class="pad">${counts(up, sorted.length - up)}</div>
  ${sorted.length ? `<section class="list">${sorted.map((m, i) => `
    <button class="mrow" data-go="#/player/current/${encodeURIComponent(m.id)}">
      <span class="rank">${i + 1}</span>${photo(m)}
      <span class="pinfo"><span class="pname">${bdi(m.n)}</span><span class="psub">${bdi(m.t)} · ${posText(m.p)}</span></span>
      <span class="trans" dir="ltr">${badge(m.old, "sm")}<span class="arrow">→</span>${badge(m.new, "sm")}</span>
      ${chg(m.new - m.old)}
    </button>`).join("")}</section>`
    : empty(doc.failed ? "טעינת הטבלה נכשלה. בדקו את החיבור לאינטרנט." : "בעדכון הזה לא היו שינויים ב-Overall")}`;
}

function viewSearch() {
  const q = fold(S.query.trim());
  if (!S.eras.classic || !S.eras.alltime) loadEras();
  let results = [];
  if (q) {
    const words = q.split(/\s+/);
    for (const era of Object.keys(ERAS)) for (const p of players(era)) {
      const name = fold(p.n);
      if (!words.every((w) => name.split(/\s+/).some((part) => part.startsWith(w)) || name.includes(w))) continue;
      const score = (name.startsWith(q) ? 0 : 1) + (era === "current" ? 0 : 0.5);
      results.push({ p, era, score });
    }
    results.sort((a, b) => a.score - b.score || b.p.o - a.p.o);
    results = results.slice(0, 60);
  }
  return title("חיפוש שחקן") + `<div class="searchbox"><input id="q" type="search" dir="ltr" autocomplete="off"
    autocorrect="off" spellcheck="false" placeholder="שם שחקן, למשל LeBron" value="${esc(S.query)}"></div>
    <section class="list" id="results">${resultsHtml(q, results)}</section>`;
}
function resultsHtml(q, results) {
  if (!q) return empty("הקלידו שם של שחקן נוכחי, קלאסי או של כל הזמנים");
  if (!results.length) return empty("לא נמצאו שחקנים");
  return results.map(({ p, era }) => `<button class="prow" data-go="#/player/${era}/${encodeURIComponent(p.id)}">
    ${badge(p.o)}${photo(p)}<span class="pinfo"><span class="pname">${bdi(p.n)}</span><span class="psub">${bdi(p.t)} · ${posText(p.p)}</span></span>${eraTag(era)}</button>`).join("");
}

function viewPlayer(era, id) {
  if (era !== "current" && !S.eras[era]) { loadEras(); return backBar("שחקן") + empty("טוען..."); }
  const p = findPlayer(era, id);
  if (!p) return backBar("שחקן") + empty("השחקן לא נמצא");
  const head = `<section class="card phead">
    <span class="headwrap">${photo(p, "xl")}${badge(p.o, "xl ovr")}</span>
    <div class="grow"><div class="pname xlname">${bdi(p.n)}</div>
      <div class="dim">${bdi(p.t)} · ${posText(p.p)}</div>
      <div class="row gap">${eraTag(era)}${p.d ? `<span class="small">${chg(p.d)} בעדכון האחרון</span>` : ""}</div>
      ${p.pot ? `<div class="dim small"><bdi dir="ltr">Potential: ${esc(p.pot)}</bdi></div>` : ""}
    </div></section>`;
  if (era !== "current") return backBar(ERAS[era]) + head + rookieCard(p);
  return backBar("שחקן") + head + historyCard(p) + attributesCard(p);
}

function historyCard(p) {
  const ups = S.history?.updates || [], vals = S.history?.players?.[p.id] || [];
  const pts = ups.map((u, i) => ({ u, v: vals[i] })).filter((x) => x.v != null);
  if (!pts.length) return "";
  const W = 320, H = 150, L = 26, R = 14, T = 18, B = 26;
  const vs = pts.map((x) => x.v), min = Math.min(...vs) - 2, max = Math.max(...vs) + 2;
  const x = (i) => (pts.length === 1 ? (L + W - R) / 2 : L + (i * (W - L - R)) / (pts.length - 1));
  const y = (v) => T + ((max - v) * (H - T - B)) / (max - min || 1);
  const path = pts.map((pt, i) => `${i ? "L" : "M"}${x(i).toFixed(1)},${y(pt.v).toFixed(1)}`).join(" ");
  const svg = `<svg viewBox="0 0 ${W} ${H}" class="chart" dir="ltr">
    <defs><linearGradient id="g" x1="0" x2="1"><stop offset="0" stop-color="#8B5CF6"/><stop offset="1" stop-color="#FF3D6E"/></linearGradient></defs>
    <path d="${path}" fill="none" stroke="url(#g)" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"/>
    ${pts.map((pt, i) => `<circle cx="${x(i)}" cy="${y(pt.v)}" r="4" fill="#F2F2F7"/>
      <text x="${x(i)}" y="${y(pt.v) - 8}" text-anchor="middle" class="cv">${pt.v}</text>
      <text x="${x(i)}" y="${H - 6}" text-anchor="middle" class="cl">${shortDate(pt.u)}</text>`).join("")}
  </svg>`;
  const list = pts.map((pt, i) => `<div class="hrow"><bdi dir="ltr">${shortDate(pt.u)}: ${pt.v}</bdi>
    ${i ? chg(pt.v - pts[i - 1].v) : `<span class="dim small">השקה</span>`}</div>`).reverse().join("");
  return `<section class="card"><div class="b">התקדמות הרייטינג בעונה</div>${svg}<div class="hlist">${list}</div></section>`;
}

function attributesCard(p) {
  const cat = S.meta?.catalog || [];
  if (!p.a?.length) return "";
  const groups = new Map();
  cat.forEach((c, i) => { if (p.a[i] == null) return; if (!groups.has(c.category)) groups.set(c.category, []); groups.get(c.category).push([c, p.a[i], p.ad?.[i] ?? 0]); });
  return [...groups].map(([name, items]) => {
    const avg = Math.round(items.reduce((s, x) => s + x[1], 0) / items.length);
    return `<section class="card"><div class="row"><span class="b grow catname" dir="ltr">${esc(name)}</span>${badge(avg, "sm")}</div>
      ${items.map(([c, v, d]) => `<div class="arow"><span class="grow" dir="ltr">${esc(c.name)}</span>${chg(d)}<span class="aval ${tier(v)}">${v}</span></div>`).join("")}
    </section>`;
  }).join("") + `<p class="dim small pad">השינוי ליד כל אטריביוט הוא מהעדכון האחרון.</p>`;
}

function rookieCard(p) {
  let body;
  if (p.rs === "ok" && p.rr != null) body = `<div class="row gap">${badge(p.rr, "lg")}<span class="b" dir="ltr">${esc(p.rg || "")}</span></div>`;
  else if (p.rs === "none") body = `<div class="big dim">לא קיים</div><div class="dim small">שנת הרוקי שלו הייתה לפני עידן NBA 2K (1999)</div>`;
  else body = `<div class="big dim">לא זמין</div><div class="dim small">${p.rg ? `המשחק ${esc(p.rg)} קיים, אבל אין מקור עם הרייטינג שלו` : "לא נמצא מידע על שנת הרוקי"}</div>`;
  return `<section class="card"><div class="b">רייטינג רוקי</div><div class="dim small">הרייטינג של השחקן במשחק NBA 2K של שנת הרוקי שלו</div>${body}</section>`;
}

function viewSettings() {
  const ios = /iphone|ipad|ipod/i.test(navigator.userAgent);
  const standalone = matchMedia("(display-mode: standalone)").matches || navigator.standalone;
  const last = S.lastSync ? new Date(S.lastSync).toLocaleString("he-IL", { dateStyle: "short", timeStyle: "short" }) : "עדיין לא";
  return title("הגדרות") + `
  <section class="card">
    <div class="b">נתונים</div>
    <div class="dim small">רענון אחרון: <bdi dir="ltr">${last}</bdi></div>
    <button class="btn" data-refresh>רענון עכשיו</button>
    <div class="dim small">מקור: 2kratings.com. הנתונים מתעדכנים לבד כל כמה שעות, ובימי חמישי בערב כל רבע שעה.</div>
  </section>
  ${!standalone ? `<section class="card">
    <div class="b">התקנה במסך הבית${ios ? " של האייפון" : ""}</div>
    <ol class="steps">${ios
      ? `<li>פתחו את הדף הזה ב-<b>Safari</b>.</li><li>לחצו על כפתור השיתוף (ריבוע עם חץ למעלה).</li><li>גללו ובחרו <b>הוספה למסך הבית</b>.</li><li>לחצו <b>הוספה</b>. מעכשיו האפליקציה תיפתח מהאייקון.</li>`
      : `<li>בתפריט הדפדפן בחרו <b>הוספה למסך הבית</b> או <b>התקנת אפליקציה</b>.</li>`}</ol>
  </section>` : ""}
  <section class="card">
    <div class="b">התראות</div>
    <div class="dim small">בגרסת האינטרנט אין התראות ברקע. כשתפתחו את האפליקציה אחרי עדכון חדש, תופיע בראש מסך הבית ההודעה "עדכון רייטינג חדש ב-2K זמין!".</div>
  </section>
  <section class="card">
    <div class="b">יש לכם אנדרואיד?</div>
    <div class="dim small">באנדרואיד יש אפליקציה מלאה עם התראות.</div>
    <a class="btn" href="${APK}">הורדת האפליקציה לאנדרואיד</a>
  </section>`;
}

// ---------- shell ----------
const route = () => (location.hash.replace(/^#\/?/, "").split("/")[0] || "home");
const NAV = [["home", "בית", "⌂"], ["top", "טופ 100", "★"], ["schedule", "עדכונים", "◷"], ["search", "חיפוש", "⌕"], ["settings", "הגדרות", "⚙"]];

function paintBanner() {
  const el = document.getElementById("banner"); if (!el) return;
  const has = !!S.meta;
  const msg = {
    syncing: has ? "" : "",
    offline: has ? "אין חיבור לאינטרנט. מוצגים הנתונים השמורים." : "אין חיבור לאינטרנט.",
    error: has ? "הרענון נכשל. מוצגים הנתונים השמורים." : "טעינת הנתונים נכשלה. נסו שוב.",
    unpublished: "הנתונים עדיין לא פורסמו. הם יופיעו כאן אחרי הריצה הראשונה של איסוף הנתונים.",
  }[S.status];
  el.innerHTML = msg ? `<div class="card warn">⚠ ${msg}</div>` : "";
}

let lastRendered = "";
function render() {
  const parts = location.hash.replace(/^#\/?/, "").split("/").map(decodeURIComponent);
  const r = parts[0] || "home";
  const view = document.getElementById("view");
  const html = r === "top" ? viewTop() : r === "schedule" ? viewSchedule() : r === "search" ? viewSearch()
    : r === "settings" ? viewSettings() : r === "movers" ? viewMovers(parts[1]) : r === "player" ? viewPlayer(parts[1], parts[2]) : viewHome();
  const key = location.hash;
  const keepScroll = key === lastRendered;
  const y = window.scrollY;
  if (r === "search" && keepScroll && document.getElementById("q")) {
    document.getElementById("results").innerHTML = viewSearchResultsOnly(); // keep the keyboard open
  } else {
    view.innerHTML = html;
  }
  window.scrollTo(0, keepScroll ? y : 0);
  lastRendered = key;
  const tab = ["movers", "player"].includes(r) ? null : r;
  document.getElementById("nav").innerHTML = NAV.map(([k, l, i]) =>
    `<button class="${k === tab ? "on" : ""}" data-go="#/${k === "home" ? "" : k}"><span class="ni">${i}</span>${l}</button>`).join("");
  paintBanner();
  if (r === "search" && !keepScroll) { const q = document.getElementById("q"); if (q && !S.query) q.focus(); }
}
function viewSearchResultsOnly() {
  const tmp = document.createElement("div"); tmp.innerHTML = viewSearch();
  return tmp.querySelector("#results").innerHTML;
}

document.addEventListener("click", (e) => {
  const t = e.target.closest("[data-go],[data-back],[data-set],[data-sort],[data-refresh]");
  if (!t) return;
  if (t.dataset.go != null) { location.hash = t.dataset.go; return; }
  if (t.hasAttribute("data-back")) { history.length > 1 ? history.back() : (location.hash = "#/"); return; }
  if (t.dataset.set) { S.top[t.dataset.set] = t.dataset.val; render(); return; }
  if (t.dataset.sort) { S.moversSort = t.dataset.sort; render(); return; }
  if (t.hasAttribute("data-refresh")) sync();
});
document.addEventListener("change", (e) => { if (e.target.id === "attr") { S.top.attr = e.target.value; render(); } });
document.addEventListener("input", (e) => {
  if (e.target.id === "q") { S.query = e.target.value; document.getElementById("results").innerHTML = viewSearchResultsOnly(); }
});
window.addEventListener("hashchange", render);
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible" && Date.now() - S.lastSync > 5 * 60000) sync();
});

if ("serviceWorker" in navigator) navigator.serviceWorker.register("./sw.js").catch(() => {});
render();
sync();
