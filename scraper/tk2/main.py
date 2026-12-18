"""Entry point.  python -m tk2.main [check|backfill|eras]

check     every 2-3 hours: one or two light requests; a full roster crawl only when the
          movers list or the official update date changed (or once a day for trades).
backfill  first run: crawl rosters and every player page to rebuild the whole season
          (overall at each update since launch, movers of each update).
eras      weekly: Classic and All-Time rosters, plus rookie ratings (cached forever).
A check run performs backfill / eras automatically when they were never done or are stale.
"""
from __future__ import annotations

import datetime as dt
import json
import logging
import os
import sys
import time
from zoneinfo import ZoneInfo

from . import headshots, notify, rookie, schedule as sched
from .fetch import Fetcher, FetchError
from .parse_2kratings import (BASE, ParseError, RosterPlayer, build_attribute_catalog,
                              parse_player_page, parse_roster, parse_team_abbreviations,
                              parse_team_links, parse_team_title)
from .parse_official import URL as OFFICIAL_URL, parse_official
from .store import open_store

log = logging.getLogger("tk2")
ET = ZoneInfo("America/New_York")
MIN_CURRENT_PLAYERS = 300       # sanity check: a full crawl must find at least this many
MIN_CHANGED_FOR_UPDATE = 5      # OVR changes needed to call it a rating update
MIN_TEAMS = 25
MIN_CATALOG = 10
FULL_REFRESH_HOURS = 24
ERAS_REFRESH_DAYS = 7


