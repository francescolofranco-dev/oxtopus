#!/usr/bin/env python3
"""Automate App Store Connect build attachment, metadata/screenshot sync, and production review submission."""

from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

ASC_BASE_URL = "https://api.appstoreconnect.apple.com"
DEFAULT_APP_ID = "6842456560"

PRIOR_LIVE_STATES = {
    "READY_FOR_SALE",
    "READY_FOR_DISTRIBUTION",
    "REPLACED_WITH_NEW_VERSION",
    "DEVELOPER_REMOVED_FROM_SALE",
    "REMOVED_FROM_SALE",
}
EDITABLE_STATES = {
    "PREPARE_FOR_SUBMISSION",
    "DEVELOPER_REJECTED",
    "REJECTED",
    "METADATA_REJECTED",
    "INVALID_BINARY",
}
CANCELABLE_REVIEW_STATES = {
    "WAITING_FOR_REVIEW",
    "WAITING_FOR_EXPORT_COMPLIANCE",
}
BLOCKING_REVIEW_STATES = {
    "IN_REVIEW",
    "PENDING_DEVELOPER_RELEASE",
    "PROCESSING_FOR_APP_STORE",
    "PENDING_APPLE_RELEASE",
}


class AscApiError(RuntimeError):
    """Error raised when an App Store Connect API request fails."""

    def __init__(self, message: str, status: int | None = None, errors: list[dict[str, Any]] | None = None) -> None:
        super().__init__(message)
        self.status = status
        self.errors = errors or []


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _read_der_length(buf: bytes, offset: int) -> tuple[int, int]:
    first = buf[offset]
    offset += 1
    if first < 0x80:
        return first, offset
    num_bytes = first & 0x7F
    if num_bytes == 0 or offset + num_bytes > len(buf):
        raise ValueError("Invalid DER length")
    length = int.from_bytes(buf[offset : offset + num_bytes], "big")
    return length, offset + num_bytes


def der_to_raw_rs(der_sig: bytes) -> bytes:
    """Convert an ASN.1 DER-encoded ECDSA signature into raw 64-byte r || s."""
    if not der_sig or der_sig[0] != 0x30:
        raise ValueError("Expected DER SEQUENCE")
    seq_len, offset = _read_der_length(der_sig, 1)
    if offset + seq_len > len(der_sig):
        raise ValueError("Truncated DER SEQUENCE")

    parts: list[bytes] = []
    for _ in range(2):
        if offset >= len(der_sig) or der_sig[offset] != 0x02:
            raise ValueError("Expected DER INTEGER")
        int_len, offset = _read_der_length(der_sig, offset + 1)
        if offset + int_len > len(der_sig):
            raise ValueError("Truncated DER INTEGER")
        val = der_sig[offset : offset + int_len]
        offset += int_len
        val = val.lstrip(b"\x00")
        if len(val) > 32:
            raise ValueError(f"ECDSA coordinate exceeds 32 bytes ({len(val)})")
        parts.append(val.rjust(32, b"\x00"))
    return parts[0] + parts[1]


def generate_jwt(key_id: str, issuer_id: str, key_path: str, now: int | None = None) -> str:
    """Generate an ES256 JWT for the App Store Connect API using openssl."""
    iat = int(time.time()) if now is None else int(now)
    exp = iat + 1140  # 19 minutes (Apple max is 20 minutes)
    header = _b64url(json.dumps({"alg": "ES256", "kid": key_id, "typ": "JWT"}, separators=(",", ":")).encode("utf-8"))
    payload = _b64url(
        json.dumps({"iss": issuer_id, "iat": iat, "exp": exp, "aud": "appstoreconnect-v1"}, separators=(",", ":")).encode(
            "utf-8"
        )
    )
    signing_input = f"{header}.{payload}".encode("ascii")

    with tempfile.NamedTemporaryFile(delete=False) as tmp:
        tmp.write(signing_input)
        tmp_path = tmp.name
    try:
        proc = subprocess.run(
            ["openssl", "dgst", "-sha256", "-sign", key_path, tmp_path],
            capture_output=True,
            check=False,
        )
        if proc.returncode != 0:
            raise RuntimeError(f"openssl signing failed: {proc.stderr.decode('utf-8', errors='replace').strip()}")
        raw_sig = der_to_raw_rs(proc.stdout)
    finally:
        try:
            os.unlink(tmp_path)
        except OSError:
            pass

    return f"{header}.{payload}.{_b64url(raw_sig)}"


