"""Polite HTTP fetcher: identifying user agent, delay between requests,
retries with backoff, and a conditional-request disk cache (ETag / Last-Modified)."""
from __future__ import annotations

import hashlib
import json
import logging
import os
import time
from pathlib import Path

import requests

log = logging.getLogger(__name__)

REPO = os.environ.get("GITHUB_REPOSITORY", "2k-ratings-tracker")
USER_AGENT = (
    "2kRatingsTracker/1.0 (personal, non-commercial ratings tracker; "
    f"low frequency; +https://github.com/{REPO})"
)


class FetchError(Exception):
    pass


class Fetcher:
    def __init__(self, cache_dir: str | Path = ".http-cache", delay: float = 3.0,
                 retries: int = 3, timeout: float = 30.0):
        self.cache_dir = Path(cache_dir)
        self.cache_dir.mkdir(parents=True, exist_ok=True)
        self.delay = delay
        self.retries = retries
        self.timeout = timeout
        self.session = requests.Session()
        self.session.headers.update({
            "User-Agent": USER_AGENT,
            "Accept": "text/html,application/xhtml+xml",
            "Accept-Language": "en-US,en;q=0.8",
        })
        self._last_request = 0.0
        self.request_count = 0

    def _cache_paths(self, url: str) -> tuple[Path, Path]:
        key = hashlib.sha1(url.encode()).hexdigest()
        return self.cache_dir / f"{key}.html", self.cache_dir / f"{key}.json"

    def _wait(self):
        elapsed = time.monotonic() - self._last_request
        if elapsed < self.delay:
            time.sleep(self.delay - elapsed)
        self._last_request = time.monotonic()

    def get(self, url: str, allow_404: bool = False) -> str | None:
        body_path, meta_path = self._cache_paths(url)
        headers = {}
        if body_path.exists() and meta_path.exists():
            meta = json.loads(meta_path.read_text())
            if meta.get("etag"):
                headers["If-None-Match"] = meta["etag"]
            if meta.get("last_modified"):
                headers["If-Modified-Since"] = meta["last_modified"]

        last_exc: Exception | None = None
        for attempt in range(self.retries):
            self._wait()
            self.request_count += 1
            try:
                r = self.session.get(url, headers=headers, timeout=self.timeout)
            except requests.RequestException as exc:
                last_exc = exc
                log.warning("GET %s failed (%s), attempt %d", url, exc, attempt + 1)
                time.sleep(5 * (attempt + 1))
                continue
            if r.status_code == 304 and body_path.exists():
                return body_path.read_text(encoding="utf-8")
            if r.status_code == 404 and allow_404:
                return None
            if r.status_code == 429 or r.status_code >= 500:
                retry_after = int(r.headers.get("Retry-After", "0") or 0)
                log.warning("GET %s -> %d, backing off", url, r.status_code)
                time.sleep(max(retry_after, 15 * (attempt + 1)))
                last_exc = FetchError(f"HTTP {r.status_code}")
                continue
            if r.status_code != 200:
                raise FetchError(f"GET {url} -> HTTP {r.status_code}")
            r.encoding = r.encoding or "utf-8"
            text = r.text
            body_path.write_text(text, encoding="utf-8")
            meta_path.write_text(json.dumps({
                "etag": r.headers.get("ETag"),
                "last_modified": r.headers.get("Last-Modified"),
            }))
            return text
        raise FetchError(f"GET {url} failed after {self.retries} attempts: {last_exc}")
