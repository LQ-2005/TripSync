"""Check document coverage and examples only. Run with Python 3.9+."""
from datetime import date, timedelta
from pathlib import Path
import re

HERE = Path(__file__).resolve().parent


def read(name):
    return (HERE / name).read_text(encoding="utf-8")


def check(condition, label):
    if not condition:
        raise ValueError(label)
    print("PASS", label)


scope, srs, cases = map(read, ("scope.md", "SRS.md", "acceptance.md"))
rows = re.findall(r"^\| (FR-\d+) \| [^|]+ \| (Include|Defer|Exclude)", scope, re.M)
numbers = {f"FR-{i:02d}" for i in range(1, 19)}
check(len(rows) == len(numbers) and set(dict(rows)) == numbers, "18 scope entries classified once")
included = {item for item, status in rows if status == "Include"}
features = re.findall(r"^### (FR-\d+) ", srs, re.M)
quality = re.findall(r"^\| (NFR-\d+) ", srs, re.M)
check(len(features) == len(included) == 9 and set(features) == included, "9 included features match SRS stories")
check(len(quality) == len(set(quality)) == 5, "5 distinct quality targets")
tests = re.findall(r"^\| (AC-\d+) \| (N?FR-\d+) \|", cases, re.M)
check(len(tests) == 26 and len(dict(tests)) == 26, "26 distinct acceptance cases")
check(set(dict(tests).values()) == included | set(quality), "Every included requirement has coverage and no case refers to a deferred feature")


def windows(responses, days):
    if None in responses:
        return None
    common = set.intersection(*responses)
    return [(d.day, (d + timedelta(days=days-1)).day) for d in sorted(common)
            if all(d + timedelta(days=i) in common for i in range(days))]


def june(*days):
    return {date(2027, 6, d) for d in days}


a, b, c = june(1, 2, 3, 4, 5), june(2, 3, 4, 5, 6), june(1, 2, 3, 4, 5, 6)
check(windows([a, b, c], 3) == [(2, 4), (3, 5)], "AC-07 two eligible windows")
check(windows([a, b, None], 3) is None and windows([a, b, set()], 3) == [], "AC-08 pending vs no availability")
check(windows([a, june(3, 4, 5, 6), c], 3) == [(3, 5)], "AC-09 changed response")
check(windows([june(1, 3, 5)] * 3, 3) == [] and windows([june(2, 3, 4)] * 3, 3) == [(2, 4)], "AC-10 gaps and exact fit")
votes = {}
for member, vote in [("Ada", "+"), ("Ben", "0"), ("Ben", "+"), ("Ben", "+")]:
    votes[member] = vote
check(list(votes.values()) == ["+", "+"], "AC-12 vote replacement")
ranking = sorted([("A", 1, 1), ("B", 1, 0), ("C", 1, 0)], key=lambda x: (-x[1], x[2]))
check([item[0] for item in ranking] == ["B", "C", "A"], "AC-13 stable ranking")
# Times use minutes from midnight. Museum occupies [540, 660).
intervals = [(630, 720), (570, 600), (480, 720), (660, 720), (675, 735), (645, 735)]
check([start < 660 and 540 < end for start, end in intervals] ==
      [True, True, True, False, False, True], "AC-16/17 overlap and boundary examples")

docs = [*HERE.glob("*.md"), *(HERE.parents[1] / "AI4SE").glob("*.md")]
for doc in docs:
    for link in re.findall(r"\]\(([^)]+)\)", doc.read_text(encoding="utf-8")):
        if "://" not in link and not link.startswith("#") and not (doc.parent / link.split("#")[0]).is_file():
            raise ValueError(f"Missing link in {doc.name}: {link}")
check(True, "Local document links resolve")