def _format_asc_errors(status: int, raw_body: bytes) -> tuple[str, list[dict[str, Any]]]:
    text = raw_body.decode("utf-8", errors="replace").strip()
    try:
        parsed = json.loads(text) if text else {}
    except json.JSONDecodeError:
        return f"HTTP {status}: {text or 'empty error body'}", []
    errors = parsed.get("errors") if isinstance(parsed, dict) else None
    if not isinstance(errors, list) or not errors:
        return f"HTTP {status}: {text}", []
    lines = []
    for err in errors:
        code = err.get("code", "")
        title = err.get("title", "")
        detail = err.get("detail", "")
        source = err.get("source", "")
        meta = err.get("meta", "")
        parts = [p for p in [code, title, detail] if p]
        if source:
            parts.append(f"source={json.dumps(source)}")
        if meta:
            parts.append(f"meta={json.dumps(meta)}")
        lines.append(" | ".join(parts))
    return f"HTTP {status}: " + "; ".join(lines), errors


class AscClient:
    """Minimal App Store Connect API v1 HTTP client with JWT refresh and retries."""

    def __init__(self, key_id: str, issuer_id: str, key_path: str, base_url: str = ASC_BASE_URL) -> None:
        self.key_id = key_id
        self.issuer_id = issuer_id
        self.key_path = key_path
        self.base_url = base_url.rstrip("/")
        self._token: str | None = None
        self._token_created_at: float = 0.0

    def _get_token(self) -> str:
        now = time.time()
        if self._token is None or (now - self._token_created_at) >= 600:
            self._token = generate_jwt(self.key_id, self.issuer_id, self.key_path, now=int(now))
            self._token_created_at = now
        return self._token

    def request(self, method: str, path_or_url: str, body: dict[str, Any] | None = None) -> dict[str, Any]:
        url = path_or_url if path_or_url.startswith("http") else f"{self.base_url}{path_or_url}"
        data = json.dumps(body).encode("utf-8") if body is not None else None

        for attempt in range(3):
            headers = {
                "Authorization": f"Bearer {self._get_token()}",
                "Accept": "application/json",
            }
            if data is not None:
                headers["Content-Type"] = "application/json"

            req = urllib.request.Request(url, data=data, headers=headers, method=method)
            try:
                with urllib.request.urlopen(req, timeout=60) as resp:
                    raw = resp.read()
                    if not raw:
                        return {}
                    return json.loads(raw.decode("utf-8"))
            except urllib.error.HTTPError as exc:
                raw_err = exc.read()
                msg, errors = _format_asc_errors(exc.code, raw_err)
                if exc.code in {429, 500, 502, 503, 504} and attempt < 2:
                    time.sleep(2 ** (attempt + 1))
                    continue
                print(f"::error::App Store Connect API {method} {path_or_url} failed: {msg}", file=sys.stderr)
                raise AscApiError(msg, status=exc.code, errors=errors) from exc
            except urllib.error.URLError as exc:
                if attempt < 2:
                    time.sleep(2 ** (attempt + 1))
                    continue
                raise AscApiError(f"Network error calling {method} {path_or_url}: {exc.reason}") from exc

        raise AscApiError(f"Exhausted retries for {method} {path_or_url}")

    def upload_chunk(self, url: str, method: str, chunk: bytes, headers: dict[str, str]) -> None:
        for attempt in range(3):
            req = urllib.request.Request(url, data=chunk, headers=headers, method=method)
            try:
                with urllib.request.urlopen(req, timeout=120) as resp:
                    resp.read()
                    return
            except urllib.error.HTTPError as exc:
                raw_err = exc.read()
                if exc.code in {429, 500, 502, 503, 504} and attempt < 2:
                    time.sleep(2 ** (attempt + 1))
                    continue
                raise AscApiError(
                    f"Upload chunk {method} failed with HTTP {exc.code}: {raw_err.decode('utf-8', errors='replace')}",
                    status=exc.code,
                ) from exc
            except urllib.error.URLError as exc:
                if attempt < 2:
                    time.sleep(2 ** (attempt + 1))
                    continue
                raise AscApiError(f"Upload chunk network error: {exc.reason}") from exc