class Run:
    def __init__(self):
        self.store = open_store()
        cache = os.environ.get("HTTP_CACHE_DIR", ".http-cache")
        self.f = Fetcher(cache, delay=float(os.environ.get("REQUEST_DELAY", "3")))
        self.wiki = Fetcher(cache, delay=1.0)
        self.errors: list[str] = []
        self.notes: list[str] = []
        self.meta = self.store.get("meta", "state") or {}
        self.now = dt.datetime.now(dt.timezone.utc)

    # ---------- helpers ----------
    def err(self, msg: str):
        log.error(msg)
        self.errors.append(msg)

    def save_meta(self):
        self.meta["version"] = int(self.meta.get("version", 0)) + 1
        self.meta["generatedAt"] = self.now.isoformat()
        self.meta["lastRunErrors"] = self.errors[-10:]
        self.store.set("meta", "state", self.meta)

    def team_abbrs(self) -> dict[str, str]:
        abbrs = parse_team_abbreviations(self.f.get(BASE + "/"))
        if len(abbrs) < MIN_TEAMS:
            raise ParseError(f"only {len(abbrs)} current teams found on homepage")
        return abbrs

    def crawl_current(self) -> list[RosterPlayer]:
        abbrs = self.team_abbrs()
        players: dict[str, RosterPlayer] = {}
        failed = 0
        for slug, abbr in abbrs.items():
            label = "FA" if slug == "free-agency" else abbr
            try:
                html = self.f.get(f"{BASE}/teams/{slug}")
                for p in parse_roster(html, label):
                    players.setdefault(p.id, p)
            except (FetchError, ParseError) as exc:
                failed += 1
                self.err(f"team {slug}: {exc}")
        if len(players) < MIN_CURRENT_PLAYERS or failed > 3:
            raise ParseError(f"current crawl incomplete: {len(players)} players, {failed} teams failed")
        return list(players.values())

    def catalog_for(self, players: list[RosterPlayer], sample_page=None) -> list[dict]:
        keys: list[str] = []
        for p in players:
            for k in p.attrs:
                if k not in keys:
                    keys.append(k)
        if sample_page is None:
            star = max(players, key=lambda p: p.ovr)
            sample_page = parse_player_page(self.f.get(f"{BASE}/{star.id}"))
        catalog = build_attribute_catalog(sample_page, keys)
        if len(catalog) < MIN_CATALOG:
            raise ParseError("attribute catalog too small; page layout probably changed")
        return catalog

    @staticmethod
    def compact(p: RosterPlayer, catalog: list[dict], deltas: list | None) -> dict:
        return {"id": p.id, "n": p.name, "t": p.team, "p": p.positions, "o": p.ovr,
                "d": p.diff, "a": [p.attrs.get(c["key"]) for c in catalog], "ad": deltas,
                "pot": p.potential}

    def movers_signature(self) -> str | None:
        try:
            rows = parse_roster(self.f.get(f"{BASE}/lists/rating-movers"), "")
            return json.dumps(sorted((r.id, r.ovr, r.diff) for r in rows))
        except (FetchError, ParseError) as exc:
            self.err(f"rating-movers page: {exc}")
            return None

    def official_date(self) -> str | None:
        try:
            return parse_official(self.f.get(OFFICIAL_URL))["updated"]
        except (FetchError, ParseError, ValueError) as exc:
            # backup source only (it blocks some cloud servers): note it, do not fail the run
            log.warning("official page unavailable: %s", exc)
            self.notes.append(f"official page unavailable: {exc}")
            return None

    # ---------- backfill ----------
    def backfill(self):
        log.info("backfill: crawling current rosters")
        players = self.crawl_current()
        pages = {}
        for i, p in enumerate(players):
            try:
                html = self.f.get(f"{BASE}/{p.id}", allow_404=True)
                if html:
                    pages[p.id] = parse_player_page(html)
            except (FetchError, ParseError) as exc:
                self.err(f"player page {p.id}: {exc}")
            if i % 50 == 0:
                log.info("backfill: %d/%d player pages", i, len(players))
        sample = next((pg for pg in pages.values() if pg.categories and pg.season_labels), None)
        if sample is None:
            raise ParseError("no player page could be parsed")
        catalog = self.catalog_for(players, sample)
        name_to_key = {c["name"]: c["key"] for c in catalog}
        key_index = {c["key"]: i for i, c in enumerate(catalog)}

        labels = sample.season_labels
        past = 0
        for pg in pages.values():
            if pg.season_labels == labels:
                filled = [i for i, v in enumerate(pg.season_values) if v is not None]
                if filled:
                    past = max(past, filled[-1] + 1)
        schedule = sched.build_schedule(labels, past)
        update_ids = [sched.entry_id(e, i) for i, e in enumerate(schedule[:past])]
        latest_id = update_ids[-1]

        history: dict[str, list] = {}
        current_docs = []
        for p in players:
            pg = pages.get(p.id)
            vals = [None] * past
            if pg and pg.season_labels == labels:
                vals = list(pg.season_values[:past]) + [None] * max(0, past - len(pg.season_values))
            vals[-1] = p.ovr  # the roster is the most recent truth
            history[p.id] = vals
            deltas = None
            if pg:
                deltas = [0] * len(catalog)
                for _c, items in pg.categories:
                    for aname, _v, d in items:
                        k = name_to_key.get(aname)
                        if k is not None and d:
                            deltas[key_index[k]] = d
            current_docs.append(self.compact(p, catalog, deltas))

        by_id = {p.id: p for p in players}
        for k in range(len(update_ids)):
            movers = []
            snap = []
            for pid, vals in history.items():
                if vals[k] is not None:
                    snap.append({"id": pid, "o": vals[k]})
                if k > 0 and vals[k] is not None and vals[k - 1] is not None and vals[k] != vals[k - 1]:
                    pl = by_id[pid]
                    movers.append({"id": pid, "n": pl.name, "t": pl.team, "p": pl.positions,
                                   "old": vals[k - 1], "new": vals[k]})
            e = schedule[k]
            self.store.set("updates", update_ids[k], {"id": update_ids[k], "date": e["date"],
                                                      "label": e["label"], "movers": movers})
            if update_ids[k] != latest_id:
                self.store.set("snapshots", update_ids[k], {"id": update_ids[k], "players": snap})

        self.store.set("snapshots", latest_id, {"id": latest_id, "catalog": catalog,
                                                "players": current_docs})
        self.store.set("current", "latest", {"updateId": latest_id, "players": current_docs})
        self.store.set("history", "current", {"updates": update_ids, "players": history})
        self.meta.update({
            "backfilled": True, "latestUpdate": latest_id, "updates": update_ids,
            "schedule": schedule, "catalog": catalog, "lastFull": self.now.isoformat(),
            "currentVersion": int(self.meta.get("currentVersion", 0)) + 1,
            "moversSig": self.movers_signature(), "officialUpdated": self.official_date(),
        })
        self.notes.append(f"backfill done: {len(players)} players, {past} updates")

    # ---------- regular check ----------
    def check(self):
        sig = self.movers_signature()
        official = self.official_date()
        last_full = self.meta.get("lastFull")
        stale = (not last_full or self.now - dt.datetime.fromisoformat(last_full)
                 > dt.timedelta(hours=FULL_REFRESH_HOURS))
        official_newer = bool(official and official > (self.meta.get("officialUpdated") or ""))
        changed_sig = sig is not None and sig != self.meta.get("moversSig")
        if not (changed_sig or official_newer or stale):
            log.info("no change detected")
            return
        log.info("full refresh (sig changed=%s, official newer=%s, stale=%s)",
                 changed_sig, official_newer, stale)
        players = self.crawl_current()
        prev = self.store.get("current", "latest") or {"players": []}
        prev_by_id = {p["id"]: p for p in prev["players"]}
        catalog = self.meta.get("catalog") or self.catalog_for(players)
        prev_catalog_keys = [c["key"] for c in catalog]
        new_keys = {k for p in players for k in p.attrs} - {c["key"] for c in catalog}
        if new_keys:  # the source added attributes: rebuild the catalog
            catalog = self.catalog_for(players)
            self.meta["catalog"] = catalog
        changed = [p for p in players if p.id in prev_by_id and prev_by_id[p.id]["o"] != p.ovr]

        if len(changed) >= MIN_CHANGED_FOR_UPDATE:
            today = self.now.astimezone(ET).date()
            if official:  # the official date is the most reliable id when it is recent
                od = dt.date.fromisoformat(official)
                if abs((today - od).days) <= 3:
                    today = od
            schedule = self.meta.get("schedule", [])
            uid, label = sched.choose_update_id(today, schedule)
            if uid in self.meta.get("updates", []):
                uid = today.isoformat()
            docs, movers = [], []
            for p in players:
                old = prev_by_id.get(p.id)
                deltas = None
                if old and old.get("a"):
                    old_vals = dict(zip(prev_catalog_keys, old["a"]))
                    deltas = [(p.attrs.get(c["key"]) - old_vals[c["key"]])
                              if p.attrs.get(c["key"]) is not None and old_vals.get(c["key"]) is not None
                              else 0 for c in catalog]
                docs.append(self.compact(p, catalog, deltas))
                old_ovr = old["o"] if old else (p.ovr - p.diff if p.diff else None)
                if old_ovr is not None and old_ovr != p.ovr:
                    movers.append({"id": p.id, "n": p.name, "t": p.team, "p": p.positions,
                                   "old": old_ovr, "new": p.ovr})
            hist = self.store.get("history", "current") or {"updates": [], "players": {}}
            hist["updates"].append(uid)
            n = len(hist["updates"])
            for p in players:
                vals = hist["players"].get(p.id, [])
                vals = vals + [None] * (n - 1 - len(vals))
                hist["players"][p.id] = vals + [p.ovr]
            self.store.set("updates", uid, {"id": uid, "date": uid, "label": label, "movers": movers})
            self.store.set("snapshots", uid, {"id": uid, "catalog": catalog, "players": docs})
            self.store.set("current", "latest", {"updateId": uid, "players": docs})
            self.store.set("history", "current", hist)
            self.meta["schedule"] = sched.mark_past(schedule, uid, label)
            self.meta["updates"] = hist["updates"]
            self.meta["latestUpdate"] = uid
            self.meta["currentVersion"] = int(self.meta.get("currentVersion", 0)) + 1
            self.notes.append(f"NEW UPDATE {uid}: {len(movers)} movers")
            try:
                notify.send_update_notification(uid, len(movers))
            except Exception as exc:  # noqa: BLE001 - never lose the saved update over a push failure
                self.err(f"notification hook failed: {exc}")
        else:
            # roster moves, new signings: refresh without creating an update; keep deltas
            docs = []
            for p in players:
                old = prev_by_id.get(p.id)
                docs.append(self.compact(p, catalog, old.get("ad") if old else None))
            self.store.set("current", "latest", {"updateId": self.meta.get("latestUpdate"), "players": docs})
            self.meta["currentVersion"] = int(self.meta.get("currentVersion", 0)) + 1
            self.notes.append(f"roster refresh, {len(changed)} OVR changes (below update threshold)")
        self.meta["lastFull"] = self.now.isoformat()
        if sig is not None:
            self.meta["moversSig"] = sig
        if official:
            self.meta["officialUpdated"] = official

    # ---------- classic / all-time ----------
    def eras(self):
        cache = self.store.get("cache", "rookie") or {}
        groups = {
            "classic": ("/classic-teams", lambda s: s[:4].isdigit() and s[4] == "-"),
            "alltime": ("/all-time-teams", lambda s: s.startswith("all-time-")),
        }
        incomplete = False
        budget_end = time.monotonic() + float(os.environ.get("ROOKIE_BUDGET_MIN", "150")) * 60
        for era, (path, flt) in groups.items():
            try:
                links = parse_team_links(self.f.get(BASE + path), flt)
            except (FetchError, ParseError) as exc:
                self.err(f"{era} index: {exc}")
                continue
            if len(links) < 10:
                self.err(f"{era}: only {len(links)} teams found; keeping previous data")
                continue
            out = []
            for url in links:
                team_slug = url.rsplit("/", 1)[-1]
                try:
                    html = self.f.get(url)
                    team = parse_team_title(html)
                    for p in parse_roster(html, team):
                        base = rookie.base_slug(p.id, team_slug)
                        if base not in cache:
                            if time.monotonic() < budget_end:
                                cache[base] = rookie.resolve(self.f, self.wiki, base, p.name)
                            else:
                                incomplete = True
                        rk = cache.get(base, {})
                        out.append({"id": p.id, "n": p.name, "t": team, "p": p.positions, "o": p.ovr,
                                    "rg": rk.get("g"), "rr": rk.get("r"), "rs": rk.get("s")})
                except (FetchError, ParseError) as exc:
                    self.err(f"{era} team {team_slug}: {exc}")
            if out:
                self.store.set("eras", era, {"players": out})
            self.store.set("cache", "rookie", cache)
        if not incomplete:  # otherwise the next run continues the rookie lookups
            self.meta["erasAt"] = self.now.isoformat()
        self.meta["erasVersion"] = int(self.meta.get("erasVersion", 0)) + 1
        self.notes.append("eras refreshed")

    # ---------- player photos ----------
    def photos(self):
        cache = self.store.get("cache", "headshots") or {}
        current = (self.store.get("current", "latest") or {}).get("players", [])
        eras = {e: (self.store.get("eras", e) or {}).get("players", []) for e in ("classic", "alltime")}
        budget = float(os.environ.get("HEADSHOT_BUDGET_MIN", "10")) * 60
        doc, cache, complete = headshots.build(self.wiki, current, eras, cache, budget)
        self.store.set("headshots", "all", doc)
        self.store.set("cache", "headshots", cache)
        if complete:
            self.meta["headshotsAt"] = self.now.isoformat()
        self.meta["headshotsVersion"] = int(self.meta.get("headshotsVersion", 0)) + 1
        self.notes.append(f"photos: {len(doc['ids'])} players{'' if complete else ' (more next run)'}")


