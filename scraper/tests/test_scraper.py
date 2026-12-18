import datetime as dt
import json
from pathlib import Path

import pytest

from tk2 import main as m
from tk2 import rookie, schedule as sched
from tk2.parse_2kratings import (build_attribute_catalog, parse_player_page, parse_roster,
                                 parse_team_abbreviations, parse_team_title)
from tk2.parse_official import parse_official

FIX = Path(__file__).parent / "fixtures"


def read(name):
    return (FIX / name).read_text(encoding="utf-8")


# ---------------- parsers on real pages ----------------
def test_roster_real_page():
    players = parse_roster(read("team_gsw.html"), "GSW")
    assert len(players) >= 15
    curry = next(p for p in players if p.id == "stephen-curry")
    assert curry.ovr == 96 and curry.diff == 1
    assert curry.positions == ["PG", "SG"]
    assert curry.attrs["shot-3pt"] == 99 and curry.potential == "A+"
    assert len(curry.attrs) >= 30
    assert parse_team_title(read("team_gsw.html")) == "Golden State Warriors"


def test_player_page_and_catalog():
    page = parse_player_page(read("player_curry.html"))
    assert page.draft_year == 2009
    assert page.years["NBA 2K10"] == 69
    assert page.season_labels[0].startswith("NBA 2K27 Launch")
    assert page.season_values[:5] == [93, 95, 95, 95, 96]
    assert page.season_values[5] is None
    cats = dict(page.categories)
    mid = next(x for x in cats["Outside Scoring"] if x[0] == "Mid-Range Shot")
    assert mid[1:] == (90, -4)
    roster = parse_roster(read("team_gsw.html"), "GSW")
    catalog = build_attribute_catalog(page, list(roster[0].attrs))
    keys = [c["key"] for c in catalog]
    assert catalog[0] == {"key": "shot-3pt", "name": "Three-Point Shot", "category": "Outside Scoring"}
    assert len(keys) == len(set(keys)) == len(roster[0].attrs)
    assert not [c for c in catalog if c["category"] == "Other"]


def test_official_page():
    data = parse_official(read("official.html"))
    assert data["updated"] == "2026-12-17"
    assert data["top"][0]["name"] == "Victor Wembanyama" and data["top"][0]["ovr"] == 98


def test_broken_layout_raises():
    with pytest.raises(m.ParseError):
        parse_roster("<html><body><p>maintenance</p></body></html>", "X")


# ---------------- schedule / rookie ----------------
def test_label_dates():
    assert sched.parse_label_date("Nov. 5, 2026") == dt.date(2026, 11, 5)
    assert sched.parse_label_date("NBA 2K27 Launch Rating") == sched.LAUNCH_DATE
    assert sched.parse_label_date("NBA All-Star Weekend") is None


def test_schedule_and_update_id():
    labels = ["NBA 2K27 Launch Rating", "Dec. 17, 2026", "Jan. 7, 2027", "NBA All-Star Weekend"]
    s = sched.build_schedule(labels, 2, overrides={})
    assert [e["status"] for e in s] == ["past", "past", "expected", "expected"]
    assert s[2]["official"] is False
    assert sched.choose_update_id(dt.date(2027, 1, 8), s) == ("2027-01-07", "Jan. 7, 2027")
    uid, _ = sched.choose_update_id(dt.date(2027, 1, 20), s)
    assert uid == "2027-01-20"
    s = sched.mark_past(s, "2027-01-07", "Jan. 7, 2027")
    assert s[2]["status"] == "past"
    s = sched.mark_past(s, "2027-02-13", "x")   # next expected slot is the undated All-Star one
    assert s[3]["date"] == "2027-02-13" and s[3]["status"] == "past"


def test_schedule_override_official():
    s = sched.build_schedule(["Jan. 7, 2027"], 0, overrides={"2027-01-07": {"official": True}})
    assert s[0]["official"] is True


def test_rookie_game_mapping():
    assert rookie.game_for_season(1984) is None
    assert rookie.game_for_season(1999) == "NBA 2K"
    assert rookie.game_for_season(2000) == "NBA 2K1"
    assert rookie.game_for_season(2009) == "NBA 2K10"
    assert rookie.base_slug("michael-jordan-1995-96-chicago-bulls", "1995-96-chicago-bulls") == "michael-jordan"