def wait_for_build(
    client: AscClient,
    app_id: str,
    build_number: str,
    poll_interval: float = 20.0,
    timeout: float = 1500.0,
) -> dict[str, Any]:
    """Poll App Store Connect until the uploaded build finishes processing as VALID."""
    deadline = time.time() + timeout
    query = urllib.parse.urlencode({"filter[app]": app_id, "filter[version]": str(build_number), "limit": "10"})
    path = f"/v1/builds?{query}"

    while True:
        resp = client.request("GET", path)
        builds = [
            b for b in resp.get("data", []) if str(b.get("attributes", {}).get("version", "")) == str(build_number)
        ]
        if builds:
            builds.sort(key=lambda b: b.get("attributes", {}).get("uploadedDate", ""), reverse=True)
            build = builds[0]
            attrs = build.get("attributes", {})
            state = attrs.get("processingState", "UNKNOWN")
            print(f"Build {build_number} (id={build['id']}) processingState={state}")
            if state == "VALID":
                if attrs.get("usesNonExemptEncryption") is None:
                    try:
                        client.request(
                            "PATCH",
                            f"/v1/builds/{build['id']}",
                            {
                                "data": {
                                    "type": "builds",
                                    "id": build["id"],
                                    "attributes": {"usesNonExemptEncryption": False},
                                }
                            },
                        )
                        print(f"Set usesNonExemptEncryption=false on build {build['id']}.")
                    except AscApiError as exc:
                        print(f"::warning::Could not set usesNonExemptEncryption on build {build['id']}: {exc}")
                return build
            if state in {"FAILED", "INVALID"}:
                raise AscApiError(f"Build {build_number} (id={build['id']}) processing ended in state {state}")
        else:
            print(f"Waiting for build {build_number} to appear in App Store Connect...")

        if time.time() >= deadline:
            raise AscApiError(f"Timed out waiting for build {build_number} to become VALID")
        time.sleep(poll_interval)


def _update_version_metadata(client: AscClient, version_obj: dict[str, Any], version_str: str) -> dict[str, Any]:
    attrs = version_obj.get("attributes", {})
    patch_attrs: dict[str, Any] = {}
    if attrs.get("versionString") != version_str:
        patch_attrs["versionString"] = version_str
    if attrs.get("releaseType") != "AFTER_APPROVAL":
        patch_attrs["releaseType"] = "AFTER_APPROVAL"
    if not patch_attrs:
        return version_obj
    resp = client.request(
        "PATCH",
        f"/v1/appStoreVersions/{version_obj['id']}",
        {"data": {"type": "appStoreVersions", "id": version_obj["id"], "attributes": patch_attrs}},
    )
    return resp.get("data", version_obj)


def ensure_editable_version(
    client: AscClient,
    app_id: str,
    version_str: str,
    poll_interval: float = 5.0,
    cancel_timeout: float = 60.0,
) -> tuple[dict[str, Any] | None, bool, str | None]:
    """Find, prepare, or create an editable App Store iOS version with AFTER_APPROVAL releaseType."""
    resp = client.request("GET", f"/v1/apps/{app_id}/appStoreVersions?filter[platform]=IOS&limit=20")
    versions = resp.get("data", [])
    has_prior_live_version = any(v.get("attributes", {}).get("appStoreState") in PRIOR_LIVE_STATES for v in versions)

    for v in versions:
        if v.get("attributes", {}).get("appStoreState") in EDITABLE_STATES:
            print(f"Reusing editable App Store version {v.get('attributes', {}).get('versionString')} (id={v['id']}).")
            return _update_version_metadata(client, v, version_str), has_prior_live_version, None

    cancelable = next(
        (v for v in versions if v.get("attributes", {}).get("appStoreState") in CANCELABLE_REVIEW_STATES),
        None,
    )
    if cancelable is not None:
        v_id = cancelable["id"]
        v_ver = cancelable.get("attributes", {}).get("versionString")
        print(f"Canceling active WAITING_FOR_REVIEW submission for version {v_ver} (id={v_id})...")
        subs_resp = client.request(
            "GET",
            f"/v1/apps/{app_id}/reviewSubmissions?filter[platform]=IOS&filter[state]=WAITING_FOR_REVIEW",
        )
        for sub in subs_resp.get("data", []):
            client.request(
                "PATCH",
                f"/v1/reviewSubmissions/{sub['id']}",
                {"data": {"type": "reviewSubmissions", "id": sub["id"], "attributes": {"canceled": True}}},
            )
            print(f"Canceled reviewSubmission {sub['id']}.")

        deadline = time.time() + cancel_timeout
        while True:
            cur = client.request("GET", f"/v1/appStoreVersions/{v_id}").get("data", {})
            state = cur.get("attributes", {}).get("appStoreState")
            if state in EDITABLE_STATES:
                return _update_version_metadata(client, cur, version_str), has_prior_live_version, None
            if time.time() >= deadline:
                raise AscApiError(f"Version {v_id} did not return to an editable state after canceling review (state={state})")
            time.sleep(poll_interval)

    blocking = next(
        (v for v in versions if v.get("attributes", {}).get("appStoreState") in BLOCKING_REVIEW_STATES),
        None,
    )
    if blocking is not None:
        b_attrs = blocking.get("attributes", {})
        warning = (
            f"::warning::New build was uploaded and processed (VALID), but existing version "
            f"{b_attrs.get('versionString')} is currently {b_attrs.get('appStoreState')} and cannot be superseded automatically."
        )
        return None, has_prior_live_version, warning

    print(f"Creating new App Store version {version_str} (AFTER_APPROVAL)...")
    created = client.request(
        "POST",
        "/v1/appStoreVersions",
        {
            "data": {
                "type": "appStoreVersions",
                "attributes": {
                    "platform": "IOS",
                    "versionString": version_str,
                    "releaseType": "AFTER_APPROVAL",
                },
                "relationships": {
                    "app": {"data": {"type": "apps", "id": app_id}},
                },
            }
        },
    )
    return created["data"], has_prior_live_version, None


