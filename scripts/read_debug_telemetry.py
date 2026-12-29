#!/usr/bin/env python3
"""Read and summarize Pilsa Coach debug telemetry directly from Firestore."""

import argparse
import collections
import json
import pathlib
import subprocess
import sys
import urllib.error
import urllib.request

DATABASE_ID = "pilsa-debug-db"
COLLECTION_ID = "debug_attempts"


def resolve_project_id() -> str:
    rc_path = pathlib.Path(__file__).resolve().parent.parent / ".firebaserc"
    if rc_path.exists():
        try:
            cfg = json.loads(rc_path.read_text(encoding="utf-8"))
            pid = cfg.get("projects", {}).get("default") or cfg.get("projects", {}).get("production")
            if pid:
                return str(pid).strip()
        except (OSError, ValueError):
            pass
    out = subprocess.check_output(["gcloud", "config", "get", "project", "--quiet"], text=True).strip()
    if not out:
        raise RuntimeError("Could not resolve Google Cloud project ID from .firebaserc or gcloud config.")
    return out


def get_access_token() -> str:
    token = subprocess.check_output(["gcloud", "auth", "print-access-token", "--quiet"], text=True).strip()
    if not token:
        raise RuntimeError("Empty access token returned by gcloud auth print-access-token.")
    return token


def decode_value(val: dict):
    if "stringValue" in val:
        return val["stringValue"]
    if "doubleValue" in val:
        return float(val["doubleValue"])
    if "integerValue" in val:
        return int(val["integerValue"])
    if "booleanValue" in val:
        return bool(val["booleanValue"])
    if "nullValue" in val:
        return None
    if "timestampValue" in val:
        return val["timestampValue"]
    if "arrayValue" in val:
        return [decode_value(v) for v in val["arrayValue"].get("values", [])]
    if "mapValue" in val:
        return {k: decode_value(v) for k, v in val["mapValue"].get("fields", {}).items()}
    return None


def decode_document(doc: dict) -> dict:
    name = doc.get("name", "")
    doc_id = name.rsplit("/", 1)[-1] if "/" in name else name
    fields = {k: decode_value(v) for k, v in doc.get("fields", {}).items()}
    fields["_id"] = doc_id
    fields["_name"] = name
    return fields


def run_query(project_id: str, token: str, limit: int) -> list[dict]:
    url = (
        f"https://firestore.googleapis.com/v1/projects/{project_id}"
        f"/databases/{DATABASE_ID}/documents:runQuery"
    )
    payload = {
        "structuredQuery": {
            "from": [{"collectionId": COLLECTION_ID}],
            "orderBy": [{"field": {"fieldPath": "receivedAtMs"}, "direction": "DESCENDING"}],
            "limit": limit,
        }
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        method="POST",
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            rows = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        body = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"Firestore query failed (HTTP {exc.code}): {body[:400]}") from exc

    docs = []
    for row in rows:
        doc = row.get("document")
        if doc:
            docs.append(decode_document(doc))
    return docs


