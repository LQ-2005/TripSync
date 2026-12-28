# -*- coding: utf-8 -*-
"""TripSync M06/M07 dynamic API tests. Run: python test_m06_m07.py"""
import json
import re
import sys
import time
import urllib.request
import urllib.error
import http.cookiejar

BASE = "http://localhost:8080/api/v1"
MAILPIT = "http://localhost:8025"
results = []


def log(msg):
    print("  " + msg)


def record(status, name, detail=""):
    tag = "PASS" if status else "FAIL"
    results.append(f"{tag}|{name}|{detail}")
    color = "\033[32m" if status else "\033[31m"
    print(f"  {color}[{tag}] {name} {detail}\033[0m")


class Client:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(self.jar))
        self.csrf = None

    def request(self, method, path, body=None, headers=None):
        url = BASE + path if not path.startswith("http") else path
        hdrs = {"Content-Type": "application/json"}
        if self.csrf:
            hdrs["X-CSRF-Token"] = self.csrf
        if headers:
            hdrs.update(headers)
        data = json.dumps(body).encode() if body else None
        req = urllib.request.Request(url, data=data, method=method, headers=hdrs)
        try:
            with self.opener.open(req, timeout=15) as r:
                raw = r.read().decode() if r.status != 204 else ""
                return r.status, json.loads(raw) if raw else None
        except urllib.error.HTTPError as e:
            raw = e.read().decode()
            try:
                return e.code, json.loads(raw)
            except Exception:
                return e.code, {"raw": raw}


def get_code(email):
    time.sleep(1.5)
    req = urllib.request.Request(f"{MAILPIT}/api/v1/messages?limit=30")
    with urllib.request.urlopen(req, timeout=10) as r:
        msgs = json.loads(r.read().decode())
    for m in msgs.get("messages", []):
        to_list = m.get("To", [])
        if isinstance(to_list, dict):
            to_list = [to_list]
        to_addrs = [t.get("Address", "") for t in to_list]
        if email in to_addrs:
            req2 = urllib.request.Request(
                f"{MAILPIT}/api/v1/message/{m['ID']}")
            with urllib.request.urlopen(req2, timeout=10) as r2:
                detail = json.loads(r2.read().decode())
            body = detail.get("Text", "") or detail.get("HTML", "")
            match = re.search(r"(\d{6})", body)
            if match:
                return match.group(1)
    return None


def register(client, name, email, password):
    # Bootstrap to get CSRF token
    s, sess = client.request("GET", "/session")
    client.csrf = sess.get("csrf") if isinstance(sess, dict) else None
    s, _ = client.request("POST", "/codes",
                          {"email": email, "purpose": "SIGNUP"})
    code = get_code(email)
    if not code:
        raise RuntimeError(f"No code for {email}")
    s, _ = client.request("POST", "/accounts", {
        "name": name, "email": email, "password": password,
        "confirmation": password, "code": code})
    s, sess = client.request("POST", "/session",
                             {"email": email, "password": password})
    client.csrf = sess.get("csrf")
    return sess