def attach_build(client: AscClient, version_id: str, build_id: str) -> None:
    """Attach a processed VALID build to the App Store version."""
    client.request(
        "PATCH",
        f"/v1/appStoreVersions/{version_id}/relationships/build",
        {"data": {"type": "builds", "id": build_id}},
    )
    print(f"Attached build {build_id} to App Store version {version_id}.")


def update_whats_new(
    client: AscClient,
    version_id: str,
    whats_new: str | None,
    has_prior_live_version: bool,
) -> list[dict[str, Any]]:
    """Fetch version localizations and update whatsNew when a prior live version exists."""
    locs = client.request("GET", f"/v1/appStoreVersions/{version_id}/appStoreVersionLocalizations").get("data", [])
    if not has_prior_live_version:
        print("Initial release detected (no prior live version); skipping whatsNew update.")
        return locs
    text = (whats_new or "").strip()
    if not text:
        return locs
    truncated = text[:4000]
    for loc in locs:
        loc_id = loc["id"]
        locale = loc.get("attributes", {}).get("locale", loc_id)
        client.request(
            "PATCH",
            f"/v1/appStoreVersionLocalizations/{loc_id}",
            {"data": {"type": "appStoreVersionLocalizations", "id": loc_id, "attributes": {"whatsNew": truncated}}},
        )
        print(f"Updated whatsNew for locale {locale}.")
    return locs