# ---------------- end-to-end with fake pages ----------------
def roster_html(title, rows):
    trs = []
    for slug, name, pos, ovr, diff, attrs in rows:
        data = " ".join(f'data-{k}="{v}"' for k, v in attrs.items())
        dspan = ""
        if diff:
            cls = "diff-plus" if diff > 0 else "diff-minus"
            dspan = f'<span class="{cls}" title="{diff:+d}"> {abs(diff)} </span>'
        plinks = "".join(f'<a href="https://www.2kratings.com/lists/x" title="p">{p}</a>' for p in pos)
        trs.append(
            f'<tr {data} data-potential="B"><td>1.</td><td><a href="https://www.2kratings.com/{slug}" '
            f'class="player-name" data-full="{name}">{name}</a> {plinks}</td><td data-sort="{ovr}">'
            f'<span class="attribute-box">{ovr}</span>{dspan}</td><td></td><td></td></tr>')
    return (f"<html><head><title>{title} NBA 2K27 Roster | 2K Ratings</title></head><body>"
            f'<table id="lists-table"><tbody>{"".join(trs)}</tbody></table></body></html>')


def player_html(values, deltas):
    labels = '"NBA 2K27 Launch Rating", "Nov. 5, 2026", "Nov. 19, 2026", "Jan. 7, 2027",'
    data = ", ".join("" if v is None else str(v) for v in values) + ","
    items = "".join(
        f'<li><span class="attribute-box">{v}</span>'
        + (f'<span class="exponent">{d:+d}</span>' if d else "") + f" {n}</li>"
        for n, v, d in deltas)
    return ('<html><body><div id="nav-attributes-classic"><div class="card"><h4>'
            f'<span>80</span> Outside Scoring</h4><ul>{items}</ul></div></div>'
            '<script>new Chart(document.getElementById("chartjs-dashboard-line-player"), {data: {'
            f'labels: [{labels}], datasets: [{{data: [{data}]}}]}}}});</script></body></html>')


class FakeFetcher:
    def __init__(self, pages):
        self.pages = pages
        self.request_count = 0

    def get(self, url, allow_404=False):
        self.request_count += 1
        if url in self.pages:
            return self.pages[url]
        if allow_404:
            return None
        raise m.FetchError("404 " + url)


def build_pages(ovrs, diffs):
    B = "https://www.2kratings.com"
    home = ('<html><body><a href="https://www.2kratings.com/teams/team-a"><img alt="AAA Logo"></a>'
            '<a href="https://www.2kratings.com/teams/team-b"><img alt="BBB Logo"></a></body></html>')
    names = {"p1": "Player One", "p2": "Player Two", "p3": "Player Three", "p4": "Player Four"}
    rows_a, rows_b = [], []
    for i, pid in enumerate(names):
        row = (pid, names[pid], ["PG"] if i % 2 == 0 else ["C"], ovrs[pid], diffs.get(pid),
               {"shot-3pt": 70 + i, "layup": 60 + i})
        (rows_a if i < 2 else rows_b).append(row)
    pages = {
        B + "/": home,
        B + "/teams/team-a": roster_html("Team A", rows_a),
        B + "/teams/team-b": roster_html("Team B", rows_b),
        B + "/lists/rating-movers": roster_html("Movers", rows_a[:1]),
        B + "/classic-teams": "<html><body><main>" + "".join(
            f'<a href="{B}/teams/1995-96-team-{i}">t</a>' for i in range(10)) + "</main></body></html>",
        B + "/all-time-teams": "<html><body><main></main></body></html>",
    }
    for i in range(10):
        pages[f"{B}/teams/1995-96-team-{i}"] = roster_html(
            f"1995-96 Team {i}", [(f"legend-{i}-1995-96-team-{i}", f"Legend {i}", ["SF"], 95, None, {})])
    hist = {"p1": [80, 82, 84], "p2": [75, 75, 76], "p3": [70, 71, 71], "p4": [60, 60, 62]}
    for pid, vals in hist.items():
        pages[f"{B}/{pid}"] = player_html(vals + [None], [("Three-Point Shot", 70, 2), ("Layup", 60, -1)])
    return pages


