"""Resolve the shared CI installer range from published releases and completed uploads."""
import json
import os
import re
import subprocess
from itertools import count

OFFICIAL = re.compile(r"(?:v\.?)?((\d+)\.(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-(alpha|beta|rc)\.(\d+))?)")
UPLOAD = "Upload verified installer "


def release_key(tag):
    match = OFFICIAL.fullmatch(tag)
    if not match:
        raise ValueError(f"Unsupported published PinDB version: {tag}")
    _, major, minor, patch, hotfix, stage, sequence = match.groups()
    return (int(major), int(minor), int(patch or 0), int(hotfix or 0),
            ("alpha", "beta", "rc", None).index(stage), int(sequence or 0))


def latest_release(releases):
    published = [r for r in releases if r["published_at"] and not r["draft"]
                 and ".test." not in r["tag_name"]]
    if not published:
        raise ValueError("Cannot determine the published installer baseline")
    return max(published, key=lambda r: release_key(r["tag_name"]))


def test_range(tag, plan):
    # Read the immutable tag's plan, not a potentially stale or forward-looking PR.
    rows = [line for line in plan.splitlines() if line and not line.startswith("#")]
    if not rows or any(not re.fullmatch(r"[0-9a-z.-]+(?:\|[1-9]\d*){3}", row) for row in rows):
        raise ValueError("Invalid published installer plan")
    version, first, start, slots = rows[-1].split("|")
    if version != OFFICIAL.fullmatch(tag)[1]:
        raise ValueError("Release tag does not match its installer plan")
    # Build a temporary next target for the upgrade smoke tests. This does not
    # select the next real release, which can switch channels or skip versions.
    major, minor, patch, hotfix, stage, sequence = release_key(tag)
    if stage < 3:
        target = version.rsplit(".", 1)[0] + "." + str(sequence + 1)
        prefix = version + ".test."
    else:
        # A stable version sorts above every prerelease of its own number.
        target = (f"{major}.{minor}.{patch}.{hotfix + 1}" if hotfix < 99
                  else f"{major}.{minor}.{patch + 1}")
        prefix = target + "-alpha.0.test."
    counter = int(start) + int(slots) + 1
    rows.append(f"{target}|{int(first) + 1}|{counter}|999")
    return ";".join(rows), prefix


def api(path, *args):
    return subprocess.check_output(
        ["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}", *args], text=True)


def pages(path, field=None):
    for page in count(1):
        result = json.loads(api(f"{path}{'&' if '?' in path else '?'}per_page=100&page={page}"))
        items = result[field] if field else result
        yield from items
        if len(items) < 100:
            return


def previous_test(prefix, published_at):
    # A single successful platform upload consumes the number, even if its
    # sibling failed. Job step names survive expiry of the installer ZIPs.
    pattern = re.compile(re.escape(prefix) + r"([1-9]\d*)")
    highest = 0
    since = published_at
    for artifact in pages("actions/artifacts", "artifacts"):
        match = re.fullmatch(r"pindb-test-(.+)-(?:windows-x64|macos-arm64)-[0-9a-f]+-attempt-\d+",
                             artifact["name"])
        if match and (slot := pattern.fullmatch(match[1])):
            highest = max(highest, int(slot[1]))
            since = max(since, artifact["created_at"])

    workflow = json.loads(api(f"actions/runs/{os.environ['GITHUB_RUN_ID']}"))["workflow_id"]
    runs = pages(f"actions/workflows/{workflow}/runs", "workflow_runs")
    for run in sorted(runs, key=lambda item: item["updated_at"], reverse=True):
        if run["updated_at"] < since or run["status"] == "queued":
            continue
        if str(run["id"]) == os.environ["GITHUB_RUN_ID"] and run["run_attempt"] == 1:
            continue
        for job in pages(f"actions/runs/{run['id']}/jobs?filter=all", "jobs"):
            for step in job.get("steps", []):
                if step["conclusion"] == "success" and step["name"].startswith(UPLOAD):
                    slot = pattern.fullmatch(step["name"][len(UPLOAD):])
                    if slot:
                        highest = max(highest, int(slot[1]))
                        since = max(since, step["completed_at"])
    return highest


def main():
    release = latest_release(pages("releases"))
    tag = release["tag_name"]
    plan = api(f"contents/packaging/native-version-plan.txt?ref={tag}",
               "-H", "Accept: application/vnd.github.raw+json")
    rows, prefix = test_range(tag, plan)
    last = previous_test(prefix, release["published_at"])
    print(f"Published {tag}, previous test {last}, allocating {prefix}{last + 1}")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        print(f"plan={rows}", file=output)
        print(f"sequence={last + 1}", file=output)


if __name__ == "__main__":
    main()
