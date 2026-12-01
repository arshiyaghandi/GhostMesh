import {
  AlertItem,
  AnomalyItem,
  AuthResponse,
  DashboardSummary,
  IncidentItem,
  MonitoredService,
  RiskAssessment,
  TopologyGraphData
} from '../types';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
const WS_BASE = import.meta.env.VITE_WS_BASE_URL || 'ws://localhost:8080';

async function request<T>(path: string, token: string | null, options: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string> | undefined)
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `HTTP ${res.status}`);
  }
  return res.json() as Promise<T>;
}

export const api = {
  login: (email: string, password: string) =>
    request<AuthResponse>('/api/v1/auth/login', null, {
      method: 'POST',
      body: JSON.stringify({ email, password })
    }),

  getSummary: (token: string) => request<DashboardSummary>('/api/v1/dashboard/summary', token),
  getServices: (token: string) => request<MonitoredService[]>('/api/v1/services', token),
  getTopology: (token: string) => request<TopologyGraphData>('/api/v1/topology', token),
  getAnomalies: (token: string) => request<AnomalyItem[]>('/api/v1/anomalies', token),
  getRiskAssessments: (token: string) => request<RiskAssessment[]>('/api/v1/risk-assessments', token),
  getIncidents: (token: string) => request<IncidentItem[]>('/api/v1/incidents', token),
  resolveIncident: (token: string, id: string) =>
    request<IncidentItem>(`/api/v1/incidents/${id}/resolve`, token, { method: 'POST' }),
  getAlerts: (token: string) => request<AlertItem[]>('/api/v1/alerts', token),
  acknowledgeAlert: (token: string, id: string) =>
    request<AlertItem>(`/api/v1/alerts/${id}/acknowledge`, token, { method: 'POST' }),
  resolveAlert: (token: string, id: string) =>
    request<AlertItem>(`/api/v1/alerts/${id}/resolve`, token, { method: 'POST' }),

  connectWebSocket: (token: string, onEvent: (msg: { type: string; payload?: unknown }) => void) => {
    const ws = new WebSocket(`${WS_BASE}/ws/events?token=${encodeURIComponent(token)}`);
    ws.onmessage = (ev) => {
      try {
        onEvent(JSON.parse(ev.data));
      } catch {
        // ignore malformed frames
      }
    };
    return ws;
  }
};