def _md5_hex(path: Path) -> str:
    h = hashlib.md5()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def sync_screenshots(
    client: AscClient,
    localizations: list[dict[str, Any]],
    screenshots_dir: Path,
    poll_interval: float = 3.0,
    poll_timeout: float = 180.0,
) -> None:
    """Upload iphone_*.png and ipad_*.png to App Store Connect if checksums differ."""
    if not screenshots_dir.is_dir():
        print(f"Screenshots directory {screenshots_dir} does not exist; skipping screenshot sync.")
        return

    grouped: dict[str, list[Path]] = {
        "APP_IPHONE_67": sorted(screenshots_dir.glob("iphone_*.png")),
        "APP_IPAD_PRO_3GEN_129": sorted(screenshots_dir.glob("ipad_*.png")),
    }
    grouped = {k: v for k, v in grouped.items() if v}
    if not grouped:
        print(f"No iphone_*.png or ipad_*.png files found in {screenshots_dir}; skipping screenshot sync.")
        return

    for loc in localizations:
        loc_id = loc["id"]
        locale = loc.get("attributes", {}).get("locale", loc_id)
        sets = client.request("GET", f"/v1/appStoreVersionLocalizations/{loc_id}/appScreenshotSets").get("data", [])
        sets_by_type = {s.get("attributes", {}).get("screenshotDisplayType"): s for s in sets}

        for display_type, files in grouped.items():
            ss_set = sets_by_type.get(display_type)
            if ss_set is None:
                ss_set = client.request(
                    "POST",
                    "/v1/appScreenshotSets",
                    {
                        "data": {
                            "type": "appScreenshotSets",
                            "attributes": {"screenshotDisplayType": display_type},
                            "relationships": {
                                "appStoreVersionLocalization": {
                                    "data": {"type": "appStoreVersionLocalizations", "id": loc_id}
                                }
                            },
                        }
                    },
                )["data"]

            set_id = ss_set["id"]
            existing = client.request("GET", f"/v1/appScreenshotSets/{set_id}/appScreenshots").get("data", [])
            local_md5s = [_md5_hex(p) for p in files]
            existing_complete = [
                s.get("attributes", {}).get("sourceFileChecksum")
                for s in existing
                if s.get("attributes", {}).get("assetDeliveryState", {}).get("state") == "COMPLETE"
            ]
            if len(existing_complete) == len(existing) and existing_complete == local_md5s:
                print(f"[{locale}] {display_type}: screenshots unchanged ({len(files)} files); skipping.")
                continue

            for old in existing:
                client.request("DELETE", f"/v1/appScreenshots/{old['id']}")

            for file_path, md5_hex in zip(files, local_md5s):
                raw_bytes = file_path.read_bytes()
                reserved = client.request(
                    "POST",
                    "/v1/appScreenshots",
                    {
                        "data": {
                            "type": "appScreenshots",
                            "attributes": {
                                "fileName": file_path.name,
                                "fileSize": len(raw_bytes),
                            },
                            "relationships": {
                                "appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": set_id}}
                            },
                        }
                    },
                )["data"]
                shot_id = reserved["id"]
                for op in reserved.get("attributes", {}).get("uploadOperations", []):
                    offset = int(op.get("offset", 0))
                    length = int(op.get("length", len(raw_bytes)))
                    req_headers = {h["name"]: h["value"] for h in op.get("requestHeaders", [])}
                    client.upload_chunk(op["url"], op.get("method", "PUT"), raw_bytes[offset : offset + length], req_headers)

                client.request(
                    "PATCH",
                    f"/v1/appScreenshots/{shot_id}",
                    {
                        "data": {
                            "type": "appScreenshots",
                            "id": shot_id,
                            "attributes": {"uploaded": True, "sourceFileChecksum": md5_hex},
                        }
                    },
                )

                deadline = time.time() + poll_timeout
                while True:
                    cur = client.request("GET", f"/v1/appScreenshots/{shot_id}")["data"]
                    delivery = cur.get("attributes", {}).get("assetDeliveryState", {})
                    state = delivery.get("state")
                    if state == "COMPLETE":
                        break
                    if state == "FAILED":
                        raise AscApiError(f"Screenshot {file_path.name} processing failed: {delivery.get('errors')}")
                    if time.time() >= deadline:
                        raise AscApiError(f"Timed out waiting for screenshot {file_path.name} to complete")
                    time.sleep(poll_interval)

            print(f"[{locale}] {display_type}: uploaded {len(files)} screenshots.")


