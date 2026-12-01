export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  userId: string;
  organizationId: string;
  email: string;
  role: string;
}

export interface DashboardSummary {
  totalServices: number;
  degradedServices: number;
  openAlerts: number;
  openIncidents: number;
  recentAnomalies: number;
  maxRiskScore: number;
  generatedAt: string;
}

export interface MonitoredService {
  id: string;
  serviceName: string;
  displayName: string;
  language: string;
  ownerTeam?: string;
  healthStatus: string;
  riskScore: number;
  lastSeenAt?: string;
}

export interface TopologyNode {
  id: string;
  label: string;
  healthStatus: string;
  riskScore: number;
  language: string;
}

export interface TopologyEdge {
  id: string;
  source: string;
  target: string;
  protocol: string;
  callCount: number;
  avgLatencyMs: number;
  errorRate: number;
}

export interface TopologyGraphData {
  nodes: TopologyNode[];
  edges: TopologyEdge[];
}

export interface AnomalyItem {
  id: string;
  serviceName: string;
  metricName: string;
  strategyName: string;
  observedValue: number;
  baselineValue: number;
  deviationScore: number;
  riskScore: number;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  explanation: string;
  detectedAt: string;
}

export interface RiskAssessment {
  id: string;
  serviceName: string;
  riskScore: number;
  riskLevel: string;
  contributingSignals: string;
  summary: string;
  assessedAt: string;
}

export interface IncidentItem {
  id: string;
  title: string;
  summary: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  status: string;
  primaryRootCauseService?: string;
  confidenceScore: number;
  affectedServices: string;
  evidence: string;
  recommendedActions: string;
  createdAt: string;
  resolvedAt?: string;
}

export interface AlertItem {
  id: string;
  serviceName: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  status: string;
  title: string;
  message: string;
  fingerprint: string;
  createdAt: string;
  acknowledgedAt?: string;
  resolvedAt?: string;
}
