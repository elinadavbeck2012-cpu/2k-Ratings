"""Push notification through Firebase Cloud Messaging (topic based: the app subscribes
to the topic when notifications are on, and unsubscribes when they are off)."""
from __future__ import annotations

import logging

log = logging.getLogger(__name__)
TOPIC = "rating-updates"
TITLE = "עדכון רייטינג חדש ב-2K זמין!"


def send_update_notification(update_id: str, movers_count: int, enabled: bool) -> bool:
    if not enabled:
        log.info("FCM disabled (no Firebase credentials); would notify for %s", update_id)
        return False
    from firebase_admin import messaging
    body = f"{movers_count} שחקנים שינו רייטינג. הקישו לצפייה בטבלה"
    msg = messaging.Message(
        topic=TOPIC,
        notification=messaging.Notification(title=TITLE, body=body),
        data={"updateId": update_id, "type": "rating_update"},
        android=messaging.AndroidConfig(
            priority="high",
            notification=messaging.AndroidNotification(channel_id="rating_updates", icon="ic_stat_notify"),
        ),
    )
    msg_id = messaging.send(msg)
    log.info("FCM sent: %s", msg_id)
    return True
