import ReactFlow, { Background, Controls, Edge, Node, MarkerType } from 'reactflow';
import 'reactflow/dist/style.css';
import { TopologyGraphData } from '../types';

interface Props {
  data: TopologyGraphData;
}

export function TopologyGraph({ data }: Props) {
  if (!data.nodes.length) {
    return (
      <div className="flex h-80 items-center justify-center rounded-xl border border-slate-800 bg-slate-900/40 text-sm text-slate-400">
        No service topology edges observed yet. Start traffic on the simulator or send OTLP traces.
      </div>
    );
  }

  const nodes: Node[] = data.nodes.map((n, idx) => {
    const color =
      n.healthStatus === 'CRITICAL'
        ? '#ef4444'
        : n.healthStatus === 'DEGRADED'
        ? '#f59e0b'
        : '#10b981';

    return {
      id: n.id,
      position: { x: 100 + (idx % 3) * 260, y: 70 + Math.floor(idx / 3) * 140 },
      data: {
        label: (
          <div className="text-left">
            <div className="text-xs font-semibold text-slate-100">{n.label}</div>
            <div className="mt-0.5 text-[11px] text-slate-400">
              {n.healthStatus} • Risk {n.riskScore.toFixed(1)}
            </div>
          </div>
        )
      },
      style: {
        background: '#0f172a',
        border: `2px solid ${color}`,
        borderRadius: '10px',
        padding: '10px 14px',
        color: '#f8fafc',
        minWidth: 180
      }
    };
  });

  const edges: Edge[] = data.edges.map((e) => ({
    id: e.id,
    source: e.source,
    target: e.target,
    animated: e.errorRate > 0.05 || e.avgLatencyMs > 250,
    label: `${e.avgLatencyMs.toFixed(0)}ms (${(e.errorRate * 100).toFixed(1)}% err)`,
    labelStyle: { fill: '#cbd5e1', fontSize: 10 },
    labelBgStyle: { fill: '#0f172a' },
    style: { stroke: e.errorRate > 0.05 ? '#ef4444' : '#38bdf8', strokeWidth: 2 },
    markerEnd: { type: MarkerType.ArrowClosed, color: e.errorRate > 0.05 ? '#ef4444' : '#38bdf8' }
  }));

  return (
    <div className="h-[420px] w-full overflow-hidden rounded-xl border border-slate-800 bg-slate-950">
      <ReactFlow nodes={nodes} edges={edges} fitView>
        <Background color="#1e293b" gap={20} />
        <Controls />
      </ReactFlow>
    </div>
  );
}
