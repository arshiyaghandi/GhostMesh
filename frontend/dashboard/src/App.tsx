import { FormEvent, useCallback, useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  Bell,
  CheckCircle2,
  GitFork,
  LogOut,
  RefreshCw,
  Server,
  ShieldAlert,
  TrendingUp
} from 'lucide-react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { api } from './api/client';
import { TopologyGraph } from './components/TopologyGraph';
import {
  AlertItem,
  AnomalyItem,
  DashboardSummary,
  IncidentItem,
  MonitoredService,
  RiskAssessment,
  TopologyGraphData
} from './types';

type TabKey = 'overview' | 'services' | 'topology' | 'anomalies' | 'incidents' | 'alerts' | 'risk';

export default function App() {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem('ghostmesh_token'));
  const [email, setEmail] = useState('admin@ghostmesh.io');
  const [password, setPassword] = useState('ghostmesh-admin');
  const [authError, setAuthError] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<TabKey>('overview');

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [wsConnected, setWsConnected] = useState(false);

  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [services, setServices] = useState<MonitoredService[]>([]);
  const [topology, setTopology] = useState<TopologyGraphData>({ nodes: [], edges: [] });
  const [anomalies, setAnomalies] = useState<AnomalyItem[]>([]);
  const [incidents, setIncidents] = useState<IncidentItem[]>([]);
  const [alerts, setAlerts] = useState<AlertItem[]>([]);
  const [risks, setRisks] = useState<RiskAssessment[]>([]);

  const loadAll = useCallback(async (authToken: string) => {
    setLoading(true);
    setError(null);
    try {
      const [s, svcs, topo, anom, inc, al, rk] = await Promise.all([
        api.getSummary(authToken),
        api.getServices(authToken),
        api.getTopology(authToken),
        api.getAnomalies(authToken),
        api.getIncidents(authToken),
        api.getAlerts(authToken),
        api.getRiskAssessments(authToken)
      ]);
      setSummary(s);
      setServices(svcs);
      setTopology(topo);
      setAnomalies(anom);
      setIncidents(inc);
      setAlerts(al);
      setRisks(rk);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load observability data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!token) return;
    loadAll(token);
    const ws = api.connectWebSocket(token, (msg) => {
      if (msg.type && msg.type !== 'HEARTBEAT') {
        loadAll(token);
      }
    });
    ws.onopen = () => setWsConnected(true);
    ws.onclose = () => setWsConnected(false);
    return () => ws.close();
  }, [token, loadAll]);

  async function handleLogin(e: FormEvent) {
    e.preventDefault();
    setAuthError(null);
    try {
      const res = await api.login(email, password);
      localStorage.setItem('ghostmesh_token', res.accessToken);
      setToken(res.accessToken);
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Authentication failed');
    }
  }

  function handleLogout() {
    localStorage.removeItem('ghostmesh_token');
    setToken(null);
  }

  if (!token) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#090d16] p-4">
        <form
          onSubmit={handleLogin}
          className="w-full max-w-md rounded-2xl border border-slate-800 bg-slate-900/90 p-8 shadow-2xl"
        >
          <div className="mb-6 flex items-center gap-3">
            <div className="rounded-lg bg-sky-500/15 p-2.5 text-sky-400">
              <Activity className="h-6 w-6" />
            </div>
            <div>
              <h1 className="text-xl font-bold text-white">GhostMesh</h1>
              <p className="text-xs text-slate-400">Explainable Predictive Observability</p>
            </div>
          </div>

          {authError && (
            <div className="mb-4 rounded-lg border border-red-500/40 bg-red-500/10 p-3 text-xs text-red-300">
              {authError}
            </div>
          )}

          <label className="mb-1 block text-xs font-medium text-slate-300">Email</label>
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            className="mb-4 w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-sky-500"
          />

          <label className="mb-1 block text-xs font-medium text-slate-300">Password</label>
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            className="mb-6 w-full rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white outline-none focus:border-sky-500"
          />

          <button
            type="submit"
            className="w-full rounded-lg bg-sky-500 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-sky-400"
          >
            Sign In to Console
          </button>
        </form>
      </div>
    );
  }

  const tabs: { key: TabKey; label: string; icon: JSX.Element }[] = [
    { key: 'overview', label: 'Overview', icon: <Activity className="h-4 w-4" /> },
    { key: 'services', label: 'Services', icon: <Server className="h-4 w-4" /> },
    { key: 'topology', label: 'Dependency Graph', icon: <GitFork className="h-4 w-4" /> },
    { key: 'anomalies', label: 'Anomaly Explorer', icon: <TrendingUp className="h-4 w-4" /> },
    { key: 'incidents', label: 'Incidents & RCA', icon: <ShieldAlert className="h-4 w-4" /> },
    { key: 'alerts', label: 'Alerts', icon: <Bell className="h-4 w-4" /> },
    { key: 'risk', label: 'Risk Assessments', icon: <AlertTriangle className="h-4 w-4" /> }
  ];

  return (
    <div className="min-h-screen bg-[#090d16] text-slate-100">
      <header className="border-b border-slate-800 bg-slate-950/80 px-6 py-3.5 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between">
          <div className="flex items-center gap-3">
            <Activity className="h-6 w-6 text-sky-400" />
            <span className="text-lg font-bold tracking-tight">GhostMesh</span>
            <span
              className={`ml-2 inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-medium ${
                wsConnected ? 'bg-emerald-500/15 text-emerald-400' : 'bg-slate-800 text-slate-400'
              }`}
            >
              <span className={`h-1.5 w-1.5 rounded-full ${wsConnected ? 'bg-emerald-400' : 'bg-slate-500'}`} />
              {wsConnected ? 'Live Stream' : 'Polling'}
            </span>
          </div>
          <div className="flex items-center gap-3">
            <button
              onClick={() => loadAll(token)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-3 py-1.5 text-xs text-slate-300 hover:bg-slate-800"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
            <button
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 px-3 py-1.5 text-xs text-slate-300 hover:bg-slate-800"
            >
              <LogOut className="h-3.5 w-3.5" />
              Sign Out
            </button>
          </div>
        </div>
      </header>

      <nav className="border-b border-slate-800/80 bg-slate-900/40 px-6">
        <div className="mx-auto flex max-w-7xl gap-1 overflow-x-auto py-2">
          {tabs.map((t) => (
            <button
              key={t.key}
              onClick={() => setActiveTab(t.key)}
              className={`inline-flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-medium transition ${
                activeTab === t.key
                  ? 'bg-sky-500/15 text-sky-400'
                  : 'text-slate-400 hover:bg-slate-800/60 hover:text-slate-200'
              }`}
            >
              {t.icon}
              {t.label}
            </button>
          ))}
        </div>
      </nav>

      <main className="mx-auto max-w-7xl p-6">
        {error && (
          <div className="mb-6 rounded-xl border border-red-500/40 bg-red-500/10 p-4 text-sm text-red-300">
            Error loading data: {error}
          </div>
        )}

        {activeTab === 'overview' && (
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-4 md:grid-cols-5">
              <KpiCard label="Monitored Services" value={summary?.totalServices ?? 0} />
              <KpiCard label="Degraded Services" value={summary?.degradedServices ?? 0} highlight={Boolean(summary?.degradedServices)} />
              <KpiCard label="Open Incidents" value={summary?.openIncidents ?? 0} highlight={Boolean(summary?.openIncidents)} />
              <KpiCard label="Open Alerts" value={summary?.openAlerts ?? 0} highlight={Boolean(summary?.openAlerts)} />
              <KpiCard label="Peak Risk Score" value={summary ? summary.maxRiskScore.toFixed(1) : '0.0'} />
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              <div className="rounded-xl border border-slate-800 bg-slate-900/50 p-5">
                <h2 className="mb-4 text-sm font-semibold text-slate-200">Service Risk Posture</h2>
                {services.length === 0 ? (
                  <EmptyState text="No monitored services registered yet." />
                ) : (
                  <div className="h-64">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={services}>
                        <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                        <XAxis dataKey="serviceName" stroke="#94a3b8" fontSize={12} />
                        <YAxis stroke="#94a3b8" fontSize={12} domain={[0, 100]} />
                        <Tooltip contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155' }} />
                        <Bar dataKey="riskScore" fill="#38bdf8" radius={[6, 6, 0, 0]} />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </div>

              <div className="rounded-xl border border-slate-800 bg-slate-900/50 p-5">
                <h2 className="mb-4 text-sm font-semibold text-slate-200">Latest Root-Cause Incidents</h2>
                {incidents.length === 0 ? (
                  <EmptyState text="No active or historical incidents." />
                ) : (
                  <div className="space-y-3">
                    {incidents.slice(0, 4).map((inc) => (
                      <div key={inc.id} className="rounded-lg border border-slate-800 bg-slate-950/70 p-3.5">
                        <div className="flex items-center justify-between">
                          <span className="text-xs font-semibold text-slate-100">{inc.title}</span>
                          <SeverityBadge severity={inc.severity} />
                        </div>
                        <p className="mt-1 text-xs text-slate-400">{inc.summary}</p>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'services' && (
          <Panel title="Monitored Services">
            {services.length === 0 ? (
              <EmptyState text="No services discovered yet." />
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-800 text-slate-400">
                    <tr>
                      <th className="py-2.5 pr-4">Service</th>
                      <th className="py-2.5 pr-4">Health</th>
                      <th className="py-2.5 pr-4">Risk Score</th>
                      <th className="py-2.5 pr-4">Language</th>
                      <th className="py-2.5">Last Seen (UTC)</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {services.map((s) => (
                      <tr key={s.id}>
                        <td className="py-3 pr-4 font-medium text-slate-100">{s.serviceName}</td>
                        <td className="py-3 pr-4">{s.healthStatus}</td>
                        <td className="py-3 pr-4">{s.riskScore.toFixed(1)}</td>
                        <td className="py-3 pr-4 text-slate-400">{s.language}</td>
                        <td className="py-3 text-slate-400">{s.lastSeenAt ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Panel>
        )}

        {activeTab === 'topology' && (
          <Panel title="Service Dependency Graph">
            <TopologyGraph data={topology} />
          </Panel>
        )}

        {activeTab === 'anomalies' && (
          <Panel title="Anomaly Explorer">
            {anomalies.length === 0 ? (
              <EmptyState text="No statistical anomalies detected." />
            ) : (
              <div className="space-y-3">
                {anomalies.map((a) => (
                  <div key={a.id} className="rounded-lg border border-slate-800 bg-slate-950/70 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="text-xs font-semibold text-slate-100">
                        {a.serviceName} • {a.metricName} ({a.strategyName})
                      </div>
                      <SeverityBadge severity={a.severity} />
                    </div>
                    <p className="mt-1.5 text-xs text-slate-300">{a.explanation}</p>
                    <div className="mt-2 text-[11px] text-slate-400">
                      Observed: {a.observedValue.toFixed(2)} | Baseline: {a.baselineValue.toFixed(2)} | Risk:{' '}
                      {a.riskScore.toFixed(1)} | {a.detectedAt}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Panel>
        )}

        {activeTab === 'incidents' && (
          <Panel title="Incident Timeline & Root-Cause Evidence">
            {incidents.length === 0 ? (
              <EmptyState text="No incidents recorded." />
            ) : (
              <div className="space-y-4">
                {incidents.map((inc) => (
                  <div key={inc.id} className="rounded-xl border border-slate-800 bg-slate-950/70 p-5">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <h3 className="text-sm font-semibold text-white">{inc.title}</h3>
                        <p className="mt-1 text-xs text-slate-400">{inc.summary}</p>
                      </div>
                      <div className="flex items-center gap-2">
                        <SeverityBadge severity={inc.severity} />
                        {inc.status !== 'RESOLVED' ? (
                          <button
                            onClick={() => api.resolveIncident(token, inc.id).then(() => loadAll(token))}
                            className="rounded-md bg-emerald-500/15 px-2.5 py-1 text-xs font-medium text-emerald-400 hover:bg-emerald-500/25"
                          >
                            Resolve
                          </button>
                        ) : (
                          <span className="inline-flex items-center gap-1 text-xs text-emerald-400">
                            <CheckCircle2 className="h-3.5 w-3.5" /> Resolved
                          </span>
                        )}
                      </div>
                    </div>
                    <div className="mt-3 grid gap-3 md:grid-cols-2">
                      <div className="rounded-lg border border-slate-800/80 bg-slate-900/50 p-3">
                        <div className="mb-1 text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                          Supporting Evidence
                        </div>
                        <pre className="whitespace-pre-wrap text-xs text-slate-300">{inc.evidence}</pre>
                      </div>
                      <div className="rounded-lg border border-slate-800/80 bg-slate-900/50 p-3">
                        <div className="mb-1 text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                          Recommended Next Steps
                        </div>
                        <pre className="whitespace-pre-wrap text-xs text-sky-300">{inc.recommendedActions}</pre>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Panel>
        )}

        {activeTab === 'alerts' && (
          <Panel title="Alert Management">
            {alerts.length === 0 ? (
              <EmptyState text="No alerts generated." />
            ) : (
              <div className="space-y-3">
                {alerts.map((al) => (
                  <div key={al.id} className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-800 bg-slate-950/70 p-4">
                    <div>
                      <div className="flex items-center gap-2">
                        <SeverityBadge severity={al.severity} />
                        <span className="text-xs font-semibold text-white">{al.title}</span>
                        <span className="rounded bg-slate-800 px-2 py-0.5 text-[10px] text-slate-300">{al.status}</span>
                      </div>
                      <p className="mt-1 text-xs text-slate-400">{al.message}</p>
                    </div>
                    <div className="flex items-center gap-2">
                      {al.status === 'OPEN' && (
                        <button
                          onClick={() => api.acknowledgeAlert(token, al.id).then(() => loadAll(token))}
                          className="rounded-md border border-amber-500/40 px-2.5 py-1 text-xs text-amber-300 hover:bg-amber-500/10"
                        >
                          Acknowledge
                        </button>
                      )}
                      {al.status !== 'RESOLVED' && (
                        <button
                          onClick={() => api.resolveAlert(token, al.id).then(() => loadAll(token))}
                          className="rounded-md border border-emerald-500/40 px-2.5 py-1 text-xs text-emerald-300 hover:bg-emerald-500/10"
                        >
                          Resolve
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Panel>
        )}

        {activeTab === 'risk' && (
          <Panel title="Risk Assessment Details">
            {risks.length === 0 ? (
              <EmptyState text="No risk assessments recorded yet." />
            ) : (
              <div className="space-y-3">
                {risks.map((r) => (
                  <div key={r.id} className="rounded-lg border border-slate-800 bg-slate-950/70 p-4">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold text-white">
                        {r.serviceName} — {r.contributingSignals}
                      </span>
                      <span className="text-xs font-semibold text-sky-400">
                        Risk {r.riskScore.toFixed(1)} ({r.riskLevel})
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-slate-400">{r.summary}</p>
                  </div>
                ))}
              </div>
            )}
          </Panel>
        )}
      </main>
    </div>
  );
}

function KpiCard({ label, value, highlight = false }: { label: string; value: number | string; highlight?: boolean }) {
  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900/60 p-4">
      <div className="text-xs text-slate-400">{label}</div>
      <div className={`mt-1.5 text-2xl font-bold ${highlight ? 'text-amber-400' : 'text-white'}`}>{value}</div>
    </div>
  );
}

function Panel({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900/50 p-5">
      <h2 className="mb-4 text-sm font-semibold text-slate-200">{title}</h2>
      {children}
    </div>
  );
}

function EmptyState({ text }: { text: string }) {
  return <div className="py-10 text-center text-xs text-slate-500">{text}</div>;
}

function SeverityBadge({ severity }: { severity: 'INFO' | 'WARNING' | 'CRITICAL' }) {
  const cls =
    severity === 'CRITICAL'
      ? 'bg-red-500/15 text-red-400 border-red-500/30'
      : severity === 'WARNING'
      ? 'bg-amber-500/15 text-amber-400 border-amber-500/30'
      : 'bg-sky-500/15 text-sky-400 border-sky-500/30';
  return <span className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold ${cls}`}>{severity}</span>;
}
