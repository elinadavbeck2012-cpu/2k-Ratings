"""Rating-update schedule: turn 2kratings season-chart labels into dated entries,
apply manual overrides, and pick the id for a freshly detected update."""
from __future__ import annotations

import datetime as dt
import json
import re
from pathlib import Path

LAUNCH_DATE = dt.date(2026, 9, 4)   # NBA 2K27 release date
LAUNCH_LABEL_RE = re.compile(r"launch", re.I)
MONTHS = {m: i for i, m in enumerate(
    ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"], 1)}
OVERRIDES_FILE = Path(__file__).resolve().parent.parent / "schedule_overrides.json"


def parse_label_date(label: str) -> dt.date | None:
    if LAUNCH_LABEL_RE.search(label):
        return LAUNCH_DATE
    m = re.match(r"\s*([A-Za-z]{3})[a-z]*\.?\s+(\d{1,2}),\s*(\d{4})", label)
    if not m:
        return None
    mon = MONTHS.get(m.group(1).lower())
    if not mon:
        return None
    try:
        return dt.date(int(m.group(3)), mon, int(m.group(2)))
    except ValueError:
        return None


def load_overrides() -> dict:
    try:
        return json.loads(OVERRIDES_FILE.read_text())
    except (OSError, ValueError):
        return {}


def build_schedule(labels: list[str], past_count: int, overrides: dict | None = None) -> list[dict]:
    """labels: all season-chart labels in order. past_count: how many of them already happened.
    Returns entries {label, date (ISO or None), status: past|expected, official: bool}."""
    overrides = overrides if overrides is not None else load_overrides()
    out = []
    for i, label in enumerate(labels):
        d = parse_label_date(label)
        ov = overrides.get(label) or (overrides.get(d.isoformat()) if d else None) or {}
        if ov.get("date"):
            d = dt.date.fromisoformat(ov["date"])
        out.append({
            "label": label,
            "date": d.isoformat() if d else None,
            "status": "past" if i < past_count else "expected",
            "official": bool(ov.get("official", False)) or i < past_count,
        })
    return out


def entry_id(entry: dict, index: int) -> str:
    return entry["date"] or f"slot-{index}"


def choose_update_id(today: dt.date, schedule: list[dict], window_days: int = 3) -> tuple[str, str]:
    """When a new update is detected, align it with the nearest scheduled date if close,
    so ids match the dates used by the sources. Returns (id, label)."""
    best = None
    for e in schedule:
        if e["status"] != "expected" or not e["date"]:
            continue
        d = dt.date.fromisoformat(e["date"])
        gap = abs((d - today).days)
        if gap <= window_days and (best is None or gap < best[0]):
            best = (gap, e)
    if best:
        return best[1]["date"], best[1]["label"]
    return today.isoformat(), today.strftime("%b. %-d, %Y")


def mark_past(schedule: list[dict], update_id: str, label: str) -> list[dict]:
    """Record a newly happened update in the schedule (insert if it was unscheduled)."""
    for e in schedule:
        if e["date"] == update_id:
            e["status"], e["official"] = "past", True
            return schedule
    # unscheduled update, or an undated slot (e.g. All-Star Weekend) happening now
    nxt = next((e for e in schedule if e["status"] == "expected"), None)
    if nxt is not None and nxt["date"] is None:
        nxt.update({"date": update_id, "status": "past", "official": True})
        return schedule
    schedule.append({"label": label, "date": update_id, "status": "past", "official": True})
    schedule.sort(key=lambda e: (e["date"] is None, e["date"] or ""))
    return schedule