def delete_document(doc_name: str, token: str) -> None:
    url = f"https://firestore.googleapis.com/v1/{doc_name}"
    req = urllib.request.Request(
        url,
        method="DELETE",
        headers={"Authorization": f"Bearer {token}"},
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        resp.read()


def print_summary(docs: list[dict]) -> None:
    if not docs:
        print("No matching debug attempts found.")
        return

    metrics = [
        ("total", "scoreTotal"),
        ("align", "scoreAlignment"),
        ("size", "scoreSize"),
        ("shape", "scoreSimilarity"),
        ("zone", "scoreZoneBalance"),
        ("tilt", "scoreTilt"),
    ]
    print(f"Total attempts: {len(docs)}")
    avg_parts = []
    for label, key in metrics:
        vals = [float(d[key]) for d in docs if isinstance(d.get(key), (int, float))]
        if vals:
            avg_parts.append(f"{label}={sum(vals) / len(vals):.1f}")
    print("Overall avg: " + ", ".join(avg_parts))

    by_struct = collections.defaultdict(list)
    for d in docs:
        by_struct[str(d.get("structureType", "UNKNOWN"))].append(d)
    print("\nBy structure:")
    for st in sorted(by_struct):
        items = by_struct[st]
        avg_total = sum(float(i.get("scoreTotal", 0)) for i in items) / len(items)
        avg_ink = sum(float(i.get("inkLengthRatio", 0)) for i in items) / len(items)
        print(f"  {st:<12} n={len(items):<3} avgTotal={avg_total:5.1f} avgInkRatio={avg_ink:4.2f}")

    buckets = collections.Counter()
    for d in docs:
        s = float(d.get("scoreTotal", 0))
        if s < 50:
            buckets["0-49"] += 1
        elif s < 70:
            buckets["50-69"] += 1
        elif s < 85:
            buckets["70-84"] += 1
        else:
            buckets["85-100"] += 1
    print("\nScore distribution:")
    for label in ("0-49", "50-69", "70-84", "85-100"):
        print(f"  {label:<7} {buckets[label]}")

    worst = sorted(docs, key=lambda x: float(x.get("scoreTotal", 100)))[:5]
    print("\nWorst 5 attempts:")
    for d in worst:
        print(
            f"  char={d.get('targetChar')} stage={d.get('cellStage')} "
            f"total={float(d.get('scoreTotal', 0)):5.1f} "
            f"weak={d.get('weakMetric')} tip={d.get('tipCode')} "
            f"ink={float(d.get('inkLengthRatio', 0)):4.2f}"
        )


def print_table(docs: list[dict]) -> None:
    if not docs:
        print("No matching debug attempts found.")
        return
    for d in docs:
        smoke_tag = " [SMOKE]" if d.get("smokeTest") else ""
        print(
            f"[{d.get('_id', '')[:8]}]{smoke_tag} "
            f"s={d.get('sessionId')}({d.get('sessionType')}) "
            f"c={d.get('cardIndex')}.{d.get('slotIndex')} "
            f"'{d.get('targetChar')}'({d.get('structureType')}/{d.get('cellStage')}) "
            f"total={float(d.get('scoreTotal', 0)):5.1f} "
            f"[A={float(d.get('scoreAlignment', 0)):4.1f} "
            f"Sz={float(d.get('scoreSize', 0)):4.1f} "
            f"Sh={float(d.get('scoreSimilarity', 0)):4.1f} "
            f"Z={float(d.get('scoreZoneBalance', 0)):4.1f} "
            f"T={float(d.get('scoreTilt', 0)):4.1f}] "
            f"ink={float(d.get('inkLengthRatio', 0)):4.2f} "
            f"weak={d.get('weakMetric')} flag={d.get('invalidFlag')} "
            f"font={d.get('fontId')} dev={d.get('deviceModel')}"
        )


def main() -> int:
    parser = argparse.ArgumentParser(description="Read Pilsa Coach debug telemetry from Firestore.")
    parser.add_argument("--limit", type=int, default=30, help="Max docs fetched from Firestore (default: 30)")
    parser.add_argument("--char", type=str, default=None, help="Filter by targetChar")
    parser.add_argument("--structure", type=str, default=None, help="Filter by structureType")
    parser.add_argument("--session-id", type=int, default=None, help="Filter by sessionId")
    parser.add_argument("--include-smoke", action="store_true", help="Include smokeTest=true docs")
    parser.add_argument("--summary", action="store_true", help="Show aggregated summary stats")
    parser.add_argument("--json", action="store_true", help="Output decoded JSON array")
    parser.add_argument("--parse-polylines", action="store_true", help="With --json, decode polylinesJson into polylines")
    parser.add_argument("--delete-smoke-tests", action="store_true", help="Delete smokeTest=true documents")
    args = parser.parse_args()

    project_id = resolve_project_id()
    token = get_access_token()

    if args.delete_smoke_tests:
        docs = run_query(project_id, token, max(args.limit, 200))
        smoke_docs = [d for d in docs if d.get("smokeTest") is True]
        for d in smoke_docs:
            delete_document(d["_name"], token)
        print(f"Deleted {len(smoke_docs)} smoke-test document(s).")
        return 0

    docs = run_query(project_id, token, max(1, min(args.limit, 500)))
    if not args.include_smoke:
        docs = [d for d in docs if not d.get("smokeTest")]
    if args.char is not None:
        docs = [d for d in docs if d.get("targetChar") == args.char]
    if args.structure is not None:
        docs = [d for d in docs if d.get("structureType") == args.structure]
    if args.session_id is not None:
        docs = [d for d in docs if int(d.get("sessionId", -999)) == args.session_id]

    if args.json:
        out = []
        for d in docs:
            item = {k: v for k, v in d.items() if k != "_name"}
            if args.parse_polylines and isinstance(item.get("polylinesJson"), str):
                try:
                    item["polylines"] = json.loads(item["polylinesJson"])
                except ValueError:
                    item["polylines"] = None
            out.append(item)
        print(json.dumps(out, ensure_ascii=False, indent=2))
    elif args.summary:
        print_summary(docs)
    else:
        print_table(docs)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"Error: {exc}", file=sys.stderr)
        raise SystemExit(1)
