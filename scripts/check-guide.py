#!/usr/bin/env python3
"""Checks the user guide in docs/guide/.

1. Every image and relative link in a guide page points at a file that exists.
2. Every PNG in docs/guide/img/ is used by some page (no stale screenshots).
3. Worked examples match the spec: after a `<!-- example: ID -->` comment, each
   cell in the table's last column must appear in that spec test row, so a
   page can't quote a number the tests don't check.

Run from the repository root: python3 scripts/check-guide.py
Exits 1 and lists the problems if any check fails.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GUIDE = ROOT / "docs" / "guide"
SPECS = [ROOT / "docs" / "specs" / "labtools-module-specs.md",
         ROOT / "docs" / "specs" / "cell-aliquot-app-build-spec.md"]

SUPERSCRIPT = str.maketrans("⁰¹²³⁴⁵⁶⁷⁸⁹⁻", "0123456789-")


def normalise(text: str) -> str:
    """Compare values loosely on presentation, strictly on digits and units."""
    t = text.replace("**", "").replace("`", "").strip().strip('"“”')
    # 5.00 × 10⁴ or 5.00×10^4 → 5.00e4
    t = re.sub(r"\s*×\s*10\^?([⁰¹²³⁴⁵⁶⁷⁸⁹⁻0-9-]+)",
               lambda m: "e" + m.group(1).translate(SUPERSCRIPT), t)
    t = t.replace(" ", " ")
    # Display precision may differ from the spec's (1.000 g vs 1.00 g): drop
    # trailing decimal zeros on both sides before comparing.
    t = re.sub(r"(\d)\.(\d*?)0+(?!\d)", lambda m: m.group(1) + ("." + m.group(2) if m.group(2) else ""), t)
    return re.sub(r"\s+", "", t)


def spec_rows() -> dict:
    """Test-table rows by ID: 'C1', 'W6', and the aliquot spec's '1'..'10'."""
    rows = {}
    for spec in SPECS:
        for line in spec.read_text(encoding="utf-8").splitlines():
            m = re.match(r"^\|\s*([A-Z]{0,2}\d+)\s*\|(.*)$", line)
            if m:
                rows.setdefault(m.group(1), line)
    return rows


def example_tables(text: str):
    """Yields (id, [last-column cells]) for each `<!-- example: ID -->` block."""
    lines = text.splitlines()
    for i, line in enumerate(lines):
        m = re.search(r"<!--\s*example:\s*([^>]+?)\s*-->", line)
        if not m:
            continue
        ids = [re.sub(r"^(aliquot-|#)", "", x.strip()) for x in m.group(1).split(",")]
        cells, in_table = [], False
        for row in lines[i + 1:]:
            if row.startswith("|"):
                in_table = True
                parts = [p.strip() for p in row.strip().strip("|").split("|")]
                if parts and not set("".join(parts)) <= set("-: "):
                    cells.append(parts[-1])
            elif in_table or row.startswith("#"):
                break
        yield ids, cells[1:]  # drop the header row


def main() -> int:
    problems = []
    pages = sorted(GUIDE.rglob("*.md"))
    rows = spec_rows()
    used_images = set()

    for page in pages:
        rel = page.relative_to(ROOT)
        # Templates and examples in code blocks or inline code aren't checked.
        text = re.sub(r"```.*?```", "", page.read_text(encoding="utf-8"), flags=re.S)
        text = re.sub(r"`[^`\n]*`", "", text)
        for target in re.findall(r"!?\[[^\]]*\]\(([^)\s]+)[^)]*\)", text):
            if re.match(r"^[a-z]+:|^#|^mailto:", target):
                continue
            path = (page.parent / target.split("#")[0]).resolve()
            if not path.exists():
                problems.append(f"{rel}: broken link {target}")
            elif path.suffix == ".png":
                used_images.add(path)
        for ids, cells in example_tables(text):
            missing = [i for i in ids if i not in rows]
            if missing:
                problems.append(f"{rel}: no spec test row {', '.join(missing)}")
                continue
            if not cells:
                problems.append(f"{rel}: example {', '.join(ids)} has no results table")
            spec_text = normalise(" ".join(rows[i] for i in ids))
            spec_numbers = set(re.findall(r"\d+(?:\.\d+)?(?:e-?\d+)?", spec_text))
            for cell in cells:
                # Exact text, or failing that every number in the cell is in
                # the row (the spec sometimes leaves units off: "lysate 10.000").
                cell_numbers = re.findall(r"\d+(?:\.\d+)?(?:e-?\d+)?", normalise(cell))
                if normalise(cell) not in spec_text and not (
                        cell_numbers and all(n in spec_numbers for n in cell_numbers)):
                    problems.append(f"{rel}: example {', '.join(ids)}: \"{cell}\" is not in the spec row")

    for png in sorted((GUIDE / "img").rglob("*.png")):
        if png.resolve() not in used_images:
            problems.append(f"{png.relative_to(ROOT)}: not used by any page")

    if problems:
        print(f"User guide: {len(problems)} problem(s)")
        for p in problems:
            print("  " + p)
        return 1
    print(f"User guide OK: {len(pages)} pages, {len(used_images)} screenshots.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
