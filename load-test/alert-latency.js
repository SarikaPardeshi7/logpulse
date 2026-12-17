import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const ALERT_URL = __ENV.ALERT_URL || 'http://localhost:8084';
const INGEST_URL = __ENV.INGEST_URL || 'http://localhost:8081/api/v1/logs';
const API_KEY = __ENV.API_KEY || 'dev-ingestion-key';
const LOGIN_USER = __ENV.LOGIN_USER || 'admin';
const LOGIN_PASS = __ENV.LOGIN_PASS || 'admin123';
const RUNS = Number(__ENV.RUNS || 10);

const alertLatency = new Trend('alert_latency_ms', true);
const alertsMissed = new Counter('alerts_not_seen');

export const options = {
  scenarios: {
    latency: { executor: 'per-vu-iterations', vus: 1, iterations: RUNS, maxDuration: '15m' },
  },
};

export function setup() {
  const res = http.post(
    `${ALERT_URL}/api/v1/auth/login`,
    JSON.stringify({ username: LOGIN_USER, password: LOGIN_PASS }),
    { headers: { 'Content-Type': 'application/json' } });
  check(res, { 'login ok': (r) => r.status === 200 });
  return { token: res.json('token') };
}

export default function (data) {
  // A brand-new service name each time, so the cooldown never hides the alert.
  const service = `latency-test-${Date.now()}`;
  const logs = [];
  for (let i = 0; i < 30; i++) {
    logs.push({ service, level: 'ERROR', message: `latency probe ${i}` });
  }

  const start = Date.now();
  const send = http.post(INGEST_URL, JSON.stringify({ logs }), {
    headers: { 'Content-Type': 'application/json', 'X-API-Key': API_KEY },
  });
  check(send, { 'logs accepted': (r) => r.status === 202 });

  let seen = false;
  while (Date.now() - start < 60000) {
    const res = http.get(`${ALERT_URL}/api/v1/alerts?service=${service}&size=1`, {
      headers: { Authorization: `Bearer ${data.token}` },
    });
    if (res.status === 200 && res.json('totalElements') > 0) {
      alertLatency.add(Date.now() - start);
      seen = true;
      break;
    }
    sleep(0.2);
  }
  if (!seen) {
    alertsMissed.add(1);
  }
  sleep(2);
}
