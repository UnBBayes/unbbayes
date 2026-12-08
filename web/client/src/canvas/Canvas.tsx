// The network canvas (issue #795, phase 2 slice 4 of #764). It draws the store's view of the
// network with React Flow and turns gestures into ops sent through NetworkStore.edit, so they
// show at once and roll back if the service refuses them. Clicking a state enters evidence (#798).

import '@xyflow/react/style.css';
import './canvas.css';

import {
  Background,
  Controls,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
  type Connection,
  type Edge as FlowEdge,
  type EdgeChangeset,
  type NodeChangeset,
  type OnDelete,
  type OnNodeDrag,
} from '@xyflow/react';
import { useCallback, useEffect, useMemo, useRef, useState, type MouseEvent } from 'react';

import { exportUrl } from '../api';
import type { Messages } from '../i18n';
import { NodePanel } from '../panel/NodePanel';
import { ThemeToggle } from '../theme/ThemeToggle';
import type { NetworkStore } from '../protocol/store';
import { BeliefNode } from './BeliefNode';
import { EvidenceContext, type EvidenceHandler } from './evidence';
import {
  asOne,
  clearAllOp,
  deleteOps,
  evidenceOp,
  freeName,
  moveOps,
  toFlowEdges,
  toFlowNodes,
  wouldCycle,
  type BeliefFlowNode,
  type CanvasOp,
} from './graph';
import { useNetwork } from './useNetwork';

const nodeTypes = { belief: BeliefNode };
const deleteKeys = ['Backspace', 'Delete'];
/**
 * The core keeps a node's x and y as its centre (as the desktop draws it), so React Flow places
 * nodes by their centre too: a drop's position and a double-click point are centres.
 */
export const nodeOrigin: [number, number] = [0.5, 0.5];

export interface CanvasProps {
  store: NetworkStore;
  messages: Messages;
  /** Zoom to fit the network when it first shows (default true; tests turn it off for a 1:1 view). */
  fitView?: boolean;
}

export function Canvas(props: CanvasProps) {
  return (
    <ReactFlowProvider>
      <Flow {...props} />
    </ReactFlowProvider>
  );
}