def main():
    print("\n=== 1. Register three accounts ===")
    cA, cB, cC = Client(), Client(), Client()
    ts = int(time.time())
    ada = register(cA, "Ada", f"ada-{ts}@test.com", "Pass1234!")
    ben = register(cB, "Ben", f"ben-{ts}@test.com", "Pass1234!")
    chen = register(cC, "Chen", f"chen-{ts}@test.com", "Pass1234!")
    log(f"Ada id={ada['account']['id']}, Ben id={ben['account']['id']}, Chen id={chen['account']['id']}")
    record(True, "Registration/login")

    print("\n=== 2. Create trip and invite ===")
    s, trip = cA.request("POST", "/trips", {
        "title": "Tokyo Trip", "mode": "FIXED",
        "start": "2027-06-04", "end": "2027-06-06",
        "cities": [{"name": "Tokyo", "zone": "Asia/Tokyo"},
                   {"name": "Bangkok", "zone": "Asia/Bangkok"}]},
        {"Idempotency-Key": "trip-1"})
    log(f"trip create status={s} resp={trip}")
    trip_id = trip.get("id") or trip.get("tripId")
    log(f"trip id={trip_id}, state={trip.get('state')}")
    setup_ok = s == 201 and bool(trip_id)
    for user in (ben, chen):
        status, _ = cA.request("POST", f"/trips/{trip_id}/invitations/direct",
                   {"accountId": user["account"]["id"]},
                   {"Idempotency-Key": f"inv-{user['account']['id']}"})
        setup_ok = setup_ok and status == 201
    record(setup_ok, "Trip + invitations")

    print("\n=== 3. Create proposal ===")
    s, tv = cA.request("GET", f"/trips/{trip_id}")
    city_id = tv["cities"][0]["id"]
    log(f"cities: {[c['name'] for c in tv['cities']]}, state={tv.get('state')}")
    s, prop = cB.request("POST", f"/trips/{trip_id}/proposals", {
        "name": "Museum", "category": "SIGHTSEEING", "cityId": city_id,
        "location": "Tokyo National Museum", "durationMinutes": 120,
        "period": "MORNING"}, {"Idempotency-Key": "prop-1"})
    log(f"proposal create status={s} resp={prop}")
    prop_id = prop.get("id") or prop.get("proposalId")
    log(f"proposal id={prop_id}")
    record(s == 201 and bool(prop_id), "Proposal")

    print("\n=== 4. M06 voting (AC-12/13/41) ===")
    # AC-12: Ada votes INTERESTED
    s, v1 = cA.request("PUT", f"/trips/{trip_id}/proposals/{prop_id}/votes/me",
                       {"choice": "INTERESTED"})
    # Ben votes NEUTRAL then changes to INTERESTED
    cB.request("PUT", f"/trips/{trip_id}/proposals/{prop_id}/votes/me",
               {"choice": "NEUTRAL"})
    s, v2 = cB.request("PUT", f"/trips/{trip_id}/proposals/{prop_id}/votes/me",
                       {"choice": "INTERESTED"})
    interested = sum(1 for b in v2["ballots"] if b["choice"] == "INTERESTED")
    missing = len(v2["missing"])
    log(f"after Ben re-vote: interested={interested}, missing={missing}, "
        f"score={v2.get('score')}, grade={v2.get('grade')}, turnout={v2.get('turnout')}")
    record(interested == 2 and missing == 1, "AC-12 re-vote dedup",
           f"interested={interested} missing={missing}")

    # AC-13: Ben withdraws -> 1/3 = 33% < 50% -> WAITING
    s, v3 = cB.request("DELETE", f"/trips/{trip_id}/proposals/{prop_id}/votes/me")
    record(v3["grade"] == "WAITING", "AC-13 below-half waiting",
           f"grade={v3['grade']} score={v3.get('score')}")
    # Ada withdraws -> zero votes -> no score
    s, v4 = cA.request("DELETE", f"/trips/{trip_id}/proposals/{prop_id}/votes/me")
    record(v4.get("score") is None and v4["grade"] == "WAITING",
           "AC-13 zero votes no score",
           f"score={v4.get('score')} grade={v4['grade']}")

    print("\n=== 5. M07 scheduling and AC-41 ===")
    # A fixed trip already has dates. Schedule a low-scoring proposal.
    vote_path = f"/trips/{trip_id}/proposals/{prop_id}/votes/me"
    cA.request("PUT", vote_path, {"choice": "AGAINST"})
    _, low = cB.request("PUT", vote_path, {"choice": "AGAINST"})
    city1 = city_id

    def slot(p, c, pl, t1, t2, z="Asia/Tokyo"):
        return {"proposalId": p,
                "start": {"cityId": c, "place": pl, "local": t1, "zone": z},
                "end": {"cityId": c, "place": pl, "local": t2, "zone": z}}

    # AC-14: add item
    s, item1 = cB.request("POST", f"/trips/{trip_id}/items",
        slot(prop_id, city1, "Museum", "2027-06-04T09:00", "2027-06-04T11:00"),
        {"Idempotency-Key": "add-1"})
    if s == 201:
        item1_id, item1_ver = item1["id"], item1["version"]
        record(True, "AC-14 add item", f"id={item1_id} rev={item1_ver}")
    else:
        record(False, "AC-14 add item", f"status={s} body={item1}")
        item1_id = None

    if item1_id:
        # AC-41: check a real scheduled item after changing and withdrawing a vote.
        _, changed = cB.request("PUT", vote_path, {"choice": "INTERESTED"})
        _, after_change = cA.request("GET", f"/trips/{trip_id}/itinerary")
        _, withdrawn = cB.request("DELETE", vote_path)
        _, after_withdraw = cA.request("GET", f"/trips/{trip_id}/itinerary")
        record(low["grade"] == "LOW" and changed["score"] == 50
               and withdrawn["grade"] == "WAITING"
               and after_change["items"] == after_withdraw["items"] == [item1],
               "AC-41 re-vote and withdrawal preserve scheduled item")

        # AC-14: edit item
        s, item1e = cB.request("PUT", f"/trips/{trip_id}/items/{item1_id}",
            slot(prop_id, city1, "Museum", "2027-06-04T10:00", "2027-06-04T12:00"),
            {"If-Match": str(item1_ver)})
        record(s == 200, "AC-14 edit item", f"status={s} rev={item1e.get('version') if isinstance(item1e, dict) else item1e}")

        # AC-16: overlapping insert blocked
        s, body = cB.request("POST", f"/trips/{trip_id}/items",
            slot(prop_id, city1, "Cafe", "2027-06-04T10:30", "2027-06-04T12:30"),
            {"Idempotency-Key": "add-overlap"})
        record(s == 409 and body.get("code") == "SCHEDULE_CONFLICT", "AC-16 overlap blocked", f"status={s}")

        # AC-17: touching slots at the same place must not conflict.
        # AC-15 still requires explicit confirmation for the repeated proposal.
        adjacent = slot(prop_id, city1, "Museum", "2027-06-04T12:00", "2027-06-04T13:00")
        path = f"/trips/{trip_id}/items"
        s, prompt = cB.request("POST", path, adjacent, {"Idempotency-Key": "add-adj"})
        warnings = prompt.get("warnings") or []
        expected = (s == 409 and prompt.get("code") == "ACK_REQUIRED"
                    and len(warnings) == 1 and warnings[0].startswith(f"DUPLICATE-{prop_id}"))
        if expected:
            adjacent["acknowledge"] = warnings
            s, item2 = cB.request("POST", path, adjacent, {"Idempotency-Key": "confirm-adj"})
        record(expected and s == 201 and item2["id"] != item1_id,
               "AC-17 adjacent allowed after AC-15 confirmation", f"status={s} warnings={warnings}")

        # AC-18: zero duration blocked
        s, body = cB.request("POST", f"/trips/{trip_id}/items",
            slot(prop_id, city1, "X", "2027-06-05T09:00", "2027-06-05T09:00"),
            {"Idempotency-Key": "add-zero"})
        record(s in (400, 409), "AC-18 zero duration blocked", f"status={s}")

        # AC-18: inverted time blocked
        s, body = cB.request("POST", f"/trips/{trip_id}/items",
            slot(prop_id, city1, "Y", "2027-06-05T14:00", "2027-06-05T13:00"),
            {"Idempotency-Key": "add-inv"})
        record(s in (400, 409), "AC-18 inverted time blocked", f"status={s}")

        # AC-22: stale version rejected
        s, body = cB.request("PUT", f"/trips/{trip_id}/items/{item1_id}",
            slot(prop_id, city1, "Museum", "2027-06-04T10:00", "2027-06-04T11:30"),
            {"If-Match": str(item1_ver)})
        record(s == 412, "AC-22 stale version rejected", f"status={s}")

        # AC-47: history has actor + action
        s, hist = cA.request("GET", f"/trips/{trip_id}/history")
        with_actor = [h for h in hist if all(h.get(k) for k in
                      ("actor", "action", "at", "source", "objectId", "changes"))]
        log(f"history entries: {len(hist)}, with actor: {len(with_actor)}")
        log(f"sample: {hist[0] if hist else 'none'}")
        record(len(hist) >= 3 and len(with_actor) >= 3, "AC-47 history",
               f"entries={len(hist)} withActor={len(with_actor)}")

        # AC-14: remove item
        s, itin2 = cB.request("GET", f"/trips/{trip_id}/itinerary")
        if not itin2["items"]:
            record(False, "AC-14 remove item", "No scheduled item to remove")
        else:
            last = itin2["items"][-1]
            s, _ = cB.request("DELETE",
                              f"/trips/{trip_id}/items/{last['id']}",
                              headers={"If-Match": str(last["version"])})
            record(s == 204, "AC-14 remove item", f"status={s}")

    # ===== Summary =====
    print("\n" + "=" * 60)
    p = sum(1 for r in results if r.startswith("PASS"))
    f = sum(1 for r in results if r.startswith("FAIL"))
    print(f"RESULT: {p} passed, {f} failed")
    for r in results:
        print("  " + r)
    print("=" * 60)
    return 0 if f == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
