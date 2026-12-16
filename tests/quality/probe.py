import json
import os
import sys
from datetime import date, datetime
from decimal import Decimal
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from uuid import UUID, uuid4
from zoneinfo import ZoneInfo

os.umask(0o077)
mode, proxy, management, evidence = sys.argv[1:]
output = Path(evidence)
settings = dict(line.split("=", 1) for line in Path(".env.demo").read_text().splitlines() if "=" in line)
day = date.fromisoformat(settings["FINANCIAL_START_DATE"]).isoformat()
d1 = "/api/v1/financial-balance/report/d1"
entry = "/api/v1/financial-entry"
token_path = Path(".quality-token")
expected_amounts = dict(previousBalance=0, credits=Decimal("125.50"), debits=Decimal("-25.25"), balance=Decimal("100.25"))


def request(origin, path, *, token=None, data=None, key=None):
    headers = {"Accept": "application/json", "Connection": "close"}
    if token is not None:
        headers["Authorization"] = f"Bearer {token}"
    if data is not None:
        headers["Content-Type"] = "application/json"
    if key is not None:
        headers["Idempotency-Key"] = key
    try:
        with urlopen(Request(origin + path, headers=headers, data=data), timeout=8) as response:
            body = response.read()
            return response.status, json.loads(body, parse_float=Decimal)
    except HTTPError as error:
        error.close()
        return error.code, None


def require_status(response, expected):
    status, body = response
    if status != expected:
        raise RuntimeError(f"Expected HTTP {expected}, received {status}")
    return body


def login(user, password_key):
    data = json.dumps({"login": user, "password": settings[password_key]}).encode()
    return require_status(request(proxy, "/api/v1/user/login", data=data), 200)["accessToken"]


def save(name, value):
    (output / name).write_text(json.dumps(value, indent=2, default=str) + "\n")


if mode == "pending":
    manager = login("gestor", "DEMO_MANAGER_PASSWORD")
    require_status(request(proxy, d1, token=manager), 404)
    token_path.write_text(manager)
    print("The running Consolidation service returned HTTP 404 for the pending D-1.")
elif mode == "outage":
    proxy_status, _ = request(proxy, d1, token=token_path.read_text())
    if proxy_status not in (502, 503, 504):
        raise RuntimeError(f"Consolidation was expected offline, received HTTP {proxy_status}")
    employee = login("funcionario", "DEMO_EMPLOYEE_PASSWORD")
    today = datetime.now(ZoneInfo(settings["FINANCIAL_ZONE"])).date().isoformat()
    results = []
    for nature, amount, description in [
        ("CREDITO", "19.87501", "Recebimento durante indisponibilidade"),
        ("DEBITO", "-7.12509", "Compra durante indisponibilidade"),
    ]:
        fields = json.dumps(dict(date=today, nature=nature, description=description))
        payload = (fields[:-1] + ',"value":' + amount + "}").encode()
        created = require_status(request(proxy, entry, token=employee, data=payload, key=str(uuid4())), 201)
        identifier = str(UUID(created["id"]))
        persisted = require_status(request(proxy, f"{entry}/{identifier}", token=employee), 200)
        if created != persisted or persisted["value"] != Decimal(amount) or persisted["nature"] != nature:
            raise RuntimeError("Persisted entry does not match the request and creation response")
        results.append(dict(id=identifier, date=today, value=amount, nature=nature, createStatus=201, readStatus=200))
    save("outage.json", dict(reportStatusWhileStopped=proxy_status, loginStatus=200, entries=results))
    print("Fresh login succeeded and both signed amounts were stored and read back during the outage.")
elif mode == "recovered":
    manager = login("gestor", "DEMO_MANAGER_PASSWORD")
    report = require_status(request(proxy, d1, token=manager), 200)
    if report["date"] != day or any(report[key] != value for key, value in expected_amounts.items()):
        raise RuntimeError("Recovered D-1 does not match the seeded date and signed amounts")
    UUID(report["id"])
    employee = login("funcionario", "DEMO_EMPLOYEE_PASSWORD")
    for movement in json.loads((output / "outage.json").read_text())["entries"]:
        persisted = require_status(request(proxy, f"{entry}/{movement['id']}", token=employee), 200)
        if persisted["value"] != Decimal(movement["value"]) or persisted["nature"] != movement["nature"]:
            raise RuntimeError("Entry changed after Consolidation restarted")
    token_path.write_text(manager)
    save("recovery.json", dict(reportStatus=200, **report))
    print("The pending D-1 was recovered, and neither entry changed after restart.")
elif mode in ("before", "after"):
    query = urlencode([("tag", f"uri:{d1}"), ("tag", "method:GET")])
    metrics = require_status(request(management, f"/actuator/metrics/http.server.requests?{query}",
                                     token=token_path.read_text()), 200)
    values = {item["statistic"]: item["value"] for item in metrics["measurements"]}
    if not all(key in values for key in ("COUNT", "TOTAL_TIME", "MAX")):
        raise RuntimeError("The internal HTTP request timer was incomplete")
    save(f"server-{mode}.json", {key: float(value) for key, value in values.items()})
else:
    raise SystemExit("Unknown probe mode")