function Flow({ store, messages, fitView = true }: CanvasProps) {
  const { doc, beliefs, stale, status, rejection } = useNetwork(store);
  const flow = useReactFlow();
  const [nodes, setNodes] = useState<BeliefFlowNode[]>([]);
  const [edges, setEdges] = useState<FlowEdge[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  /** A node just renamed from the panel: select it under its new name once it shows. */
  const renamed = useRef<string | null>(null);

  // the store is the source of truth; local state only adds selection and drags in progress
  useEffect(() => {
    if (doc) {
      setNodes((previous) => {
        const next = toFlowNodes(doc, beliefs, stale, previous);
        const name = renamed.current;
        if (name && next.some((n) => n.id === name)) {
          renamed.current = null;
          return next.map((n) => (n.id === name ? { ...n, selected: true } : n));
        }
        return next;
      });
      setEdges((previous) => toFlowEdges(doc, previous));
    }
  }, [doc, beliefs, stale]);

  useEffect(() => {
    if (rejection) {
      setNotice(messages.rejected(rejection.action, rejection.error.message));
    }
  }, [rejection, messages]);

  const send = useCallback(
    (op: CanvasOp | null) => {
      if (op) {
        setNotice(null);
        void store.edit(op.action, op.args);
      }
    },
    [store],
  );

  const onNodesChange = useCallback((changes: NodeChangeset<BeliefFlowNode>) => setNodes((n) => changes.applyTo(n)), []);
  const onEdgesChange = useCallback((changes: EdgeChangeset<FlowEdge>) => setEdges((e) => changes.applyTo(e)), []);

  const isValidConnection = useCallback(
    (c: FlowEdge | Connection) => !!doc && !!c.source && !!c.target && !wouldCycle(doc, c.source, c.target),
    [doc],
  );

  const onConnect = useCallback(
    (c: Connection) => {
      if (!doc || !c.source || !c.target) {
        return;
      }
      if (wouldCycle(doc, c.source, c.target)) {
        setNotice(messages.cycle(c.source, c.target));
        return;
      }
      if (!doc.edges.some((e) => e.from === c.source && e.to === c.target)) {
        send({ action: 'add_edge', args: { from: c.source, to: c.target } });
      }
    },
    [doc, messages, send],
  );

  const onDelete: OnDelete<BeliefFlowNode, FlowEdge> = useCallback(
    ({ nodes: gone, edges: cut }) => {
      const ops = deleteOps(
        gone.map((n) => n.id),
        cut.map((e) => ({ from: e.source, to: e.target })),
      );
      send(asOne(ops, messages.deleteStep));
    },
    [messages, send],
  );

  const onNodeDragStop: OnNodeDrag<BeliefFlowNode> = useCallback(
    (_event, _node, dropped) => {
      if (doc) {
        send(asOne(moveOps(doc, dropped), messages.moveStep));
      }
    },
    [doc, messages, send],
  );

  const onDoubleClick = useCallback(
    (event: MouseEvent<HTMLDivElement>) => {
      // only on empty canvas: not on a node, an arc, a handle or the controls
      const target = event.target as Element;
      if (!doc || !target.closest?.('.react-flow') || target.closest('.react-flow__node, .react-flow__edge, .react-flow__handle, .react-flow__panel')) {
        return;
      }
      const at = flow.screenToFlowPosition({ x: event.clientX, y: event.clientY });
      send({
        action: 'add_node',
        args: { name: freeName(doc, messages.newNodeBase), states: messages.newNodeStates, x: Math.round(at.x), y: Math.round(at.y) },
      });
    },
    [doc, flow, messages, send],
  );

  const selected = nodes.filter((n) => n.selected);
  const onRenamed = useCallback((name: string) => {
    renamed.current = name;
  }, []);

  const onState = useCallback(
    (node: string, state: string) => {
      if (doc) {
        send(evidenceOp(doc, node, state));
      }
    },
    [doc, send],
  );

  const evidence: EvidenceHandler = useMemo(
    () => ({ onState, enabled: status !== 'closed', messages }),
    [onState, status, messages],
  );

  const clearAll = doc ? clearAllOp(doc) : null;
  // what the beliefs say about the evidence, only when they are for the network shown
  const beliefsError = !stale && beliefs?.error ? messages.beliefsError(beliefs.error.message) : null;
  const pEvidence =
    !stale && doc && Object.keys(doc.evidence).length > 0 && typeof beliefs?.probabilityOfEvidence === 'number'
      ? messages.probabilityOfEvidence(beliefs.probabilityOfEvidence)
      : null;

  const statusText = status === 'ready' ? messages.statusReady : status === 'closed' ? messages.statusClosed : messages.statusConnecting;

  return (
    <div className="editor">
      <div className="editor-bar">
        <h1>{doc?.name ?? messages.title}</h1>
        <span role="status">{statusText}</span>
        <span className="editor-hint">{messages.canvasHint}</span>
        {pEvidence && <span className="editor-pe">{pEvidence}</span>}
        {stale && doc && <span className="editor-updating">{messages.updating}</span>}
        <button type="button" disabled={!clearAll || status === 'closed'} onClick={() => send(clearAll)}>
          {messages.clearEvidence}
        </button>
        {doc && (
          <span className="editor-export" title={messages.exportHint}>
            <a href={exportUrl(doc.networkId, 'net')} download>
              {messages.exportNet}
            </a>
            <a href={exportUrl(doc.networkId, 'xml')} download>
              {messages.exportXml}
            </a>
          </span>
        )}
        <ThemeToggle messages={messages} />
        {(notice ?? beliefsError) && (
          <span role="alert" className="editor-notice">
            {notice ?? beliefsError}
          </span>
        )}
      </div>
      <div className="editor-body">
        <div className="canvas" aria-label={messages.canvasLabel} onDoubleClick={onDoubleClick}>
        <EvidenceContext value={evidence}>
          <ReactFlow<BeliefFlowNode, FlowEdge>
            nodes={nodes}
            edges={edges}
            nodeTypes={nodeTypes}
            onNodesChange={onNodesChange}
            onEdgesChange={onEdgesChange}
            onConnect={onConnect}
            isValidConnection={isValidConnection}
            onDelete={onDelete}
            onNodeDragStop={onNodeDragStop}
            deleteKeyCode={deleteKeys}
            nodeOrigin={nodeOrigin}
            zoomOnDoubleClick={false}
            nodesConnectable={status !== 'closed'}
            fitView={fitView}
          >
            <Background />
            <Controls />
          </ReactFlow>
        </EvidenceContext>
        </div>
        {selected.length === 1 && <NodePanel store={store} messages={messages} node={selected[0].id} onRenamed={onRenamed} />}
      </div>
    </div>
  );
}
