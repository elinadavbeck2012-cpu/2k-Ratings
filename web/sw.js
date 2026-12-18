// Offline support: the app files are cached; data is network-first with the last copy as fallback.
const VERSION = "v1";
const SHELL = ["./", "index.html", "app.css", "app.js", "sorter.js", "manifest.webmanifest",
  "icons/icon-192.png", "icons/icon-512.png", "icons/apple-touch-icon.png"];

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(`shell-${VERSION}`).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", (e) => {
  e.waitUntil(caches.keys().then((keys) => Promise.all(keys
    .filter((k) => k.startsWith("shell-") && k !== `shell-${VERSION}`).map((k) => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== "GET") return;
  if (url.hostname === "raw.githubusercontent.com") {
    const key = url.origin + url.pathname; // ignore the cache-busting query
    e.respondWith(fetch(e.request).then((r) => {
      if (r.ok) { const copy = r.clone(); caches.open("data").then((c) => c.put(key, copy)); }
      return r;
    }).catch(() => caches.match(key).then((r) => r || Response.error())));
    return;
  }
  if (url.origin === self.location.origin) {
    // app files: answer from cache at once, refresh the cache in the background
    e.respondWith(caches.open(`shell-${VERSION}`).then(async (c) => {
      const hit = await c.match(e.request, { ignoreSearch: true });
      const net = fetch(e.request).then((r) => { if (r.ok) c.put(e.request, r.clone()); return r; }).catch(() => hit);
      return hit || net;
    }));
  }
});
