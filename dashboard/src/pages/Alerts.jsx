import { useEffect, useState } from 'react';
import { useAuth } from '../auth.jsx';
import { api } from '../api.js';

export default function Alerts() {
  const { isAdmin } = useAuth();
  const [data, setData] = useState({ content: [], totalElements: 0, totalPages: 0 });
  const [services, setServices] = useState([]);
  const [error, setError] = useState('');
  const [status, setStatus] = useState('ALL');
  const [severity, setSeverity] = useState('ALL');
  const [service, setService] = useState('ALL');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [tick, setTick] = useState(0); // bump to force a reload

  useEffect(() => {
    let cancelled = false;

    const load = async () => {
      try {
        const result = await api.alerts({ status, severity, service, page, size });
        if (cancelled) return;
        setData(result);
        setError('');
        // The last page may disappear (for example after filtering), so step back.
        if (result.totalPages > 0 && page >= result.totalPages) {
          setPage(result.totalPages - 1);
        }
        setServices(await api.alertServices());
      } catch (e) {
        if (!cancelled) setError(e.message);
      }
    };

    load();
    const id = setInterval(load, 5000);
    return () => {
      cancelled = true;
      clearInterval(id);
    };
  }, [status, severity, service, page, size, tick]);

  const acknowledge = async (id) => {
    try {
      await api.ackAlert(id);
      setTick((t) => t + 1);
    } catch (e) {
      setError(e.message);
    }
  };

  const changeFilter = (setter) => (e) => {
    setter(e.target.value);
    setPage(0); // a new filter starts again at page 1
  };

  const from = data.totalElements === 0 ? 0 : page * size + 1;
  const to = Math.min((page + 1) * size, data.totalElements);

  return (
    <div>
      <h2>Alerts</h2>
      {error && <div className="error">{error}</div>}

      <div className="filters">
        <label>Status
          <select value={status} onChange={changeFilter(setStatus)}>
            <option value="ALL">All</option>
            <option value="OPEN">Open</option>
            <option value="ACKNOWLEDGED">Acknowledged</option>
          </select>
        </label>
        <label>Severity
          <select value={severity} onChange={changeFilter(setSeverity)}>
            <option value="ALL">All</option>
            <option value="CRITICAL">Critical</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
            <option value="LOW">Low</option>
          </select>
        </label>
        <label>Service
          <select value={service} onChange={changeFilter(setService)}>
            <option value="ALL">All</option>
            {services.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
        </label>
        <label>Per page
          <select value={size} onChange={(e) => { setSize(Number(e.target.value)); setPage(0); }}>
            <option value="10">10</option>
            <option value="20">20</option>
            <option value="50">50</option>
          </select>
        </label>
      </div>

      <div className="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Time</th><th>Severity</th><th>Service</th><th>Rule</th>
              <th>Message</th><th>Status</th><th></th>
            </tr>
          </thead>
          <tbody>
            {data.content.length === 0 && (
              <tr><td colSpan="7" className="muted">No alerts match.</td></tr>
            )}
            {data.content.map((a) => (
              <tr key={a.id}>
                <td>{new Date(a.firedAt).toLocaleString()}</td>
                <td><span className={`badge ${a.severity}`}>{a.severity}</span></td>
                <td>{a.service}</td>
                <td>{a.ruleName}</td>
                <td>{a.message}</td>
                <td>{a.status}</td>
                <td>
                  {isAdmin && a.status === 'OPEN' && (
                    <button className="small" onClick={() => acknowledge(a.id)}>Acknowledge</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="pager">
        <span className="muted">
          {data.totalElements === 0
            ? 'No alerts'
            : `Showing ${from}-${to} of ${data.totalElements}`}
        </span>
        <div className="pager-buttons">
          <button className="secondary small" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <span>Page {data.totalPages === 0 ? 0 : page + 1} of {data.totalPages}</span>
          <button className="secondary small" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>
            Next
          </button>
        </div>
      </div>
    </div>
  );
}