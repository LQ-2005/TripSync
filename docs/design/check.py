"""Check the technology selection and architecture against the bilingual requirements baseline."""
from pathlib import Path
import re
from xml.etree import ElementTree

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


def architecture(suffix):
    def read(folder, name):
        return (folder / (name + suffix)).read_text(encoding="utf-8")

    review = read(HERE, "architecture-review")
    decisions = read(HERE, "architecture-decisions")
    arch = read(HERE, "system-architecture")
    refs = [line.split("|")[3:-1] for line in review.splitlines() if line.startswith("| AR-")]
    expected = [f"AR-{i:02}" for i in range(1, 10)]
    require(re.findall(r"^## (AR-\d+) ", decisions, re.M) == expected
            and re.findall(r"^\| (AR-\d+) ", review, re.M) == expected, "Architecture decisions")
    module_rows = re.findall(r"^\| (M\d+) .*", arch, re.M)
    require(module_rows == [f"M{i:02}" for i in range(1, 13)]
            and set(re.findall(r"\bFR-\d+", arch)) == {f"FR-{i:02}" for i in range(1, 16)},
            "Module coverage")
    cases = {r[1].strip(): r[3].strip() for r in (line.split("|") for line in
             read(REQ, "acceptance").splitlines() if line.startswith("| AC-"))}
    requirements = set(re.findall(r"^\| (N?FR-\d+) \|", read(REQ, "SRS"), re.M))
    rules = set(re.findall(r"^### (BR-\d+) ", read(REQ, "business-rules"), re.M))
    models = {f"D{i:02}" for i in range(1, 10)}
    for row in refs:
        br, fr, ac, diagrams = [set(x.strip().split(", ")) for x in row]
        require(br <= rules and fr <= requirements and diagrams <= models
                and all(c in cases and br.intersection(cases[c].split(", ")) for c in ac),
                f"Architecture mapping {row}")
    require(set(re.findall(r"AC-\d+", review)) >= {f"AC-{i}" for i in range(56, 76)},
            "New acceptance coverage")
    files = re.findall(r"\]\(diagrams/([^)]+\.puml)\)", review)
    require(len(files) == 9 and {f"D{n[:2]}" for n in files} == models, "Model list")
    edges = []
    for name in files:
        path = HERE / "diagrams" / name
        require(name.endswith(".zh-CN.puml") == suffix.startswith(".zh-CN"), name)
        src = path.read_text(encoding="utf-8")
        require(src.startswith("@startuml") and src.strip().endswith("@enduml"), name)
        preview = ElementTree.parse(path.with_suffix(".svg")).getroot()
        require(preview.tag.endswith("svg") and "Syntax Error" not in "".join(preview.itertext())
                and f"D{name[:2]}" in "".join(preview.itertext()), name)
        edges.append([line.split(" : ")[0] for line in src.splitlines()
                      if "->" in line or "<|" in line])
    return refs, edges


require(architecture(".md") == architecture(".zh-CN.md"), "Architecture pairs disagree")
print("PASS AR-01 to AR-09, valid references and AC-56 to AC-75 coverage")
print("PASS M01 to M12 cover all 15 required features")
print("PASS 9 PlantUML pairs with matching edges and 18 readable SVG previews")