def main(argv: list[str]) -> int:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    mode = argv[1] if len(argv) > 1 else "check"
    run = Run()
    fatal = None
    try:
        if mode == "backfill" or not run.meta.get("backfilled"):
            run.backfill()
        elif mode == "check":
            run.check()
        eras_at = run.meta.get("erasAt")
        if mode == "eras" or not eras_at or (
                run.now - dt.datetime.fromisoformat(eras_at) > dt.timedelta(days=ERAS_REFRESH_DAYS)):
            run.eras()
        shots_at = run.meta.get("headshotsAt")
        if not shots_at or run.now - dt.datetime.fromisoformat(shots_at) > dt.timedelta(days=1):
            try:
                run.photos()
            except (FetchError, ValueError) as exc:  # photos are optional: never fail the run
                log.warning("photos skipped: %s", exc)
                run.notes.append(f"photos skipped: {exc}")
    except (FetchError, ParseError) as exc:
        fatal = str(exc)
        run.err(f"FATAL: {exc}")
    finally:
        if run.meta:
            run.save_meta()
    report = {"mode": mode, "errors": run.errors, "notes": run.notes,
              "requests": run.f.request_count + run.wiki.request_count}
    with open(os.environ.get("RUN_REPORT", "run_report.json"), "w") as fh:
        json.dump(report, fh, ensure_ascii=False, indent=2)
    log.info("report: %s", report)
    # A failed source or a layout change fails the run, so the workflow opens an alert issue.
    return 1 if fatal or run.errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
