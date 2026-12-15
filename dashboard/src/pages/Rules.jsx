import { useState } from 'react';
import { useAuth } from '../auth.jsx';
import { api } from '../api.js';
import { usePolling } from '../usePolling.js';

const EMPTY = {
  name: '',
  service: '*',
  ruleType: 'THRESHOLD',
  minErrors: 20,
  windowSeconds: 60,
  spikeMultiplier: 3,
  severity: 'HIGH',
  cooldownMinutes: 5,
};

function describe(rule) {
  if (rule.ruleType === 'SPIKE') {
    return `At least ${rule.minErrors} errors and ${rule.spikeMultiplier}x the recent average, in ${rule.windowSeconds}s`;
  }
  return `At least ${rule.minErrors} errors in ${rule.windowSeconds}s`;
}

export default function Rules() {
  const { isAdmin } = useAuth();
  const [rules, setRules] = useState([]);
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState('');

  const load = async () => {
    try {
      setRules(await api.rules());
      setError('');
    } catch (e) {
      setError(e.message);
    }
  };

  usePolling(load, 10000);

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const create = async (event) => {
    event.preventDefault();
    try {
      const body = {
        name: form.name.trim(),
        service: form.service.trim() || '*',
        ruleType: form.ruleType,
        minErrors: Number(form.minErrors),
        windowSeconds: Number(form.windowSeconds),
        severity: form.severity,
        cooldownMinutes: Number(form.cooldownMinutes),
        enabled: true,
      };
      if (form.ruleType === 'SPIKE') {
        body.spikeMultiplier = Number(form.spikeMultiplier);
      }
      await api.createRule(body);
      setForm(EMPTY);
      await load();
    } catch (e) {
      setError(e.message);
    }
  };

  const toggle = async (rule) => {
    try {
      await api.updateRule(rule.id, {
        name: rule.name,
        service: rule.service,
        ruleType: rule.ruleType,
        minErrors: rule.minErrors,
        windowSeconds: rule.windowSeconds,
        spikeMultiplier: rule.spikeMultiplier,
        severity: rule.severity,
        cooldownMinutes: rule.cooldownMinutes,
        enabled: !rule.enabled,
      });
      await load();
    } catch (e) {
      setError(e.message);
    }
  };

  const remove = async (rule) => {
    if (!window.confirm(`Delete the rule "${rule.name}"?`)) return;
    try {
      await api.deleteRule(rule.id);
      await load();
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <div>
      <h2>Alert rules</h2>
      {error && <div className="error">{error}</div>}

      <div className="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Name</th><th>Service</th><th>Type</th><th>Condition</th>
              <th>Severity</th><th>Cooldown</th><th>Enabled</th>{isAdmin && <th></th>}
            </tr>
          </thead>
          <tbody>
            {rules.length === 0 && <tr><td colSpan="8" className="muted">No rules yet.</td></tr>}
            {rules.map((r) => (
              <tr key={r.id}>
                <td>{r.name}</td>
                <td>{r.service === '*' ? 'All services' : r.service}</td>
                <td>{r.ruleType}</td>
                <td>{describe(r)}</td>
                <td><span className={`badge ${r.severity}`}>{r.severity}</span></td>
                <td>{r.cooldownMinutes} min</td>
                <td>{r.enabled ? 'Yes' : 'No'}</td>
                {isAdmin && (
                  <td className="actions">
                    <button className="small secondary" onClick={() => toggle(r)}>
                      {r.enabled ? 'Disable' : 'Enable'}
                    </button>
                    <button className="small danger" onClick={() => remove(r)}>Delete</button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {isAdmin ? (
        <form className="card rule-form" onSubmit={create}>
          <h3>Add a rule</h3>
          <div className="grid">
            <label>Name<input value={form.name} onChange={set('name')} required maxLength={100} /></label>
            <label>Service (* = all)<input value={form.service} onChange={set('service')} /></label>
            <label>Type
              <select value={form.ruleType} onChange={set('ruleType')}>
                <option value="THRESHOLD">Threshold</option>
                <option value="SPIKE">Spike</option>
              </select>
            </label>
            <label>Minimum errors<input type="number" min="1" value={form.minErrors} onChange={set('minErrors')} /></label>
            <label>Window (10-600 s)<input type="number" min="10" max="600" value={form.windowSeconds} onChange={set('windowSeconds')} /></label>
            {form.ruleType === 'SPIKE' && (
              <label>Spike multiplier (2-100)<input type="number" min="2" max="100" value={form.spikeMultiplier} onChange={set('spikeMultiplier')} /></label>
            )}
            <label>Severity
              <select value={form.severity} onChange={set('severity')}>
                <option>LOW</option><option>MEDIUM</option><option>HIGH</option><option>CRITICAL</option>
              </select>
            </label>
            <label>Cooldown (1-1440 min)<input type="number" min="1" max="1440" value={form.cooldownMinutes} onChange={set('cooldownMinutes')} /></label>
          </div>
          <button type="submit">Create rule</button>
        </form>
      ) : (
        <p className="muted">Only admins can change rules.</p>
      )}
    </div>
  );
}