def submit_for_review(client: AscClient, app_id: str, version_id: str) -> str:
    """Create or reuse a reviewSubmission, attach version and READY_TO_SUBMIT IAPs, and submit."""
    subs = client.request(
        "GET",
        f"/v1/apps/{app_id}/reviewSubmissions?filter[platform]=IOS&filter[state]=READY_FOR_REVIEW,UNRESOLVED_ISSUES",
    ).get("data", [])
    submission = next((s for s in subs if s.get("attributes", {}).get("state") == "READY_FOR_REVIEW"), None)
    if submission is None:
        submission = client.request(
            "POST",
            "/v1/reviewSubmissions",
            {
                "data": {
                    "type": "reviewSubmissions",
                    "attributes": {"platform": "IOS"},
                    "relationships": {"app": {"data": {"type": "apps", "id": app_id}}},
                }
            },
        )["data"]
    sub_id = submission["id"]

    items = client.request("GET", f"/v1/reviewSubmissions/{sub_id}/items").get("data", [])
    attached_versions: set[str] = set()
    attached_iaps: set[str] = set()
    for item in items:
        rels = item.get("relationships", {})
        v_rel = rels.get("appStoreVersion", {}).get("data")
        if v_rel:
            attached_versions.add(v_rel["id"])
        iap_rel = rels.get("inAppPurchaseV2", {}).get("data")
        if iap_rel:
            attached_iaps.add(iap_rel["id"])

    if version_id not in attached_versions:
        client.request(
            "POST",
            "/v1/reviewSubmissionItems",
            {
                "data": {
                    "type": "reviewSubmissionItems",
                    "relationships": {
                        "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sub_id}},
                        "appStoreVersion": {"data": {"type": "appStoreVersions", "id": version_id}},
                    },
                }
            },
        )

    try:
        iaps = client.request("GET", f"/v1/apps/{app_id}/inAppPurchasesV2?filter[state]=READY_TO_SUBMIT").get("data", [])
        for iap in iaps:
            iap_id = iap["id"]
            if iap_id in attached_iaps:
                continue
            try:
                client.request(
                    "POST",
                    "/v1/reviewSubmissionItems",
                    {
                        "data": {
                            "type": "reviewSubmissionItems",
                            "relationships": {
                                "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sub_id}},
                                "inAppPurchaseV2": {"data": {"type": "inAppPurchasesV2", "id": iap_id}},
                            },
                        }
                    },
                )
                print(f"Attached READY_TO_SUBMIT IAP {iap_id} to review submission {sub_id}.")
            except AscApiError as exc:
                print(f"::warning::Could not attach IAP {iap_id} to review submission {sub_id}: {exc}")
    except AscApiError as exc:
        print(f"::warning::Could not query READY_TO_SUBMIT IAPs: {exc}")

    client.request(
        "PATCH",
        f"/v1/reviewSubmissions/{sub_id}",
        {"data": {"type": "reviewSubmissions", "id": sub_id, "attributes": {"submitted": True}}},
    )
    print(f"Submitted reviewSubmission {sub_id} for App Review.")
    return sub_id


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Submit Oxtopus iOS build to App Store production.")
    parser.add_argument("--app-id", default=DEFAULT_APP_ID, help="App Store Connect App ID")
    parser.add_argument("--version", help="Marketing version string (e.g. 1.0.94)")
    parser.add_argument("--build-number", help="CFBundleVersion build number (e.g. 94)")
    parser.add_argument("--whats-new-file", help="Path to release notes text file")
    parser.add_argument("--screenshots-dir", help="Directory containing iphone_*.png / ipad_*.png")
    parser.add_argument("--submit", dest="submit", action="store_true", default=True, help="Submit for App Review (default)")
    parser.add_argument("--no-submit", dest="submit", action="store_false", help="Prepare version without submitting")
    parser.add_argument(
        "--screenshots-only",
        action="store_true",
        help="Only sync screenshots to the current editable App Store version if one exists",
    )
    parser.add_argument("--key-id", default=os.environ.get("APP_STORE_CONNECT_API_KEY_ID"), help="ASC API Key ID")
    parser.add_argument("--issuer-id", default=os.environ.get("APP_STORE_CONNECT_ISSUER_ID"), help="ASC Issuer ID")
    parser.add_argument("--key-path", help="Path to AuthKey_<key_id>.p8")
    args = parser.parse_args(argv)

    if not args.screenshots_only and (not args.version or not args.build_number):
        parser.error("--version and --build-number are required unless --screenshots-only is set")
    if not args.key_id or not args.issuer_id:
        parser.error("App Store Connect API Key ID and Issuer ID are required (--key-id / --issuer-id or env vars)")
    if not args.key_path:
        args.key_path = str(Path.home() / ".appstoreconnect" / "private_keys" / f"AuthKey_{args.key_id}.p8")
    return args


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    client = AscClient(key_id=args.key_id, issuer_id=args.issuer_id, key_path=args.key_path)

    if args.screenshots_only:
        resp = client.request("GET", f"/v1/apps/{args.app_id}/appStoreVersions?filter[platform]=IOS&limit=20")
        editable = next(
            (v for v in resp.get("data", []) if v.get("attributes", {}).get("appStoreState") in EDITABLE_STATES),
            None,
        )
        if editable is None:
            print("No editable App Store version open; skipping screenshot sync.")
            return 0
        locs = client.request("GET", f"/v1/appStoreVersions/{editable['id']}/appStoreVersionLocalizations").get("data", [])
        if args.screenshots_dir:
            sync_screenshots(client, locs, Path(args.screenshots_dir))
        return 0

    build = wait_for_build(client, args.app_id, args.build_number)
    version_obj, has_prior_live_version, warning = ensure_editable_version(client, args.app_id, args.version)
    if version_obj is None:
        print(warning)
        return 0

    version_id = version_obj["id"]
    attach_build(client, version_id, build["id"])

    whats_new_text = Path(args.whats_new_file).read_text(encoding="utf-8") if args.whats_new_file else None
    localizations = update_whats_new(client, version_id, whats_new_text, has_prior_live_version)

    if args.screenshots_dir:
        sync_screenshots(client, localizations, Path(args.screenshots_dir))

    if args.submit:
        submit_for_review(client, args.app_id, version_id)
    else:
        print(f"Prepared App Store version {args.version} (id={version_id}) without submitting (--no-submit).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
