import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const MODE = __ENV.MODE || 'prefill';
const URL = __ENV.URL || 'http://localhost:8081/api/v1/logs';
const API_KEY = __ENV.API_KEY || 'dev-ingestion-key';
const BATCH_SIZE = Number(__ENV.BATCH_SIZE || 50);
const ERROR_RATE = Number(__ENV.ERROR_RATE || 0);

const logsAccepted = new Counter('logs_accepted');
const SERVICES = ['load-a', 'load-b', 'load-c', 'load-d'];

const scenarios = {
  // A steady request rate. RATE is requests per second, so logs per second = RATE x BATCH_SIZE.
  prefill: {
    executor: 'constant-arrival-rate',
    rate: Number(__ENV.RATE || 40),
    timeUnit: '1s',
    duration: __ENV.DURATION || '25s',
    preAllocatedVUs: 50,
    maxVUs: 300,
  },
  // A rising rate, to see where the API starts to struggle.
  ramp: {
    executor: 'ramping-arrival-rate',
    startRate: 5,
    timeUnit: '1s',
    preAllocatedVUs: 50,
    maxVUs: 300,
    stages: [
      { target: 20, duration: '20s' },
      { target: 40, duration: '20s' },
      { target: 80, duration: '20s' },
      { target: 120, duration: '20s' },
    ],
  },
};

export const options = {
  scenarios: { [MODE]: scenarios[MODE] },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
  },
};

export default function () {
  const logs = [];
  for (let i = 0; i < BATCH_SIZE; i++) {
    logs.push({
      service: SERVICES[i % SERVICES.length],
      level: Math.random() < ERROR_RATE ? 'ERROR' : 'INFO',
      message: `load test ${__VU}-${__ITER}-${i}`,
    });
  }

  const res = http.post(URL, JSON.stringify({ logs }), {
    headers: { 'Content-Type': 'application/json', 'X-API-Key': API_KEY },
  });

  if (check(res, { 'accepted (202)': (r) => r.status === 202 })) {
    logsAccepted.add(BATCH_SIZE);
  }
}
