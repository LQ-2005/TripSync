"""Local delivery smoke test. Creates two disposable users and one published trip."""
import argparse
from datetime import date, timedelta
import os
from pathlib import Path
import secrets
import sys
import time
import urllib.request

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import test_m06_m07 as api


def check(label, condition):
    if not condition:
        raise RuntimeError(label)
    print("PASS", label, flush=True)


def call(client, method, path, body=None, expected=None):
    status, data = client.request(method, path, body, {"Idempotency-Key": secrets.token_hex(12)})
    valid = status == expected if expected else 200 <= status < 300
    if not valid:
        code = data.get("code") if isinstance(data, dict) else None
        raise RuntimeError(f"{method} {path}: HTTP {status}, {code}")
    return data


def register(name):
    client = api.Client()
    email = secrets.token_hex(10) + "@example.test"
    password = secrets.token_urlsafe(16) + "Aa7!"
    client.csrf = call(client, "GET", "/session")["csrf"]
    call(client, "POST", "/codes", {"email": email, "purpose": "SIGNUP"})
    for _ in range(5):
        code = api.get_code(email)
        if code:
            break
    if not code:
        raise RuntimeError("Mailpit did not receive the signup code")
    call(client, "POST", "/accounts", dict(name=name, email=email, code=code, password=password,
                                            confirmation=password), 201)
    auth = call(client, "POST", "/session", dict(email=email, password=password))
    client.csrf = auth["csrf"]
    check(f"{name} registered via Mailpit and signed in", auth["account"]["name"] == name)
    return client


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--web-port", type=int, default=8080)
    parser.add_argument("--mail-port", type=int, default=8025)
    args = parser.parse_args()
    os.environ["NO_PROXY"] = "127.0.0.1,localhost"
    web = f"http://127.0.0.1:{args.web_port}"
    api.BASE = web + "/api/v1"
    api.MAILPIT = f"http://127.0.0.1:{args.mail_port}"
    with urllib.request.urlopen(web + "/auth", timeout=10) as response:
        check("Nginx SPA route", response.status == 200 and b'id="app"' in response.read())
    a, b = register("DeliveryHost"), register("DeliveryGuest")
    start = date.today() + timedelta(days=35)
    trip = call(a, "POST", "/trips", dict(title="Delivery Tokyo", mode="FIXED", start=str(start),
                end=str(start + timedelta(days=1)), cities=[dict(name="Tokyo", zone="Asia/Tokyo")]), 201)
    path = "/trips/" + str(trip["id"])
    check("Fixed trip created", trip["state"] == "SCHEDULING")
    inv = call(a, "POST", path + "/invitation", {})
    call(b, "POST", "/invitations/resolve", dict(token=inv["code"]))
    call(b, "POST", "/invitations/join", dict(token=inv["code"], confirm=True, acceptDates=True))
    check("Invitation preview and join", len(call(b, "GET", path + "/members")) == 2)
    call(b, "GET", path + "/restrictions", expected=403)
    check("Only organiser reads re-entry restrictions", call(a, "GET", path + "/restrictions") == [])
    missing = call(b, "GET", path + "/places?q=Museum", expected=503)
    check("Place lookup unavailable without keys", bool(missing["code"]))
    city = call(b, "GET", path)["cities"][0]["id"]
    prop = call(b, "POST", path + "/proposals", dict(name="Museum", category="SIGHTSEEING",
                cityId=city, location="Tokyo Museum", durationMinutes=60, period="MORNING"), 201)
    votes = path + "/proposals/" + str(prop["id"]) + "/votes/me"
    for client in (a, b):
        vote = call(client, "PUT", votes, dict(choice="INTERESTED"))
    check("Manual proposal and two votes", len(vote["ballots"]) == 2 and vote["score"] == 100)
    for source in ("AGENT", "JAVA"):
        job = call(a, "POST", path + "/jobs", dict(mode="FULL", source=source,
                   instruction="Plan the museum visit", allowNew=False), 202)
        for _ in range(60):
            result = call(a, "GET", path + "/jobs/" + str(job["id"]))
            if result["state"] not in ("PENDING", "RUNNING"):
                break
            time.sleep(0.5)
        if source == "AGENT":
            check("Unconfigured model fails explicitly", result.get("error") == "MODEL_UNAVAILABLE")
        else:
            check("Explicit Java planner completed", result["state"] == "COMPLETED")
    candidate = path + "/candidates/" + str(result["candidateId"])
    draft = call(a, "GET", candidate)
    check("Preview leaves shared plan untouched", draft["changes"] and not call(a, "GET", path + "/itinerary")["items"])
    call(a, "POST", candidate + "/apply", dict(confirm=True, planVersion=draft["planVersion"],
         acknowledge=[w["id"] for w in draft["warnings"]]))
    items = call(b, "GET", path + "/itinerary")["items"]
    check("Member sees confirmed plan", len(items) == 1 and items[0]["slot"]["proposalId"] == prop["id"])
    review = call(a, "GET", path + "/review")
    data = dict(planVersion=review["planVersion"], reviewVersion=review["reviewVersion"],
                acknowledge=[w["id"] for w in review["warnings"]], confirm=True)
    call(b, "POST", path + "/publish", data, 403)
    check("Organiser publishes after member denial", call(a, "POST", path + "/publish", data)["state"] == "PUBLISHED")
    check("Member reads published state", call(b, "GET", path)["state"] == "PUBLISHED")
    call(b, "GET", "/admin/metrics", expected=403)
    call(b, "DELETE", "/session", expected=204)
    call(b, "GET", "/trips", expected=401)
    call(a, "DELETE", "/session", expected=204)
    print("PASS Member admin denial and sign-out", flush=True)


if __name__ == "__main__":
    main()
