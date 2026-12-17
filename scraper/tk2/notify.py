"""New-update signal. There is no push server: the app checks meta/state.json on GitHub
every hour and shows its own notification when `latestUpdate` changes. This hook only
records the event in the run log (and lets tests observe it)."""
from __future__ import annotations

import logging

log = logging.getLogger("tk2.notify")
TITLE = "עדכון רייטינג חדש ב-2K זמין!"


def send_update_notification(update_id: str, movers_count: int, enabled: bool = True) -> None:
    log.info("new update %s published (%d movers); apps will notify on their next check",
             update_id, movers_count)
