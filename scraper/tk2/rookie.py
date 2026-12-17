"""Rookie rating for Classic / All-Time players: the player's overall in the NBA 2K
game of his rookie season. Statuses: ok (found), none (no NBA 2K game existed that
season, i.e. rookie season before 1999-00), na (game existed but no data found)."""
from __future__ import annotations

import json
import logging
import re
import urllib.parse

from .fetch import Fetcher, FetchError
from .parse_2kratings import BASE, parse_player_page

log = logging.getLogger(__name__)
FIRST_2K_SEASON = 1999  # NBA 2K released for the 1999-00 season


def game_for_season(start_year: int) -> str | None:
    if start_year < FIRST_2K_SEASON:
        return None
    if start_year == FIRST_2K_SEASON:
        return "NBA 2K"
    return f"NBA 2K{start_year - FIRST_2K_SEASON}"


def base_slug(player_slug: str, team_slug: str) -> str:
    suffix = "-" + team_slug
    return player_slug[: -len(suffix)] if player_slug.endswith(suffix) else player_slug


def wiki_rookie_year(fetcher: Fetcher, name: str) -> int | None:
    for title in (f"{name} (basketball)", name):
        url = ("https://en.wikipedia.org/w/api.php?action=query&prop=revisions&rvprop=content"
               "&rvslots=main&format=json&redirects=1&titles=" + urllib.parse.quote(title))
        try:
            text = fetcher.get(url, allow_404=True)
        except FetchError as exc:
            log.warning("wikipedia lookup failed for %s: %s", name, exc)
            return None
        if not text:
            continue
        try:
            pages = json.loads(text)["query"]["pages"]
        except (ValueError, KeyError):
            continue
        for page in pages.values():
            revs = page.get("revisions")
            if not revs:
                continue
            wt = revs[0].get("slots", {}).get("main", {}).get("*", "")
            if "nfobox basketball biography" not in wt:
                continue
            for field in ("career_start", "draft_year"):
                m = re.search(r"\|\s*%s\s*=\s*\[?\[?(\d{4})" % field, wt)
                if m:
                    return int(m.group(1))
    return None


def resolve(fetcher: Fetcher, wiki: Fetcher, base: str, name: str) -> dict:
    """Returns {g: game name or None, r: rating or None, s: ok|none|na}."""
    try:
        html = fetcher.get(f"{BASE}/{base}", allow_404=True)
    except FetchError:
        html = None
    page = parse_player_page(html) if html else None
    if page and page.years:
        start = page.draft_year
        if start is None:
            # undrafted: the earliest game on record is the best available guess
            first = sorted(page.years, key=_game_order)[0]
            return {"g": first, "r": page.years[first], "s": "ok"}
        game = game_for_season(start)
        if game is None:
            return {"g": None, "r": None, "s": "none"}
        if game in page.years:
            return {"g": game, "r": page.years[game], "s": "ok"}
        return {"g": game, "r": None, "s": "na"}
    year = wiki_rookie_year(wiki, name)
    if year is None:
        return {"g": None, "r": None, "s": "na"}
    game = game_for_season(year)
    if game is None:
        return {"g": None, "r": None, "s": "none"}
    return {"g": game, "r": None, "s": "na"}


def _game_order(game: str) -> int:
    m = re.search(r"2K(\d*)$", game)
    return int(m.group(1) or 0) if m else 999