def test_pipeline_backfill_then_update(tmp_path, monkeypatch):
    monkeypatch.setenv("LOCAL_STORE_DIR", str(tmp_path / "store"))
    monkeypatch.delenv("FIREBASE_SERVICE_ACCOUNT", raising=False)
    monkeypatch.setattr(m, "MIN_CURRENT_PLAYERS", 1)
    monkeypatch.setattr(m, "MIN_CHANGED_FOR_UPDATE", 2)
    monkeypatch.setattr(m, "MIN_TEAMS", 1)
    monkeypatch.setattr(m, "MIN_CATALOG", 1)
    monkeypatch.setattr(sched, "load_overrides", lambda: {})

    ovrs = {"p1": 84, "p2": 76, "p3": 71, "p4": 62}
    run = m.Run()
    run.f = run.wiki = FakeFetcher(build_pages(ovrs, {"p1": 2, "p2": 1, "p4": 2}))
    run.backfill()
    run.eras()
    run.save_meta()
    st = run.store
    meta = st.get("meta", "state")
    assert meta["updates"] == ["2026-09-04", "2026-11-05", "2026-11-19"]
    assert meta["latestUpdate"] == "2026-11-19"
    assert [e["status"] for e in meta["schedule"]] == ["past", "past", "past", "expected"]
    mv = st.get("updates", "2026-11-19")["movers"]
    assert {(x["id"], x["old"], x["new"]) for x in mv} == {("p1", 82, 84), ("p2", 75, 76), ("p4", 60, 62)}
    cur = st.get("current", "latest")["players"]
    p1 = next(p for p in cur if p["id"] == "p1")
    assert p1["ad"] == [2, -1]  # deltas mapped to the catalog order (3pt, layup)
    classic = st.get("eras", "classic")["players"]
    assert len(classic) == 10 and classic[0]["rs"] == "na"   # no base page and no wiki data

    # --- next update on Jan 8 (aligned to the scheduled Jan 7) ---
    ovrs2 = {"p1": 86, "p2": 74, "p3": 71, "p4": 62}
    run2 = m.Run()
    run2.f = run2.wiki = FakeFetcher(build_pages(ovrs2, {"p1": 2, "p2": -2}))
    run2.now = dt.datetime(2027, 1, 8, 18, tzinfo=dt.timezone.utc)
    sent = []
    monkeypatch.setattr(m.notify, "send_update_notification", lambda uid, n, en=True: sent.append((uid, n)))
    run2.check()
    run2.save_meta()
    meta = st.get("meta", "state")
    assert meta["latestUpdate"] == "2027-01-07"
    assert sent == [("2027-01-07", 2)]
    mv = st.get("updates", "2027-01-07")["movers"]
    assert {(x["id"], x["old"], x["new"]) for x in mv} == {("p1", 84, 86), ("p2", 76, 74)}
    hist = st.get("history", "current")
    assert hist["players"]["p1"] == [80, 82, 84, 86]
    assert meta["schedule"][3]["status"] == "past"

    # --- an unchanged check does nothing heavy ---
    run3 = m.Run()
    run3.f = run3.wiki = FakeFetcher(build_pages(ovrs2, {"p1": 2, "p2": -2}))
    run3.now = dt.datetime(2027, 1, 8, 20, tzinfo=dt.timezone.utc)
    run3.check()
    assert run3.f.request_count == 2  # movers page + official page only


def test_headshot_name_matching():
    from tk2.headshots import norm_name, same_person
    assert norm_name("Jimmy Butler III") == "jimmy butler"
    assert norm_name("L.J. Cryer") == norm_name("LJ Cryer")
    assert norm_name("Luka Dončić") == "luka doncic"
    assert norm_name("De’Anthony Melton") == "deanthony melton"
    assert same_person("nic claxton", "nicolas claxton", loose=True)
    assert not same_person("nic claxton", "nicolas claxton", loose=False)
    assert not same_person("seth curry", "stephen curry", loose=True)
