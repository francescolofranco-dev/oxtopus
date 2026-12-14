#!/usr/bin/env python3
"""Unit tests for ios/scripts/app_store_submit.py."""

from __future__ import annotations

import base64
import hashlib
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from typing import Any

SCRIPTS_DIR = Path(__file__).resolve().parent
if str(SCRIPTS_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPTS_DIR))

import app_store_submit as asc  # noqa: E402


class FakeAscClient:
    """In-memory mock of AscClient recording API calls and upload chunks."""

    def __init__(self, handler) -> None:
        self.handler = handler
        self.calls: list[tuple[str, str, Any]] = []
        self.uploads: list[tuple[str, str, bytes, dict[str, str]]] = []

    def request(self, method: str, path_or_url: str, body: dict[str, Any] | None = None) -> dict[str, Any]:
        self.calls.append((method, path_or_url, body))
        return self.handler(method, path_or_url, body)

    def upload_chunk(self, url: str, method: str, chunk: bytes, headers: dict[str, str]) -> None:
        self.uploads.append((url, method, chunk, headers))


def _encode_der_sig(r_bytes: bytes, s_bytes: bytes) -> bytes:
    r_part = b"\x02" + bytes([len(r_bytes)]) + r_bytes
    s_part = b"\x02" + bytes([len(s_bytes)]) + s_bytes
    seq = r_part + s_part
    return b"\x30" + bytes([len(seq)]) + seq


