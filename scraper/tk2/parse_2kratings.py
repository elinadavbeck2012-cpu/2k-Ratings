"""Parsers for 2kratings.com pages. Every parser is defensive: it returns what it can
and raises ParseError only when the page is clearly not what we expect, so a layout
change is detected instead of silently storing garbage."""
from __future__ import annotations

import re
from dataclasses import dataclass, field

from bs4 import BeautifulSoup

BASE = "https://www.2kratings.com"
POSITIONS = {"PG", "SG", "SF", "PF", "C"}
# data-* keys on roster rows that are not numeric attributes
NON_NUMERIC = {"potential"}


class ParseError(Exception):
    pass


@dataclass
class RosterPlayer:
    id: str                     # 2kratings slug, unique per version
    name: str
    team: str                   # team name or abbreviation
    positions: list[str]
    ovr: int
    diff: int | None            # latest-update OVR change shown by the site
    attrs: dict[str, int] = field(default_factory=dict)
    potential: str | None = None


def slug_from_url(url: str) -> str:
    return url.rstrip("/").rsplit("/", 1)[-1]


def norm(s: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", s.lower()).strip("-")


def _int(s) -> int | None:
    try:
        return int(float(str(s).strip()))
    except (TypeError, ValueError):
        return None


def parse_team_abbreviations(home_html: str) -> dict[str, str]:
    """Map team slug -> abbreviation, from the homepage menu ('ATL Logo' images)."""
    soup = BeautifulSoup(home_html, "html.parser")
    out: dict[str, str] = {}
    for a in soup.find_all("a", href=True):
        if "/teams/" not in a["href"]:
            continue
        img = a.find("img", alt=True)
        if img and img["alt"].endswith(" Logo"):
            abbr = img["alt"][:-5].strip()
            if 2 <= len(abbr) <= 4 and abbr.isupper():
                out[slug_from_url(a["href"])] = abbr
    return out


def parse_team_links(listing_html: str, prefix_filter=None) -> list[str]:
    """Team page URLs found on an index page such as /classic-teams or /all-time-teams."""
    soup = BeautifulSoup(listing_html, "html.parser")
    seen, out = set(), []
    main = soup.find("main") or soup
    for a in main.find_all("a", href=True):
        href = a["href"]
        if "/teams/" not in href or "#" in href:
            continue
        slug = slug_from_url(href)
        if prefix_filter and not prefix_filter(slug):
            continue
        if slug not in seen:
            seen.add(slug)
            out.append(f"{BASE}/teams/{slug}")
    return out


def parse_team_title(html: str) -> str:
    m = re.search(r"<title>\s*(.*?)\s+NBA 2K\d+ Roster", html, re.S)
    if m:
        return m.group(1).strip()
    m = re.search(r"<title>(.*?)</title>", html, re.S)
    return m.group(1).split("|")[0].strip() if m else ""


def parse_roster(html: str, team_label: str) -> list[RosterPlayer]:
    soup = BeautifulSoup(html, "html.parser")
    table = soup.find("table", id="lists-table")
    if table is None:
        raise ParseError("roster table #lists-table not found")
    body = table.find("tbody") or table
    players: list[RosterPlayer] = []
    for tr in body.find_all("tr"):
        a = tr.find("a", class_="player-name")
        if a is None or not a.get("href"):
            continue
        tds = tr.find_all("td")
        if len(tds) < 3:
            continue
        ovr_box = tds[2].find("span", class_="attribute-box")
        ovr = _int(ovr_box.get_text()) if ovr_box else _int(tds[2].get("data-sort"))
        if ovr is None:
            continue
        diff = None
        dspan = tds[2].find("span", class_=re.compile(r"diff-(plus|minus)"))
        if dspan is not None:
            title = dspan.get("title") or ""
            diff = _int(title.replace("+", ""))
            if diff is None:
                mag = _int(dspan.get_text())
                if mag is not None:
                    diff = -mag if "diff-minus" in dspan.get("class", []) else mag
        positions = []
        for pa in tr.find_all("a", href=True):
            txt = pa.get_text(strip=True)
            if txt in POSITIONS and "/lists/" in pa["href"] and txt not in positions:
                positions.append(txt)
        attrs, potential = {}, None
        for k, v in tr.attrs.items():
            if not k.startswith("data-"):
                continue
            key = k[5:]
            if key in NON_NUMERIC:
                potential = v
                continue
            iv = _int(v)
            if iv is not None:
                attrs[key] = iv
        players.append(RosterPlayer(
            id=slug_from_url(a["href"]), name=a.get("data-full") or a.get_text(strip=True),
            team=team_label, positions=positions, ovr=ovr, diff=diff,
            attrs=attrs, potential=potential))
    return players


@dataclass
class PlayerPage:
    categories: list[tuple[str, list[tuple[str, int, int | None]]]]  # (category, [(name, value, delta)])
    season_labels: list[str]
    season_values: list[int | None]
    years: dict[str, int]            # "NBA 2K10" -> 69
    draft_year: int | None


def _chart(html: str, canvas_id: str) -> tuple[list[str], list[str]]:
    m = re.search(r'getElementById\("%s"\)(.*?)</script>' % re.escape(canvas_id), html, re.S)
    if not m:
        return [], []
    block = m.group(1)
    lm = re.search(r"labels\s*:\s*\[(.*?)\]", block, re.S)
    dm = re.search(r"data\s*:\s*\[(.*?)\]", block, re.S)
    labels = re.findall(r'"([^"]*)"', lm.group(1)) if lm else []
    data = [x.strip().strip('"') for x in dm.group(1).split(",")] if dm else []
    # trailing comma produces one extra empty element
    if data and len(data) > len(labels):
        data = data[:len(labels)]
    return labels, data


def parse_player_page(html: str) -> PlayerPage:
    soup = BeautifulSoup(html, "html.parser")
    cats: list[tuple[str, list[tuple[str, int, int | None]]]] = []
    pane = soup.find(id="nav-attributes-classic")
    if pane is not None:
        for card in pane.find_all("div", class_="card"):
            h4 = card.find("h4")
            if h4 is None:
                continue
            for sp in h4.find_all("span"):
                sp.extract()
            cname = h4.get_text(" ", strip=True)
            items = []
            for li in card.find_all("li"):
                box = li.find("span", class_="attribute-box")
                if box is None:
                    continue
                val = _int(box.get_text())
                exp = li.find("span", class_="exponent")
                delta = _int(exp.get_text().replace("+", "")) if exp else None
                for sp in li.find_all("span"):
                    sp.extract()
                aname = li.get_text(" ", strip=True)
                if val is not None and aname:
                    items.append((aname, val, delta))
            if cname:
                cats.append((cname, items))
    s_labels, s_data = _chart(html, "chartjs-dashboard-line-player")
    y_labels, y_data = _chart(html, "chartjs-dashboard-line-year")
    years = {}
    for lab, val in zip(y_labels, y_data):
        iv = _int(val)
        if iv is not None:
            years[lab.strip()] = iv
    dm = re.search(r"(\d{4}) NBA Draft</a>", html)
    return PlayerPage(
        categories=cats, season_labels=s_labels,
        season_values=[_int(v) for v in s_data], years=years,
        draft_year=int(dm.group(1)) if dm else None)


def build_attribute_catalog(page: PlayerPage, roster_keys: list[str]) -> list[dict]:
    """Match the attribute names shown on a player page (with their categories) to the
    data-* keys found on roster rows. Exact slug matches first, then the remaining ones
    in order. Keys never seen on a player page go to an 'Other' category."""
    named = []  # (category, display name)
    for cname, items in page.categories:
        for aname, _v, _d in items:
            named.append((cname, aname))
        if not items and norm(cname) in roster_keys:
            named.append((cname, cname))  # e.g. Intangibles: a category that is itself a value
    remaining = [k for k in roster_keys]
    assigned: dict[int, str] = {}
    for i, (cname, aname) in enumerate(named):
        k = norm(aname)
        if k in remaining:
            remaining.remove(k)
            assigned[i] = k
    for i in range(len(named)):
        if i not in assigned and remaining:
            assigned[i] = remaining.pop(0)
    catalog = [{"key": assigned[i], "name": named[i][1], "category": named[i][0]}
               for i in range(len(named)) if i in assigned]
    for k in remaining:
        catalog.append({"key": k, "name": k.replace("-", " ").title(), "category": "Other"})
    return catalog
