"""Storage. Firestore when FIREBASE_SERVICE_ACCOUNT is set (the JSON key, from a GitHub
Secret), otherwise a local folder of JSON files (dry runs and tests).

Layout (each a single document, all well under Firestore's 1 MiB limit):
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


class FirestoreStore:
    def __init__(self, service_account_json: str):
        import firebase_admin
        from firebase_admin import credentials, firestore
        info = json.loads(service_account_json)
        if not firebase_admin._apps:
            firebase_admin.initialize_app(credentials.Certificate(info))
        self.db = firestore.client()
        self.project_id = info.get("project_id")

    def get(self, col: str, doc: str) -> dict | None:
        snap = self.db.collection(col).document(doc).get()
        return snap.to_dict() if snap.exists else None

    def set(self, col: str, doc: str, data: dict):
        self.db.collection(col).document(doc).set(data)

    def list_ids(self, col: str) -> list[str]:
        return sorted(d.id for d in self.db.collection(col).list_documents())


def open_store():
    sa = os.environ.get("FIREBASE_SERVICE_ACCOUNT", "").strip()
    if sa:
        return FirestoreStore(sa)
    return LocalStore(os.environ.get("LOCAL_STORE_DIR", "out"))
