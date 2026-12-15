import { useState } from 'react';
import {
  CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';
import { api } from '../api.js';
import { usePolling } from '../usePolling.js';

const COLORS = ['#2563eb', '#dc2626', '#16a34a', '#d97706', '#7c3aed', '#0891b2'];
const WINDOW_SECONDS = 60;

export default function Overview() {
  const [history, setHistory] = useState([]);
  const [totals, setTotals] = useState({ logs: 0, alerts: 0, open: 0, suppressed: 0 });
  const [error, setError] = useState('');

  usePolling(async () => {
    try {
      const [counts, logs, alertStats] = await Promise.all([
        api.errors(WINDOW_SECONDS),
        api.logCount(),
        api.alertStats(),
      ]);

      setHistory((previous) => {
        const known = new Set(Object.keys(counts));
        previous.forEach((p) => Object.keys(p).forEach((k) => k !== 'time' && known.add(k)));
        const point = { time: new Date().toLocaleTimeString() };
        known.forEach((service) => {
          point[service] = counts[service] ?? 0;
        });
        return [...previous, point].slice(-60); // keep the last 5 minutes
      });

      setTotals({
        logs: logs.totalLogs,
        alerts: alertStats.totalAlerts,
        open: alertStats.openAlerts,
        suppressed: alertStats.suppressedDuplicates,
      });
      setError('');
    } catch (e) {
      setError(e.message);
    }
  }, 5000);

  const services = [...new Set(history.flatMap((p) => Object.keys(p)))].filter((k) => k !== 'time');

  return (
    <div>
      <h2>Overview</h2>
      {error && <div className="error">{error}</div>}

      <div className="cards">
        <div className="card stat"><span>Logs stored</span><strong>{totals.logs.toLocaleString()}</strong></div>
        <div className="card stat"><span>Total alerts</span><strong>{totals.alerts}</strong></div>
        <div className="card stat"><span>Open alerts</span><strong>{totals.open}</strong></div>
        <div className="card stat"><span>Repeats suppressed</span><strong>{totals.suppressed}</strong></div>
      </div>

      <div className="card">
        <h3>Errors in the last {WINDOW_SECONDS} seconds, per service</h3>
        <p className="muted">Updates every 5 seconds. Start an outage in demo-app to see a spike.</p>
        {services.length === 0 ? (
          <p className="muted">No error data yet.</p>
        ) : (
          <div style={{ width: '100%', height: 340 }}>
            <ResponsiveContainer>
              <LineChart data={history}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="time" minTickGap={40} />
                <YAxis allowDecimals={false} />
                <Tooltip />
                <Legend />
                {services.map((service, index) => (
                  <Line
                    key={service}
                    type="monotone"
                    dataKey={service}
                    stroke={COLORS[index % COLORS.length]}
                    dot={false}
                    isAnimationActive={false}
                  />
                ))}
              </LineChart>
            </ResponsiveContainer>
          </div>
        )}
      </div>
    </div>
  );
}