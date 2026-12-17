import http from 'k6/http';
import exec from 'k6/execution';
import { Counter, Trend } from 'k6/metrics';

const windowMs = 60_000;
const scheduled = 3000;
const started = new Counter('report_started');
const outsideWindow = new Counter('report_outside_window');
const success = new Counter('report_success');
const httpErrors = new Counter('report_http_errors');
const communications = new Counter('report_communication_errors');
const timeouts = new Counter('report_timeouts');
const contentErrors = new Counter('report_content_errors');
const elapsed = new Trend('report_elapsed', true);
const jwt = open('/run/quality/token').trim();

export const options = {
  summaryTrendStats: ['p(50)', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    report: {
      executor: 'constant-arrival-rate',
      rate: 50,
      timeUnit: '1s',
      duration: '60s',
      preAllocatedVUs: 110,
      maxVUs: 110,
      gracefulStop: '3s',
    },
  },
  thresholds: { report_success: ['count>=2850'] },
};

export default function () {
  const begin = Date.now();
  // The executor can dispatch one more iteration as the end timer fires.
  if (begin >= exec.scenario.startTime + windowMs) {
    outsideWindow.add(1);
    return;
  }
  started.add(1);
  const response = http.get('http://frontend/api/v1/financial-balance/report/d1', {
    headers: { Authorization: `Bearer ${jwt}` },
    redirects: 0,
    timeout: '2s',
  });
  elapsed.add(Date.now() - begin);
  if (response.status === 0) {
    if (response.error_code === 1050 || /timeout|deadline/i.test(response.error || '')) timeouts.add(1);
    else communications.add(1);
    return;
  }
  if (response.status !== 200) {
    httpErrors.add(1);
    return;
  }
  try {
    // The fixed fixture amounts are exactly representable in binary floating point.
    const body = response.json();
    if (body.id === __ENV.EXPECTED_ID && body.date === __ENV.EXPECTED_DATE &&
        body.previousBalance === 0 && body.credits === 125.5 && body.debits === -25.25 && body.balance === 100.25) {
      success.add(1);
      return;
    }
  } catch {
    // An HTTP 200 with malformed JSON is a content failure.
  }
  contentErrors.add(1);
}

export function handleSummary(data) {
  const values = (metric) => data.metrics[metric]?.values ?? {};
  const count = (metric) => values(metric).count ?? 0;
  const successful = count('report_success');
  const attempted = count('report_started');
  const dropped = count('dropped_iterations');
  const failures = {
    http: count('report_http_errors'),
    communication: count('report_communication_errors'),
    timeout: count('report_timeouts'),
    content: count('report_content_errors'),
    dropped,
  };
  const classifiedLosses = Object.values(failures).reduce((sum, n) => sum + n, 0);
  const result = {
    scheduled,
    attempted,
    successful,
    failedOrMissing: scheduled - successful,
    successRate: successful / scheduled,
    lossRate: (scheduled - successful) / scheduled,
    effectiveThroughputPerSecond: successful / (windowMs / 1000),
    completeAccounting: attempted + dropped === scheduled && successful + classifiedLosses === scheduled,
    outsideWindow: count('report_outside_window'),
    failures,
    elapsedMs: values('report_elapsed'),
    httpDurationMs: values('http_req_duration'),
    runDurationMs: data.state.testRunDurationMs,
    httpRequests: count('http_reqs'),
  };
  return { '/evidence/k6-report.json': JSON.stringify(result, null, 2) + '\n' };
}
