"""Check bilingual Markdown structure. Meaning still requires human review."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
ERRORS = []


def check(ok, path, reason):
    if not ok:
        ERRORS.append(f"{path.relative_to(ROOT)}: {reason}")


def links(text):
    return re.findall(r"\]\(([^)]+)\)", text)


def structure(text):
    return (
        re.findall(r"^(#+) ", text, re.M),
        [line.count("|") for line in text.splitlines() if line.startswith("|")],
        re.findall(r"(?:N?FR|BR|OPT|AC|REQ|PLAN|IMP|TEST|DEL)-\d+|D\d+|[a-f0-9]{40}", text),
        re.findall(r"\d{2}:\d{2}", text),
    )


def rows(text):
    return [line for line in text.splitlines() if line.startswith("|")]


def review(en, zh):
    a, b = (p.read_text(encoding="utf-8") for p in (en, zh))
    check(structure(a) == structure(b), zh, "heading levels, table shape, IDs or times differ")
    check(bool(re.search(r"[\u4e00-\u9fff]", b.split("**简体中文**")[-1])), zh, "no Chinese body")
    for p, other, text in [(en, zh, a), (zh, en, b)]:
        check(other.name in links(text), p, "missing language switch")
        for url in links(text):
            dest = url.partition("#")[0]
            if not dest or re.match(r"^[a-zA-Z]+:", dest):
                continue
            target = p.parent / dest
            check(target.is_file(), p, f"missing {dest}")
            if dest.endswith(".md") and dest != other.name:
                check(dest.endswith(".zh-CN.md") == (p == zh), p, f"language mismatch for {dest}")
    if en.name == "log.md":
        check(re.findall("“(.*?)”", a) == re.findall("“(.*?)”", b), zh, "original quotations differ")
    if en.name == "scope.md":
        mapping = {"Include": "纳入", "Optional": "可选", "Defer": "暂缓", "Exclude": "排除"}
        states = re.findall(r"^\| FR-\d+ \| [^|]+ \| (Include|Optional|Defer|Exclude)", a, re.M)
        check([mapping[x] for x in states] == re.findall(
            r"^\| FR-\d+ \| [^|]+ \| (纳入|可选|暂缓|排除)", b, re.M), zh, "scope status differs")
    if en.name == "acceptance.md":
        for left, right in zip(rows(a), rows(b)):
            if left.startswith("| AC-"):
                check(left.split("|")[1:4] == right.split("|")[1:4], zh,
                      f"case mapping differs at {left[:10]}")


def main():
    docs = {p for folder in ("docs", "AI4SE") for p in (ROOT / folder).rglob("*.md")}
    english = {p.with_name(p.name.replace(".zh-CN.md", ".md")) for p in docs}
    for en in sorted(english):
        zh = en.with_suffix(".zh-CN.md")
        if en in docs and zh in docs:
            review(en, zh)
        else:
            check(False, en if en not in docs else zh, "missing counterpart")
    if not english:
        raise SystemExit("No document pairs found")
    if ERRORS:
        raise SystemExit("\n".join(ERRORS))
    print(f"PASS {len(english)} bilingual Markdown pairs, links, structure and identifiers")


if __name__ == "__main__":
    main()
