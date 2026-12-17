#!/usr/bin/env python3
import base64
import json
import os
from pathlib import Path
import time
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen


def request(url, username=None, password=None):
    headers = {}
    if username:
        encoded = base64.b64encode(f"{username}:{password}".encode()).decode()
        headers["Authorization"] = "Basic " + encoded
    try:
        with urlopen(Request(url, headers=headers), timeout=5) as response:
            return response.status, response.read()
    except HTTPError as error:
        error.close()
        return error.code, b""


def wait_for(check):
    for _ in range(40):
        try:
            if check():
                return
        except (URLError, TimeoutError):
            pass
        time.sleep(2)
    raise RuntimeError("Observability did not become ready")


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


grafana = f"http://127.0.0.1:{os.environ.get('GRAFANA_PORT', '3000')}"
frontend = f"http://127.0.0.1:{os.environ.get('FRONTEND_PORT', '8080')}"
backends = {
    "entries": f"http://127.0.0.1:{os.environ.get('ENTRIES_PORT', '8081')}",
    "consolidation": f"http://127.0.0.1:{os.environ.get('CONSOLIDATION_PORT', '8082')}",
}
secret_dir = Path("secrets/observability")
grafana_password = (secret_dir / "grafana-password").read_text()
scrape_password = (secret_dir / "prometheus-password").read_text()
datasource = "/api/datasources/proxy/uid/cash-flow-prometheus/api/v1/query?"


def prom_query(query):
    status, body = request(grafana + datasource + urlencode({"query": query}), "admin", grafana_password)
    return json.loads(body)["data"]["result"] if status == 200 else []


def backends_up():
    series = prom_query('up{job="cash-flow"}')
    return {sample["metric"]["instance"] for sample in series if sample["value"][1] == "1"} == {
        "entries:8080", "consolidation:8080"
    }


wait_for(backends_up)
for service, base in backends.items():
    require(request(base + "/actuator/health")[0] == 200, f"{service}: health must remain available")
    require(request(base + "/actuator/prometheus")[0] == 401, f"{service}: anonymous scrape was not rejected")
    require(request(base + "/actuator/prometheus", "prometheus", "incorrect")[0] == 401,
            f"{service}: incorrect scrape password was not rejected")
    status, body = request(base + "/actuator/prometheus", "prometheus", scrape_password)
    require(status == 200 and b"jvm_memory_used_bytes" in body, f"{service}: JVM metrics were not available")
    require(b"http_server_requests_seconds_bucket" in body, f"{service}: HTTP histogram was not available")

for route in ("/actuator/prometheus", "/actuator/metrics/http.server.requests", "/internal/v1/auth/token"):
    require(request(frontend + route)[0] == 404, f"Frontend unexpectedly routes {route}")
dashboard = "/api/dashboards/uid/cash-flow-overview"
require(request(grafana + dashboard)[0] == 401, "Grafana granted anonymous access")
status, body = request(grafana + dashboard, "admin", grafana_password)
require(status == 200 and len(json.loads(body)["dashboard"]["panels"]) == 6, "Grafana dashboard is missing")
print("Both Prometheus targets are up; JVM metrics, HTTP histograms, the dashboard and access restrictions passed.")
