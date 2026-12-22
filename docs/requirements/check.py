"""Check the requirements baseline and example arithmetic, not the application."""
from pathlib import Path
import re
from datetime import datetime

HERE = Path(__file__).resolve().parent


def read(name):
    return (HERE / name).read_text(encoding="utf-8")


def check(ok, label):
    if not ok:
        raise ValueError(label)
    print("PASS", label)


def table(text):
    return [[cell.strip() for cell in line.split("|")[1:-1]]
            for line in text.splitlines() if line.startswith("|")]


def ids(prefix, n):
    return {f"{prefix}-{i:02d}" for i in range(1, n + 1)}


scope, srs, cases, rules, review = map(read, (
    "scope.md", "SRS.md", "acceptance.md", "business-rules.md", "review.md"))
features = [r for r in table(scope) if r[0].startswith("FR-")]
included = ids("FR", 15)
quality = ids("NFR", 5)
expected = {f: "Include" for f in included}
expected.update({"FR-16": "Optional", "FR-17": "Exclude", "FR-18": "Exclude"})
check(len(features) == 18 and {r[0]: r[2] for r in features} == expected,
      "18 scope entries, 15 required, PDF optional, finance excluded")
stories = [r[0] for r in table(srs) if re.fullmatch(r"N?FR-\d+", r[0])]
check(len(stories) == 20 and set(stories) == included | quality, "15 features and 5 quality requirements")
br = re.findall(r"^### (BR-\d+) ", rules, re.M)
check(len(br) == 25 and set(br) == ids("BR", 25), "25 unique business decisions")
tests = [r for r in table(cases) if r[0].startswith("AC-")]
check(len(tests) == 75 and {r[0] for r in tests} == ids("AC", 75)
      and all(len(r) == 5 and all(r) for r in tests), "75 distinct complete acceptance cases")
check({r[1] for r in tests} == set(stories) and "OPT-01" in cases and "FR-16" in cases,
      "Required cases cover exactly the required features and quality targets")
matrix = [r for r in table(review) if r[0].startswith("BR-")]
check(len(matrix) == 25 and {r[0] for r in matrix} == set(br)
      and {b for t in tests for b in t[2].split(", ")} == set(br), "Every decision has acceptance coverage")
for b, title, req, refs in matrix:
    related = [r for r in tests if b in r[2].split(", ")]
    links = {r[0] for r in related}
    if b == "BR-25":
        links.add("OPT-01")
    by_scope = {r[0] for r in features if b in r[3].split(", ")}
    if links != set(refs.split(", ")) or set(req.split(", ")) != by_scope | {r[1] for r in related}:
        raise ValueError(f"Traceability mismatch for {b}")
check(True, "Both directions of the rule, feature and case index agree")


def windows(calendars, duration):
    replies = [c for c in calendars if c is not None]
    if not replies:
        return []
    result = []
    for start in range(len(replies[0]) - duration + 1):
        chunks = [c[start:start + duration] for c in replies]
        red = sum("R" in c for c in chunks)
        yellow = sum("R" not in c and "Y" in c for c in chunks)
        green = len(replies) - red - yellow
        grade = ("Unavailable" if red == len(replies) else "Partial" if red else
                 "Flexible" if yellow else "Perfect")
        score = (100 * green + 50 * yellow) / len(replies)
        result.append((start + 1, start + duration, green, yellow, red, score, grade))
    order = ["Perfect", "Flexible", "Partial", "Unavailable"]
    return sorted(result, key=lambda r: (order.index(r[-1]), -r[-2], r[0]))


calendars = re.findall(r"\x60\w+ ([GYR]{7})\x60", cases)
sample = [[f"{a}–{b}", str(g), str(y), str(r), f"{score:g}", grade]
          for a, b, g, y, r, score, grade in windows(calendars, 3)]
check(len(calendars) == 5 and len(sample) == 5 and sample == [r for r in table(cases)
      if re.fullmatch(r"\d+–\d+", r[0])], "Five ranked date windows agree with the published example")
check(windows([None], 1) == [] and windows(["G", None], 1)[0][-2] == 100
      and windows(["G", "R", None], 1)[0][-2] == 50, "Missing responses have no weight")
check(windows(["YRG", "GGR"], 3)[0][-1] == "Unavailable"
      and windows(["GGY", "GGG"], 3)[0][-1] == "Flexible", "Whole-window availability and exclusions")
check(windows(["GG", "YG", "YG", "YR"], 1)[0][-1] == "Flexible"
      and windows(["GGGG"], 3)[0][0] == 1, "Grade first, earliest start breaks ties")


def ballot(yes, neutral, against, members):
    cast = yes + neutral + against
    score = (100 * yes + 50 * neutral) / cast if cast else None
    grade = ("Waiting" if 2 * cast < members else "High" if score >= 80 else
             "Recommended" if score >= 60 else "Discuss" if score >= 40 else "Low")
    return score, grade


check(ballot(0, 0, 0, 4) == (None, "Waiting")
      and ballot(1, 0, 0, 4) == (100, "Waiting")
      and ballot(1, 1, 0, 4) == (75, "Recommended"), "Zero ballots, withdrawal and 50% turnout")
check([ballot(n, 0, 10-n, 10)[1] for n in (8, 6, 4, 3)] ==
      ["High", "Recommended", "Discuss", "Low"], "Ballot thresholds 80, 60 and 40")


def overlaps(first, second):
    return (first[0] < second[1] and second[0] < first[1]
            and "Accommodation" not in (first[2], second[2]))


museum = (540, 660, "Sightseeing")
check([overlaps(museum, (start, end, "Other")) for start, end in
       [(630, 720), (570, 600), (480, 720), (660, 720), (675, 735), (645, 735)]]
      == [True, True, True, False, False, True], "Overlap and touching endpoints")
early = (1440 + 60, 1440 + 120, "Other")
check(overlaps((1380, 1620, "Transportation"), early)
      and not overlaps((1380, 1620, "Accommodation"), early), "Overnight transport vs accommodation")
check("390 px" not in srs + cases and all(size in srs and size in cases
      for size in ("1366 × 768", "1920 × 1080")), "Desktop acceptance sizes agree")
flight = (datetime.fromisoformat("2027-07-10T15:00+07:00")
          - datetime.fromisoformat("2027-07-10T10:00+09:00"))
check(flight.total_seconds() == 7 * 3600 and "7 hours" in rules
      and "7 hours" in cases, "Tokyo to Bangkok fixture spans seven elapsed hours")
tiers = [next(m for km, m in [(1, 15), (5, 30), (15, 60), (float("inf"), 90)]
              if distance <= km) for distance in (1, 5, 15, 16)]
sequence = ", ".join(map(str, tiers))
check(sequence in rules and sequence in cases, "Fallback tiers agree at 1, 5, 15 and 16 km")
for doc in [*HERE.glob("*.md"), *(HERE.parents[1] / "AI4SE").glob("*.md")]:
    for link in re.findall(r"\]\(([^)]+)\)", doc.read_text(encoding="utf-8")):
        if "://" not in link and not (doc.parent / link.split("#")[0]).is_file():
            raise ValueError(f"Broken link in {doc.name}: {link}")
check(True, "Local document links resolve")
