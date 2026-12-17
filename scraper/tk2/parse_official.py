"""Backup source: the official nba.2k.com ratings page. It exposes the date of the
latest update and the top 10 players, which is enough to detect an update when
2kratings is unavailable."""
from __future__ import annotations

import datetime as dt
import re

from bs4 import BeautifulSoup

URL = "https://nba.2k.com/2k27/ratings/"


def parse_official(html: str) -> dict:
    soup = BeautifulSoup(html, "html.parser")
    updated = None
    t = soup.find("time", attrs={"datetime": True})
    if t is not None:
        try:
            updated = dt.date.fromisoformat(t["datetime"][:10])
        except ValueError:
            updated = None
    if updated is None:
        m = re.search(r"Updated\s+([A-Z][a-z]{2})\s+(\d{1,2}),\s+(\d{4})", soup.get_text(" "))
        if m:
            updated = dt.datetime.strptime(" ".join(m.groups()), "%b %d %Y").date()
    top = []
    for item in soup.find_all(class_="av-ratings-top-ten__item"):
        name = item.find(class_="av-ratings-top-ten__name")
        ovr = item.find(class_="av-ratings-top-ten__ovr")
        team = item.find(class_="av-ratings-top-ten__team")
        if name and ovr and ovr.get_text(strip=True).isdigit():
            top.append({"name": name.get_text(strip=True), "ovr": int(ovr.get_text(strip=True)),
                        "team": team.get_text(strip=True) if team else ""})
    return {"updated": updated.isoformat() if updated else None, "top": top}
