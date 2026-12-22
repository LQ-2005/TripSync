"""Check the technology selection against the bilingual requirements baseline."""
from pathlib import Path
import re

HERE = Path(__file__).resolve().parent
REQ = HERE.parent / "requirements"


def require(ok, problem):
    if not ok:
        raise SystemExit(problem)


def verify(suffix):
    def read(folder, name):
        return (folder / (name + suffix)).read_text(encoding="utf-8")

    stack = read(HERE, "technology-stack")
    plan = read(HERE, "engineering-highlights")
    reqs = set(re.findall(r"^\| (N?FR-\d+) \|", read(REQ, "SRS"), re.M))
    cases = set(re.findall(r"^\| (AC-\d+) \|", read(REQ, "acceptance"), re.M))
    choices = re.findall(r"^### (TS-\d+) ", stack, re.M)
    require(choices == [f"TS-{i:02}" for i in range(1, 14)], "Technology headings")
    matrix = stack.partition("## 3.")[2].partition("## 4.")[0]
    mapped = []
    for line in matrix.splitlines():
        ids = re.findall(r"N?FR-\d+", line)
        if ids:
            require(re.search(r"TS-\d+", line), f"Missing decision for {ids}")
            mapped.extend(ids)
    require(sorted(mapped) == sorted(reqs) and len(reqs) == 20, "Requirement mapping")
    require(set(re.findall(r"TS-\d+", stack + plan)) <= set(choices), "Unknown decision")

    rows = re.findall(r"^\| (EH-\d+) \| (P\d+) \| [^|]+ \| ([^|]+) \|", plan, re.M)
    expected = [(f"EH-{i:02}", "P0" if i <= 4 else "P1") for i in range(1, 6)]
    require([(i, p) for i, p, _ in rows] == expected, "Highlight priorities")
    require(all(re.search(r"TS-\d+", refs) for _, _, refs in rows), "Highlight mapping")
    sections = re.split(r"^### (EH-\d+) ", plan, flags=re.M)
    require(sections[1::2] == [i for i, _ in expected], "Demonstration headings")
    for (item, priority, _), body in zip(rows, sections[2::2]):
        refs = set(re.findall(r"AC-\d+", body))
        require(refs <= cases and (refs or priority == "P1"), f"{item} case references")

    return (rows, re.findall(r"(?:TS|EH|AC|N?FR)-\d+|https://[^)]+", stack + plan))


require(verify(".md") == verify(".zh-CN.md"), "Language versions disagree")
print("PASS TS-01 to TS-13 and mapping to 15 features and 5 quality requirements")
print("PASS EH-01 to EH-04 P0 and EH-05 P1 with technology and demo references")
print("PASS Core highlight examples reference existing acceptance cases")
print("PASS English and Chinese decision IDs, priorities, case IDs and source URLs agree")