class DerAndJwtTests(unittest.TestCase):
    def test_der_to_raw_rs_standard_leading_zero_and_short(self) -> None:
        # 32-byte r, 33-byte s with leading 0x00
        r32 = bytes(range(1, 33))
        s33 = b"\x00" + bytes(range(33, 65))
        raw = asc.der_to_raw_rs(_encode_der_sig(r32, s33))
        self.assertEqual(len(raw), 64)
        self.assertEqual(raw[:32], r32)
        self.assertEqual(raw[32:], s33[1:])

        # Short integers (< 32 bytes) are left-padded with 0x00
        short_r = b"\x12\x34"
        short_s = b"\xab\xcd\xef"
        raw_short = asc.der_to_raw_rs(_encode_der_sig(short_r, short_s))
        self.assertEqual(len(raw_short), 64)
        self.assertEqual(raw_short[:32], short_r.rjust(32, b"\x00"))
        self.assertEqual(raw_short[32:], short_s.rjust(32, b"\x00"))

    def test_generate_jwt_with_real_p256_key(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            key_path = Path(tmpdir) / "AuthKey_TEST.p8"
            subprocess.run(
                ["openssl", "ecparam", "-name", "prime256v1", "-genkey", "-noout", "-out", str(key_path)],
                check=True,
                capture_output=True,
            )
            token = asc.generate_jwt("KEY123", "ISSUER456", str(key_path), now=1700000000)
            parts = token.split(".")
            self.assertEqual(len(parts), 3)

            def b64dec(s: str) -> bytes:
                pad = "=" * (-len(s) % 4)
                return base64.urlsafe_b64decode(s + pad)

            header = json.loads(b64dec(parts[0]))
            payload = json.loads(b64dec(parts[1]))
            sig = b64dec(parts[2])

            self.assertEqual(header, {"alg": "ES256", "kid": "KEY123", "typ": "JWT"})
            self.assertEqual(
                payload,
                {"iss": "ISSUER456", "iat": 1700000000, "exp": 1700001140, "aud": "appstoreconnect-v1"},
            )
            self.assertEqual(len(sig), 64)


class EnsureEditableVersionTests(unittest.TestCase):
    def test_reuses_prepare_for_submission_and_updates_version(self) -> None:
        def handler(method, path, body):
            if method == "GET" and path.startswith("/v1/apps/APP1/appStoreVersions"):
                return {
                    "data": [
                        {
                            "id": "ver-1",
                            "attributes": {
                                "appStoreState": "PREPARE_FOR_SUBMISSION",
                                "versionString": "1.0.93",
                                "releaseType": "MANUAL",
                            },
                        }
                    ]
                }
            if method == "PATCH" and path == "/v1/appStoreVersions/ver-1":
                return {
                    "data": {
                        "id": "ver-1",
                        "attributes": {
                            "appStoreState": "PREPARE_FOR_SUBMISSION",
                            "versionString": body["data"]["attributes"]["versionString"],
                            "releaseType": body["data"]["attributes"]["releaseType"],
                        },
                    }
                }
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        ver, has_prior, warn = asc.ensure_editable_version(client, "APP1", "1.0.94")
        self.assertIsNone(warn)
        self.assertFalse(has_prior)
        self.assertEqual(ver["id"], "ver-1")
        self.assertEqual(ver["attributes"]["versionString"], "1.0.94")
        self.assertEqual(ver["attributes"]["releaseType"], "AFTER_APPROVAL")

    def test_cancels_waiting_for_review_and_waits_for_editable(self) -> None:
        state_seq = iter(["WAITING_FOR_REVIEW", "DEVELOPER_REJECTED"])

        def handler(method, path, body):
            if method == "GET" and path.startswith("/v1/apps/APP1/appStoreVersions"):
                return {
                    "data": [
                        {
                            "id": "ver-2",
                            "attributes": {"appStoreState": "WAITING_FOR_REVIEW", "versionString": "1.0.93"},
                        },
                        {
                            "id": "ver-live",
                            "attributes": {"appStoreState": "READY_FOR_SALE", "versionString": "1.0.80"},
                        },
                    ]
                }
            if method == "GET" and path.startswith("/v1/apps/APP1/reviewSubmissions"):
                return {"data": [{"id": "sub-old", "attributes": {"state": "WAITING_FOR_REVIEW"}}]}
            if method == "PATCH" and path == "/v1/reviewSubmissions/sub-old":
                self.assertEqual(body["data"]["attributes"], {"canceled": True})
                return {"data": {"id": "sub-old", "attributes": {"state": "CANCELING"}}}
            if method == "GET" and path == "/v1/appStoreVersions/ver-2":
                return {
                    "data": {
                        "id": "ver-2",
                        "attributes": {
                            "appStoreState": next(state_seq),
                            "versionString": "1.0.93",
                            "releaseType": "AFTER_APPROVAL",
                        },
                    }
                }
            if method == "PATCH" and path == "/v1/appStoreVersions/ver-2":
                return {"data": {"id": "ver-2", "attributes": body["data"]["attributes"]}}
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        ver, has_prior, warn = asc.ensure_editable_version(client, "APP1", "1.0.94", poll_interval=0.0, cancel_timeout=5.0)
        self.assertIsNone(warn)
        self.assertTrue(has_prior)
        self.assertEqual(ver["id"], "ver-2")
        self.assertEqual(ver["attributes"]["versionString"], "1.0.94")

    def test_in_review_returns_graceful_warning(self) -> None:
        def handler(method, path, body):
            if method == "GET" and path.startswith("/v1/apps/APP1/appStoreVersions"):
                return {
                    "data": [
                        {
                            "id": "ver-3",
                            "attributes": {"appStoreState": "IN_REVIEW", "versionString": "1.0.93"},
                        }
                    ]
                }
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        ver, has_prior, warn = asc.ensure_editable_version(client, "APP1", "1.0.94")
        self.assertIsNone(ver)
        self.assertFalse(has_prior)
        self.assertIn("IN_REVIEW", warn)

    def test_ready_for_sale_creates_new_version(self) -> None:
        def handler(method, path, body):
            if method == "GET" and path.startswith("/v1/apps/APP1/appStoreVersions"):
                return {
                    "data": [
                        {
                            "id": "ver-live",
                            "attributes": {"appStoreState": "READY_FOR_SALE", "versionString": "1.0.93"},
                        }
                    ]
                }
            if method == "POST" and path == "/v1/appStoreVersions":
                attrs = body["data"]["attributes"]
                self.assertEqual(attrs, {"platform": "IOS", "versionString": "1.0.94", "releaseType": "AFTER_APPROVAL"})
                return {"data": {"id": "ver-94", "attributes": attrs}}
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        ver, has_prior, warn = asc.ensure_editable_version(client, "APP1", "1.0.94")
        self.assertIsNone(warn)
        self.assertTrue(has_prior)
        self.assertEqual(ver["id"], "ver-94")


class WhatsNewTests(unittest.TestCase):
    def test_skips_whats_new_on_initial_release(self) -> None:
        def handler(method, path, body):
            if method == "GET" and path == "/v1/appStoreVersions/ver-1/appStoreVersionLocalizations":
                return {"data": [{"id": "loc-1", "attributes": {"locale": "en-GB"}}]}
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        locs = asc.update_whats_new(client, "ver-1", "First release notes", has_prior_live_version=False)
        self.assertEqual(len(locs), 1)
        self.assertEqual(len(client.calls), 1)

    def test_updates_whats_new_on_subsequent_release(self) -> None:
        def handler(method, path, body):
            if method == "GET" and path == "/v1/appStoreVersions/ver-1/appStoreVersionLocalizations":
                return {"data": [{"id": "loc-1", "attributes": {"locale": "en-GB"}}]}
            if method == "PATCH" and path == "/v1/appStoreVersionLocalizations/loc-1":
                self.assertEqual(len(body["data"]["attributes"]["whatsNew"]), 4000)
                return {"data": {"id": "loc-1"}}
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        asc.update_whats_new(client, "ver-1", "x" * 4500, has_prior_live_version=True)
        self.assertEqual(len(client.calls), 2)


class SyncScreenshotsTests(unittest.TestCase):
    def test_skips_when_md5_checksums_match(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            p1 = Path(tmpdir) / "iphone_01_home.png"
            p1.write_bytes(b"fake-png-1")
            md5_1 = hashlib.md5(b"fake-png-1").hexdigest()

            def handler(method, path, body):
                if method == "GET" and path == "/v1/appStoreVersionLocalizations/loc-1/appScreenshotSets":
                    return {"data": [{"id": "set-1", "attributes": {"screenshotDisplayType": "APP_IPHONE_67"}}]}
                if method == "GET" and path == "/v1/appScreenshotSets/set-1/appScreenshots":
                    return {
                        "data": [
                            {
                                "id": "shot-1",
                                "attributes": {
                                    "sourceFileChecksum": md5_1,
                                    "assetDeliveryState": {"state": "COMPLETE"},
                                },
                            }
                        ]
                    }
                raise AssertionError(f"Unexpected call: {method} {path}")

            client = FakeAscClient(handler)
            asc.sync_screenshots(client, [{"id": "loc-1", "attributes": {"locale": "en-GB"}}], Path(tmpdir))
            self.assertEqual(len(client.uploads), 0)
            self.assertEqual(len(client.calls), 2)

    def test_replaces_and_uploads_when_md5_differs(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            p1 = Path(tmpdir) / "iphone_01_home.png"
            p1.write_bytes(b"new-png-bytes")
            md5_1 = hashlib.md5(b"new-png-bytes").hexdigest()

            def handler(method, path, body):
                if method == "GET" and path == "/v1/appStoreVersionLocalizations/loc-1/appScreenshotSets":
                    return {"data": [{"id": "set-1", "attributes": {"screenshotDisplayType": "APP_IPHONE_67"}}]}
                if method == "GET" and path == "/v1/appScreenshotSets/set-1/appScreenshots":
                    return {
                        "data": [
                            {
                                "id": "old-shot",
                                "attributes": {
                                    "sourceFileChecksum": "00000000000000000000000000000000",
                                    "assetDeliveryState": {"state": "COMPLETE"},
                                },
                            }
                        ]
                    }
                if method == "DELETE" and path == "/v1/appScreenshots/old-shot":
                    return {}
                if method == "POST" and path == "/v1/appScreenshots":
                    return {
                        "data": {
                            "id": "new-shot",
                            "attributes": {
                                "uploadOperations": [
                                    {
                                        "method": "PUT",
                                        "url": "https://upload.example.com/part1",
                                        "offset": 0,
                                        "length": len(b"new-png-bytes"),
                                        "requestHeaders": [{"name": "Content-Type", "value": "image/png"}],
                                    }
                                ]
                            },
                        }
                    }
                if method == "PATCH" and path == "/v1/appScreenshots/new-shot":
                    self.assertEqual(body["data"]["attributes"], {"uploaded": True, "sourceFileChecksum": md5_1})
                    return {"data": {"id": "new-shot"}}
                if method == "GET" and path == "/v1/appScreenshots/new-shot":
                    return {"data": {"id": "new-shot", "attributes": {"assetDeliveryState": {"state": "COMPLETE"}}}}
                raise AssertionError(f"Unexpected call: {method} {path}")

            client = FakeAscClient(handler)
            asc.sync_screenshots(
                client,
                [{"id": "loc-1", "attributes": {"locale": "en-GB"}}],
                Path(tmpdir),
                poll_interval=0.0,
            )
            self.assertEqual(len(client.uploads), 1)
            self.assertEqual(client.uploads[0][2], b"new-png-bytes")
            self.assertEqual(client.uploads[0][3], {"Content-Type": "image/png"})


class SubmitForReviewTests(unittest.TestCase):
    def test_creates_submission_attaches_version_and_iaps_and_submits(self) -> None:
        created_items: list[dict[str, Any]] = []
        submitted_payloads: list[dict[str, Any]] = []

        def handler(method, path, body):
            if method == "GET" and path.startswith("/v1/apps/APP1/reviewSubmissions"):
                return {"data": []}
            if method == "POST" and path == "/v1/reviewSubmissions":
                return {"data": {"id": "sub-1", "attributes": {"state": "READY_FOR_REVIEW"}}}
            if method == "GET" and path == "/v1/reviewSubmissions/sub-1/items":
                return {"data": []}
            if method == "POST" and path == "/v1/reviewSubmissionItems":
                created_items.append(body["data"]["relationships"])
                return {"data": {"id": f"item-{len(created_items)}"}}
            if method == "GET" and path == "/v1/apps/APP1/inAppPurchasesV2?filter[state]=READY_TO_SUBMIT":
                return {"data": [{"id": "iap-1"}, {"id": "iap-2"}]}
            if method == "PATCH" and path == "/v1/reviewSubmissions/sub-1":
                submitted_payloads.append(body)
                return {"data": {"id": "sub-1", "attributes": {"state": "WAITING_FOR_REVIEW"}}}
            raise AssertionError(f"Unexpected call: {method} {path}")

        client = FakeAscClient(handler)
        sub_id = asc.submit_for_review(client, "APP1", "ver-94")
        self.assertEqual(sub_id, "sub-1")
        self.assertEqual(len(created_items), 3)
        self.assertEqual(created_items[0]["appStoreVersion"]["data"]["id"], "ver-94")
        self.assertEqual(created_items[1]["inAppPurchaseV2"]["data"]["id"], "iap-1")
        self.assertEqual(created_items[2]["inAppPurchaseV2"]["data"]["id"], "iap-2")
        self.assertEqual(submitted_payloads[0]["data"]["attributes"], {"submitted": True})


class FormatAscErrorsTests(unittest.TestCase):
    def test_includes_meta_associated_errors(self) -> None:
        raw = json.dumps(
            {
                "errors": [
                    {
                        "status": "409",
                        "code": "STATE_ERROR.ENTITY_STATE_INVALID",
                        "detail": "This resource cannot be reviewed, please check associated errors to see why.",
                        "meta": {
                            "associatedErrors": {
                                "/v1/appStoreVersions/123": [{"code": "ENTITY_ERROR.ATTRIBUTE.REQUIRED", "detail": "Missing copyright"}]
                            }
                        },
                    }
                ]
            }
        ).encode("utf-8")
        msg, _ = asc._format_asc_errors(409, raw)
        self.assertIn("associatedErrors", msg)
        self.assertIn("Missing copyright", msg)


if __name__ == "__main__":
    unittest.main()
