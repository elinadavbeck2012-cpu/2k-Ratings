"""Storage: a folder of JSON files. In GitHub Actions that folder is a checkout of the
repository's `data` branch, which the workflow commits and pushes after each run; the app
downloads the files from raw.githubusercontent.com.

Layout (<folder>/<doc>.json):
  meta/state           schedule, attribute catalog, versions, detection state
  current/latest       every Current player: ovr, attributes, latest-update deltas
  history/current      per-player overall at each past update
  updates/{id}         movers of one update
  snapshots/{id}       archived full snapshot of one update
  eras/classic, eras/alltime   Classic / All-Time players with rookie ratings
  cache/rookie         rookie-rating lookups, so each player is resolved only once
"""
from __future__ import annotations

import json
import os
from pathlib import Path


class LocalStore:
    def __init__(self, root: str | Path = "out"):
        self.root = Path(root)

    def _p(self, col: str, doc: str) -> Path:
        return self.root / col / f"{doc}.json"

    def get(self, col: str, doc: str) -> dict | None:
        p = self._p(col, doc)
        return json.loads(p.read_text()) if p.exists() else None

    def set(self, col: str, doc: str, data: dict):
        p = self._p(col, doc)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")))

    def list_ids(self, col: str) -> list[str]:
        d = self.root / col
        return sorted(p.stem for p in d.glob("*.json")) if d.exists() else []


def open_store():
    return LocalStore(os.environ.get("LOCAL_STORE_DIR", "out"))
