"""Structural review of 2.3–2.9. No application or provider calls."""
import json
import re
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parent


def read(name):
    return (ROOT / name).read_text(encoding="utf-8")


def require(ok, label):
    if not ok:
        raise ValueError(label)


def rows(text):
    return [[v.strip() for v in row.split("|")[1:-1]]
            for row in text.splitlines() if row.startswith("| M") and row[3:5].isdigit()]


case_ids = {f"AC-{n:02}" for n in range(1, 76)}
sql = read("schema.sql")
tables = set(re.findall(r"CREATE TABLE (\w+)", sql))
require(len(tables) == 25 and set(re.findall(r"REFERENCES (\w+)", sql)) <= tables, "SQL references")
print("PASS 25 SQL table declarations and foreign key targets")

spec = json.loads(read("openapi.json"))
schemas = spec["components"]["schemas"]
require(len(schemas) == 67 and set(re.findall(r'#/components/schemas/(\w+)', read("openapi.json"))) <= set(schemas),
        "Schema references")
operations = {}
for path, methods in spec["paths"].items():
    for method, item in methods.items():
        op = item["operationId"]
        require(op not in operations, op)
        params = item["parameters"]
        require(set(re.findall(r"{(\w+)}", path)) ==
                {p["name"] for p in params if p["in"] == "path" and p["required"]}, op)
        if method != "get":
            require(any(p["name"] == "X-CSRF-Token" for p in params), op)
        operations[op] = [item["tags"][0], method.upper() + " " + path, item["x-access"]]
require(len(operations) == 82, "Operation count")
print("PASS 82 operation IDs, path parameters, CSRF declarations and 67 schema references")

for suffix in ["", ".zh-CN"]:
    def page(name):
        return read(name + suffix + ".md")

    index = page("detailed-design")
    require(re.findall(r"^\| (Q\d+) ", index, re.M) == [f"Q{n}" for n in range(1, 7)], "Review")
    assignments = [r for r in rows(page("components")) if len(r) == 3 and "AC-" in r[2]]
    cases = [case for row in assignments for case in row[2].split(", ")]
    require(len(assignments) == 12 and len(cases) == 75 and set(cases) == case_ids, "Case assignment")
    require(set(re.findall(r"^\| (\w+) \| M\d\d ", page("database"), re.M)) == tables, "Table index")
    catalogue = rows(page("api"))
    require(len(catalogue) == len(operations), "API rows")
    for module, route, op, policy, req, result in catalogue:
        require(operations[op] == [module, route.strip(chr(96)).replace("@", "/trips/{trip}"),
                                   policy.split()[0]], op)
    for sample in re.findall(r"~~~json\n(.*?)\n~~~", page("api"), re.S):
        json.loads(sample)
print("PASS Both catalogues, JSON examples, Q1–Q6 and one assignment per required case")

for n in range(10, 17):
    pair = sorted((ROOT / "diagrams").glob(f"{n}-*.puml"))
    require(len(pair) == 2 and ".zh-CN." in pair[1].name, str(n))
    for path in pair:
        svg = ElementTree.parse(path.with_suffix(".svg")).getroot()
        require(f"D{n}" in "".join(svg.itertext()) and "Syntax Error" not in "".join(svg.itertext()), str(path))
        if 11 <= n <= 14:
            entities = set(re.findall(r"^entity .* as (\w+) \{", path.read_text(encoding="utf-8"), re.M))
            require(entities and entities <= tables, str(path))
print("PASS D10 through D16 have paired PlantUML sources, readable SVG previews and known ER entities")

for suffix in ["", ".zh-CN"]:
    review = read("design-review" + suffix + ".md")
    rules = read("../requirements/business-rules" + suffix + ".md")
    cases = read("../requirements/acceptance" + suffix + ".md")
    links = re.findall(r"^\| (Q\d+) \| (N?FR-\d+) \| (BR-\d+) \| (AC-\d+) \|", review, re.M)
    require([q for q, *_ in links] == [f"Q{i}" for i in range(1, 7)], "Sign-off rows")
    for q, feature, rule, case in links:
        section = rules.split("### " + rule + " ", 1)[1].split("\n### ", 1)[0]
        match = next(row for row in cases.splitlines() if row.startswith("| " + case + " |"))
        require(q in section and q in match and rule in match.split("|")[3]
                and feature == match.split("|")[2].strip(), q)
print("PASS Q1 to Q6 linked to the correct rule and case in both languages")
