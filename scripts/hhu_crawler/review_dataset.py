#!/usr/bin/env python3
"""Publish explicitly reviewed crawler output as source-grounded Markdown."""

import argparse
import csv
import json
import os
import sys
from datetime import datetime
from pathlib import Path

if os.name == "nt":
    sys.stdout.reconfigure(encoding="utf-8")


def quoted(value: str) -> str:
    return json.dumps(value or "", ensure_ascii=False)


def main() -> None:
    parser = argparse.ArgumentParser(description="发布人工审核通过的官网 Markdown")
    parser.add_argument("--source-list", default="knowledge-base/hhu-official/source-list.csv")
    parser.add_argument("--reviewed-ids", default="knowledge-base/hhu-official/reviewed-ids.txt")
    parser.add_argument("--generated-dir", default="knowledge-base/hhu-official/generated")
    parser.add_argument("--output-dir", default="knowledge-base/hhu-official/reviewed")
    parser.add_argument("--apply-status", action="store_true")
    args = parser.parse_args()

    source_path = Path(args.source_list)
    with source_path.open("r", encoding="utf-8-sig", newline="") as handle:
        reader = csv.DictReader(handle)
        fieldnames = reader.fieldnames or []
        rows = list(reader)

    reviewed_ids = {
        line.strip()
        for line in Path(args.reviewed_ids).read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    }
    by_id = {row["id"].strip(): row for row in rows}
    missing_ids = sorted(reviewed_ids - set(by_id))
    if missing_ids:
        raise ValueError(f"审核清单存在未知 ID: {missing_ids}")

    input_dir = Path(args.generated_dir)
    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    published = 0

    for page_id in sorted(reviewed_ids):
        source_file = input_dir / f"{page_id}.md"
        if not source_file.exists():
            raise FileNotFoundError(f"缺少清洗结果: {source_file}")
        content = source_file.read_text(encoding="utf-8").strip()
        if len(content) < 200 or "\ufffd" in content:
            raise ValueError(f"{page_id} 未通过正文质量校验")

        row = by_id[page_id]
        frontmatter = [
            "---",
            f"source_id: {quoted(page_id)}",
            f"title: {quoted(row.get('title', ''))}",
            f"source_url: {quoted(row.get('url', ''))}",
            f"source_site: {quoted(row.get('source_site', ''))}",
            f"category: {quoted(row.get('category', ''))}",
            f"review_status: {quoted('APPROVED')}",
            f"validity_status: {quoted('VALID')}",
            f"reviewed_at: {quoted(datetime.now().strftime('%Y-%m-%d'))}",
            "---",
            "",
        ]
        (output_dir / f"{page_id}.md").write_text(
            "\n".join(frontmatter) + content + "\n", encoding="utf-8"
        )
        published += 1

    if args.apply_status:
        for row in rows:
            row["review_status"] = "APPROVED" if row["id"].strip() in reviewed_ids else "PENDING"
        with source_path.open("w", encoding="utf-8-sig", newline="") as handle:
            writer = csv.DictWriter(handle, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(rows)

    print(f"已发布 {published} 篇人工审核 Markdown")


if __name__ == "__main__":
    main()
