import json
import os
import unittest
from unittest.mock import patch

import ci_installer as ci


class InstallerVersions(unittest.TestCase):
    def test_selects_highest_published_version_across_channels(self):
        tags = ["0.5.0-beta.9", "v.0.5.0-beta.10", "v0.5.0-rc.1", "0.5.0", "0.5.0.1"]
        releases = [{"tag_name": "0.6.0-beta.1", "draft": True, "published_at": None},
                    {"tag_name": "0.6.0-beta.1.test.1", "draft": False, "published_at": "2026"}]
        with self.assertRaises(ValueError):
            ci.latest_release(releases)
        for tag in tags:
            releases.insert(0, {"tag_name": tag, "draft": False, "published_at": "2026"})
            self.assertEqual(tag, ci.latest_release(releases)["tag_name"])

    def test_first_test_after_publication(self):
        for tag, prefix in [
            ("0.5.0-beta.6", "0.5.0-beta.6.test."),
            ("0.5.0-rc.2", "0.5.0-rc.2.test."),
            ("0.5.0", "0.5.0.1-alpha.0.test."),
            ("0.5.0.1", "0.5.0.2-alpha.0.test."),
            ("0.5.0.99", "0.5.1-alpha.0.test."),
        ]:
            rows, actual = ci.test_range("v" + tag, f"# plan\n{tag}|17|21001|999\n")
            self.assertEqual(prefix, actual)
            self.assertTrue(rows.endswith("|22001|999"))
        with self.assertRaises(ValueError):
            ci.test_range("0.5.0-beta.6", "0.5.0-beta.5|1|20001|999")

    @patch.dict(os.environ, GITHUB_RUN_ID="123")
    def test_counts_successful_uploads_on_either_platform_even_after_expiry(self):
        prefix = "0.5.0-beta.6.test."
        artifacts = [
            {"name": f"pindb-test-{app}-{platform}-abc-attempt-1", "created_at": "2026-02"}
            for app, platform in [("0.5.0-beta.5.test.123", "windows-x64"),
                                  (prefix + "10", "macos-arm64"), (prefix + "9", "windows-x64")]
        ]
        run = {"id": 123, "run_attempt": 2, "updated_at": "2026-03", "status": "in_progress"}
        jobs = [{"steps": [{"name": ci.UPLOAD + prefix + str(n), "conclusion": status,
                            "completed_at": "2026-03"} for n, status in [(11, "success"), (12, "failure")]]}]
        with patch.object(ci, "api", return_value='{"workflow_id": 1}'), \
                patch.object(ci, "pages", side_effect=[artifacts, [], [], [run], jobs, [], []]):
            self.assertEqual(10, ci.previous_test(prefix, "2026-01"))
            self.assertEqual(11, ci.previous_test(prefix, "2026-01"))
            self.assertEqual(0, ci.previous_test(prefix, "2026-01"))

    def test_reads_all_pages_and_propagates_api_errors(self):
        with patch.object(ci, "api", side_effect=[json.dumps([1] * 100), "[2]", RuntimeError()]):
            self.assertEqual(2, list(ci.pages("releases"))[-1])
            with self.assertRaises(RuntimeError):
                ci.latest_release(ci.pages("releases"))
