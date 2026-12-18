"""Player photos from ESPN.

Current players: the 30 ESPN team rosters (one request each) list every player with a
headshot. Classic / All-Time players who are not on a current roster are looked up one by one
in ESPN's search; only results that come with a photo are kept (most players who retired
long ago have none, and the apps then show their initials). Lookups are cached for good.

Published as headshots/all: {"base": URL prefix, "ids": {player_id: espn_id}}.
"""
from __future__ import annotations

import json
import logging
import re
import time
import unicodedata
import urllib.parse

from .fetch import FetchError

log = logging.getLogger("tk2.headshots")

ROSTER = "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/teams/{}/roster"
SEARCH = "https://site.web.api.espn.com/apis/search/v2?query={}&limit=5&type=player"
BASE = "https://a.espncdn.com/i/headshots/nba/players/full/"
_SUFFIX = re.compile(r"\b(jr|sr|ii|iii|iv|v)\b")
_ID = re.compile(r"/players/full/(\d+)\.png")
ESPN_TO_2K = {"GS": "GSW", "NY": "NYK", "SA": "SAS", "NO": "NOP", "UTAH": "UTA", "WSH": "WAS"}


def norm_name(name: str) -> str:
    s = unicodedata.normalize("NFKD", name)
    s = "".join(c for c in s if not unicodedata.combining(c)).lower()
    s = re.sub(r"[’'`.\-]", "", s)
    s = _SUFFIX.sub("", s)
    return re.sub(r"\s+", " ", s).strip()


def last_name(n: str) -> str:
    parts = n.split()
    return parts[-1] if parts else ""


def roster_ids(fetcher) -> tuple[dict[str, str], dict[tuple[str, str], list[tuple[str, str]]]]:
    """({normalized name: espn id}, {(team, last name): [(normalized name, espn id)]})."""
    out: dict[str, str] = {}
    by_team: dict[tuple[str, str], list[tuple[str, str]]] = {}
    for team in range(1, 31):
        try:
            data = json.loads(fetcher.get(ROSTER.format(team)) or "{}")
        except (FetchError, ValueError) as exc:
            log.warning("ESPN roster %s: %s", team, exc)
            continue
        for a in data.get("athletes", []):
            href = (a.get("headshot") or {}).get("href") or ""
            m = _ID.search(href)
            if m and a.get("fullName"):
                n = norm_name(a["fullName"])
                out[n] = m.group(1)
                abbr = ((data.get("team") or {}).get("abbreviation")) or ""
                abbr = ESPN_TO_2K.get(abbr, abbr)
                by_team.setdefault((abbr, last_name(n)), []).append((n, m.group(1)))
    return out, by_team


def same_person(a: str, b: str, loose: bool) -> bool:
    """Exact normalized name; loose also accepts a first-name variant (Nic / Nicolas,
    Bub Carrington is not caught, that one needs the team match)."""
    if a == b:
        return True
    if not loose:
        return False
    fa, fb = a.split(" ", 1)[0], b.split(" ", 1)[0]
    return last_name(a) == last_name(b) and fa[:1] == fb[:1] and (fa.startswith(fb) or fb.startswith(fa))


def search_id(fetcher, name: str, loose: bool = False) -> str | None:
    """ESPN id of an NBA player with this name who has a photo, else None."""
    data = json.loads(fetcher.get(SEARCH.format(urllib.parse.quote(name))) or "{}")
    want = norm_name(name)
    for group in data.get("results", []):
        if group.get("type") != "player":
            continue
        for c in group.get("contents", []):
            if c.get("description") != "NBA" or not same_person(norm_name(c.get("displayName", "")), want, loose):
                continue
            m = _ID.search(((c.get("image") or {}).get("default")) or "")
            if m:
                return m.group(1)
    return None


def build(fetcher, current: list[dict], eras: dict[str, list[dict]], cache: dict,
          budget_s: float = 600) -> tuple[dict, dict, bool]:
    """Returns (published doc, updated cache, complete?)."""
    roster, by_team = roster_ids(fetcher)
    if len(roster) < 300:
        raise FetchError(f"ESPN rosters returned only {len(roster)} players")
    lookups: dict = cache.setdefault("lookup", {})
    ids: dict[str, str] = {}
    end = time.monotonic() + budget_s
    complete = True
    for p in current:
        key = norm_name(p["n"])
        espn = roster.get(key)
        if not espn:
            # same team and last name, one candidate only (Nic / Nicolas Claxton, Bub Carrington)
            cands = by_team.get((p.get("t", ""), last_name(key)), [])
            if len(cands) == 1:
                espn = cands[0][1]
        if not espn:  # free agents and the rest: search, accepting first-name variants
            ck = "cur:" + key
            if ck not in lookups and time.monotonic() <= end:
                try:
                    lookups[ck] = search_id(fetcher, p["n"], loose=True)
                except (FetchError, ValueError) as exc:
                    log.warning("ESPN search %s: %s", p["n"], exc)
            espn = lookups.get(ck)
            if ck not in lookups:
                complete = False
        if espn:
            ids[p["id"]] = espn
    for era_players in eras.values():
        for p in era_players:
            key = norm_name(p["n"])
            if key in roster:
                ids[p["id"]] = roster[key]
                continue
            if key not in lookups:
                if time.monotonic() > end:
                    complete = False
                    continue
                try:
                    lookups[key] = search_id(fetcher, p["n"])
                except (FetchError, ValueError) as exc:
                    log.warning("ESPN search %s: %s", p["n"], exc)
                    complete = False
                    continue
            if lookups[key]:
                ids[p["id"]] = lookups[key]
    return {"base": BASE, "ids": ids}, cache, complete
