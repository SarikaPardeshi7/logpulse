const ALERT_URL = import.meta.env.VITE_ALERT_URL || 'http://localhost:8084';
const PROCESSOR_URL = import.meta.env.VITE_PROCESSOR_URL || 'http://localhost:8083';

let token = sessionStorage.getItem('token');
let onUnauthorized = () => {};

export function setToken(value) {
  token = value;
  if (value) {
    sessionStorage.setItem('token', value);
  } else {
    sessionStorage.removeItem('token');
  }
}

export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

async function request(base, path, options = {}) {
  let response;
  try {
    response = await fetch(base + path, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
    });
  } catch {
    throw new Error('Cannot reach the server. Is the service running?');
  }

  if (response.status === 401) {
    onUnauthorized();
    throw new Error('Your session has expired. Please log in again.');
  }
  if (response.status === 403) {
    throw new Error('You do not have permission to do this.');
  }
  if (response.status === 400) {
    throw new Error('The server rejected these values. Check the allowed limits and try again.');
  }
  if (!response.ok) {
    throw new Error(`Request failed (HTTP ${response.status})`);
  }
  if (response.status === 204) {
    return null;
  }
  return response.json();
}

export const api = {
  async login(username, password) {
    let response;
    try {
      response = await fetch(`${ALERT_URL}/api/v1/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password }),
      });
    } catch {
      throw new Error('Cannot reach the server. Is alert-service running?');
    }
    if (response.status === 401) throw new Error('Invalid username or password');
    if (!response.ok) throw new Error(`Login failed (HTTP ${response.status})`);
    return response.json();
  },

  errors: (windowSeconds) => request(PROCESSOR_URL, `/api/v1/stats/errors?windowSeconds=${windowSeconds}`),
  logCount: () => request(PROCESSOR_URL, '/api/v1/stats/logs/count'),

  rules: () => request(PROCESSOR_URL, '/api/v1/rules'),
  createRule: (rule) => request(PROCESSOR_URL, '/api/v1/rules', { method: 'POST', body: JSON.stringify(rule) }),
  updateRule: (id, rule) => request(PROCESSOR_URL, `/api/v1/rules/${id}`, { method: 'PUT', body: JSON.stringify(rule) }),
  deleteRule: (id) => request(PROCESSOR_URL, `/api/v1/rules/${id}`, { method: 'DELETE' }),

  alerts: (params) => request(ALERT_URL, `/api/v1/alerts?${new URLSearchParams(params)}`),
  alertServices: () => request(ALERT_URL, '/api/v1/alerts/services'),
  alertStats: () => request(ALERT_URL, '/api/v1/alerts/stats'),
  ackAlert: (id) => request(ALERT_URL, `/api/v1/alerts/${id}/ack`, { method: 'PATCH' }),
};