// The network canvas (issue #795, phase 2 slice 4 of #764). It draws the store's view of the
// network with React Flow and turns gestures into ops sent through NetworkStore.edit, so they
// show at once and roll back if the service refuses them. Clicking a state enters evidence (#798).

import '@xyflow/react/style.css';
import './canvas.css';

import {
  Background,
  BackgroundVariant,
  MiniMap,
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
import { layoutNetwork, type Layouter } from '../layout/runLayout';
import type { Messages } from '../i18n';
import { EvidencePanel } from '../evidence/EvidencePanel';
import { SoftEvidenceDialog } from '../evidence/SoftEvidenceDialog';
import { NodePanel } from '../panel/NodePanel';
import '../shell/shell.css';

import { Icon } from '../shell/Icon';
import { StatusBar, ToolRail, TopBar } from '../shell/Shell';
import type { NetworkStore } from '../protocol/store';
import { BeliefNode, HighlightContext, NodeViewContext, type NodeView } from './BeliefNode';
import { AnalysisPanel } from '../analysis/AnalysisPanel';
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

type Tool = 'select' | 'chance';

const VIEW_KEY = 'unbbayes.nodeView';

function loadView(): NodeView {
  try {
    return localStorage.getItem(VIEW_KEY) === 'compact' ? 'compact' : 'beliefs';
  } catch {
    return 'beliefs';
  }
}

function saveView(view: NodeView) {
  try {
    localStorage.setItem(VIEW_KEY, view);
  } catch {
    // storage blocked: the view still changes, it is just not kept
  }
}

export interface CanvasProps {
  store: NetworkStore;
  messages: Messages;
  /** Zoom to fit the network when it first shows (default true; tests turn it off for a 1:1 view). */
  fitView?: boolean;
  /** For tests: how the Auto layout button computes positions (default: ELK in a worker). */
  layouter?: Layouter;
}

export function Canvas(props: CanvasProps) {
  return (
    <ReactFlowProvider>
      <Flow {...props} />
    </ReactFlowProvider>
  );
}

const LEFT_PANEL_KEY = 'unbbayes.leftPanel';

/** The evidence panel is open unless it was closed (kept per browser). */
function loadLeftPanel(): boolean {
  try {
    return localStorage.getItem(LEFT_PANEL_KEY) !== 'closed';
  } catch {
    return true;
  }
}

function saveLeftPanel(open: boolean) {
  try {
    localStorage.setItem(LEFT_PANEL_KEY, open ? 'open' : 'closed');
  } catch {
    // private mode: the choice lasts until the page closes
  }
}

function Flow({ store, messages, fitView = true, layouter }: CanvasProps) {
  const { doc, beliefs, stale, status, rejection, history } = useNetwork(store);
  const flow = useReactFlow();
  const [nodes, setNodes] = useState<BeliefFlowNode[]>([]);
  const [edges, setEdges] = useState<FlowEdge[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  /** A node just renamed from the panel: select it under its new name once it shows. */
  const renamed = useRef<string | null>(null);
  /** The rail's tool: with 'chance', the next click on the empty canvas places a node. */
  const [tool, setTool] = useState<Tool>('select');
  const [view, setView] = useState<NodeView>(loadView);
  const [leftPanel, setLeftPanel] = useState<boolean>(loadLeftPanel);
  const toggleLeftPanel = useCallback(() => {
    setLeftPanel((open) => {
      saveLeftPanel(!open);
      return !open;
    });
  }, []);
  const chooseView = useCallback((next: NodeView) => {
    setView(next);
    saveView(next);
  }, []);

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

  const addNodeAt = useCallback(
    (clientX: number, clientY: number) => {
      if (!doc) {
        return;
      }
      const at = flow.screenToFlowPosition({ x: clientX, y: clientY });
      send({
        action: 'add_node',
        args: { name: freeName(doc, messages.newNodeBase), states: messages.newNodeStates, x: Math.round(at.x), y: Math.round(at.y) },
      });
    },
    [doc, flow, messages, send],
  );

  const onDoubleClick = useCallback(
    (event: MouseEvent<HTMLDivElement>) => {
      // only on empty canvas: not on a node, an arc, a handle or the controls
      const target = event.target as Element;
      if (!doc || !target.closest?.('.react-flow') || target.closest('.react-flow__node, .react-flow__edge, .react-flow__handle, .react-flow__panel')) {
        return;
      }
      addNodeAt(event.clientX, event.clientY);
    },
    [doc, addNodeAt],
  );

  const onPaneClick = useCallback(
    (event: MouseEvent) => {
      if (tool === 'chance') {
        if (status !== 'closed') {
          addNodeAt(event.clientX, event.clientY);
        }
        setTool('select');
      }
    },
    [tool, status, addNodeAt],
  );

  // the chance tool needs a network and a connection, as its rail button does
  const canPlace = !!doc && status !== 'closed';

  const canEdit = status !== 'closed';
  const undo = useCallback(
    (again: boolean) => {
      if (!canEdit) {
        return;
      }
      setNotice(null);
      const problem = again ? store.redo() : store.undo();
      if (problem?.kind === 'changed') {
        setNotice(messages.undoChanged(problem.node));
      }
    },
    [store, messages, canEdit],
  );

  // an edit that can't be taken back emptied the undo stack: say so once
  const resets = useRef(history.resets);
  useEffect(() => {
    if (history.resets !== resets.current) {
      resets.current = history.resets;
      setNotice(messages.undoReset);
    }
  }, [history.resets, messages]);

  const [layingOut, setLayingOut] = useState(false);
  /** Lays the network out with ELK and sends it as one step (#903), then fits it on screen. */
  const autoLayout = useCallback(async () => {
    if (!doc || layingOut) {
      return;
    }
    setLayingOut(true);
    try {
      const measured = new Map(flow.getNodes().map((n) => [n.id, n.measured]));
      const op = await layoutNetwork(
        doc.nodes.map((n) => ({ name: n.name, x: n.x, y: n.y, width: measured.get(n.name)?.width, height: measured.get(n.name)?.height })),
        doc.edges,
        layouter,
      );
      if (op) {
        send({ action: op.action, args: { ...op.args, name: messages.layoutStep } });
        requestAnimationFrame(() => void flow.fitView({ padding: 0.2, duration: 200 }));
      }
    } catch (error) {
      setNotice(messages.layoutFailed(error instanceof Error ? error.message : String(error)));
    } finally {
      setLayingOut(false);
    }
  }, [doc, flow, layingOut, layouter, messages, send]);

  // V and N pick the tool, L lays out, Escape goes back to select; ⌘Z / Ctrl+Z undo,
  // ⇧⌘Z / Ctrl+Y redo. Not while typing, where the field keeps its own undo.
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      if (target?.closest?.('input, textarea, select, [contenteditable="true"]')) {
        return;
      }
      const key = event.key.toLowerCase();
      if ((event.metaKey || event.ctrlKey) && !event.altKey && (key === 'z' || (key === 'y' && event.ctrlKey))) {
        event.preventDefault();
        undo(key === 'y' || event.shiftKey);
        return;
      }
      if (event.metaKey || event.ctrlKey || event.altKey) {
        return;
      }
      if (key === 'v' || key === 'escape') {
        setTool('select');
      } else if (key === 'n' && canPlace) {
        setTool('chance');
      } else if (key === 'l' && canPlace) {
        void autoLayout();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [canPlace, undo, autoLayout]);

  const selected = nodes.filter((n) => n.selected);
  const onRenamed = useCallback((name: string) => {
    renamed.current = name;
  }, []);

  const onState = useCallback(
    (node: string, state: string, ruleOut = false) => {
      if (doc) {
        send(evidenceOp(doc, node, state, ruleOut));
      }
    },
    [doc, send],
  );

  /** The node whose soft evidence dialog is open (#906). */
  const [softNode, setSoftNode] = useState<string | null>(null);
  const softTarget = softNode ? doc?.nodes.find((n) => n.name === softNode) : undefined;

  /** The analysis panel (#907) and the nodes its result is about. */
  const [analysis, setAnalysis] = useState(false);
  const [highlight, setHighlight] = useState<ReadonlySet<string>>(new Set());
  const onHighlight = useCallback((names: string[]) => {
    setHighlight((current) => (names.length === 0 && current.size === 0 ? current : new Set(names)));
  }, []);

  const evidence: EvidenceHandler = useMemo(
    () => ({ onState, onSoft: setSoftNode, enabled: status !== 'closed', messages }),
    [onState, status, messages],
  );

  const clearAll = doc ? clearAllOp(doc) : null;

  /** Selects a node and brings it to the middle of the view (the Nodes outline, #900). */
  const findNode = useCallback(
    (name: string) => {
      setNodes((ns) => ns.map((n) => (n.selected === (n.id === name) ? n : { ...n, selected: n.id === name })));
      const node = flow.getNode(name);
      if (node) {
        void flow.setCenter(node.position.x, node.position.y, { zoom: Math.max(flow.getZoom(), 0.8), duration: 200 });
      }
    },
    [flow],
  );
  // what the beliefs say about the evidence, only when they are for the network shown
  const beliefsError = !stale && beliefs?.error ? messages.beliefsError(beliefs.error.message) : null;
  const pEvidence =
    !stale && doc && Object.keys(doc.evidence).length > 0 && typeof beliefs?.probabilityOfEvidence === 'number'
      ? // with soft evidence the weights are not probabilities, so the number is a likelihood (#906)
        Object.values(doc.evidence).some((f) => typeof f === 'object' && 'likelihood' in f)
        ? messages.likelihoodOfEvidence(beliefs.probabilityOfEvidence)
        : messages.probabilityOfEvidence(beliefs.probabilityOfEvidence)
      : null;

  const statusText = status === 'ready' ? messages.statusReady : status === 'closed' ? messages.statusClosed : messages.statusConnecting;

  const connected = status === 'ready';
  return (
    <div className={`editor${tool === 'chance' ? ' placing' : ''}`}>
      <TopBar
        messages={messages}
        title={doc?.name ?? messages.title}
        exportHint={messages.exportHint}
        exports={
          doc
            ? [
                { label: messages.exportNet, href: exportUrl(doc.networkId, 'net') },
                { label: messages.exportXml, href: exportUrl(doc.networkId, 'xml') },
              ]
            : undefined
        }
        actions={
          <>
            <button
              type="button"
              className="ub-icon-button"
              aria-label={messages.undo}
              title={messages.undoHint}
              disabled={!canEdit || !history.undoReady}
              onClick={() => undo(false)}
            >
              <Icon name="undo-2" />
            </button>
            <button
              type="button"
              className="ub-icon-button ub-flip"
              aria-label={messages.redo}
              title={messages.redoHint}
              disabled={!canEdit || !history.redoReady}
              onClick={() => undo(true)}
            >
              <Icon name="undo-2" />
            </button>
            <button type="button" className="ub-button" disabled={!clearAll || status === 'closed'} onClick={() => send(clearAll)}>
              <Icon name="bn-reset-evidence" />
              {messages.clearEvidence}
            </button>
          </>
        }
      />
      <ToolRail
        messages={messages}
        groups={[
          [
            { id: 'select', icon: 'mouse-pointer-2', label: messages.toolSelect, active: tool === 'select', onClick: () => setTool('select') },
            {
              id: 'chance',
              icon: 'bn-node-probabilistic',
              label: messages.toolChance,
              active: tool === 'chance',
              disabled: !canPlace,
              onClick: () => setTool(tool === 'chance' ? 'select' : 'chance'),
            },
          ],
          [
            {
              id: 'left-panel',
              icon: 'columns-2',
              label: leftPanel ? messages.hideLeftPanel : messages.showLeftPanel,
              active: leftPanel,
              onClick: toggleLeftPanel,
            },
            {
              id: 'analysis',
              icon: 'scan-eye',
              label: analysis ? messages.hideAnalysis : messages.showAnalysis,
              active: analysis,
              disabled: !doc,
              onClick: () => setAnalysis((a) => !a),
            },
            { id: 'layout', icon: 'list-tree', label: messages.autoLayout, disabled: !canPlace || layingOut || !doc?.nodes.length, onClick: () => void autoLayout() },
          ],
          [
            { id: 'zoom-in', icon: 'plus', label: messages.zoomIn, onClick: () => void flow.zoomIn() },
            { id: 'zoom-out', icon: 'minus', label: messages.zoomOut, onClick: () => void flow.zoomOut() },
            { id: 'fit', icon: 'expand', label: messages.fitView, onClick: () => void flow.fitView({ padding: 0.15 }) },
          ],
        ]}
      />
      <div className="editor-body">
        {leftPanel && doc && (
          <EvidencePanel
            nodes={nodes}
            evidence={evidence}
            messages={messages}
            pEvidence={pEvidence}
            onClearAll={clearAll && status !== 'closed' ? () => send(clearAll) : null}
            onFind={findNode}
            onClose={toggleLeftPanel}
          />
        )}
        <div className="canvas" aria-label={messages.canvasLabel} onDoubleClick={onDoubleClick}>
          <HighlightContext value={highlight}>
          <NodeViewContext value={view}>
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
              onPaneClick={onPaneClick}
              deleteKeyCode={deleteKeys}
              nodeOrigin={nodeOrigin}
              zoomOnDoubleClick={false}
              nodesConnectable={status !== 'closed'}
              fitView={fitView}
              proOptions={{ hideAttribution: true }}
            >
              <Background variant={BackgroundVariant.Dots} gap={20} size={1.5} />
              <MiniMap
                ariaLabel={messages.minimapLabel}
                pannable
                zoomable
                nodeBorderRadius={3}
                style={{ width: 150, height: 96 }}
                nodeColor={(n) => ((n as BeliefFlowNode).data.finding !== null ? 'var(--ub-evidence)' : 'var(--ub-node-border)')}
              />
            </ReactFlow>
          </EvidenceContext>
          </NodeViewContext>
          </HighlightContext>
          <div className="ub-view-switch" role="group" aria-label={messages.viewLabel}>
            <button type="button" aria-pressed={view === 'beliefs'} onClick={() => chooseView('beliefs')}>
              {messages.viewBeliefs}
            </button>
            <button type="button" aria-pressed={view === 'compact'} onClick={() => chooseView('compact')}>
              {messages.viewCompact}
            </button>
          </div>
          {(notice ?? beliefsError) && (
            <div role="alert" className="ub-notice">
              <Icon name="triangle-alert" />
              <span>{notice ?? beliefsError}</span>
              {notice && (
                <button type="button" className="ub-icon-button" aria-label={messages.dismiss} title={messages.dismiss} onClick={() => setNotice(null)}>
                  <Icon name="minus" />
                </button>
              )}
            </div>
          )}
        </div>
        {analysis && doc ? (
          <AnalysisPanel
            store={store}
            doc={doc}
            messages={messages}
            enabled={status !== 'closed'}
            onFind={findNode}
            onHighlight={onHighlight}
            onClose={() => setAnalysis(false)}
          />
        ) : (
          selected.length === 1 && (
            <NodePanel store={store} messages={messages} node={selected[0].id} onRenamed={onRenamed} onSoftEvidence={status !== 'closed' ? setSoftNode : undefined} />
          )
        )}
        {softTarget && doc && status !== 'closed' && (
          <SoftEvidenceDialog
            key={softTarget.name}
            node={softTarget.name}
            states={softTarget.states}
            finding={doc.evidence[softTarget.name] ?? null}
            messages={messages}
            onSend={send}
            onClose={() => setSoftNode(null)}
          />
        )}
      </div>
      <StatusBar
        connection={statusText}
        connected={connected}
        items={[
          doc ? messages.sizeSummary(doc.nodes.length, doc.edges.length) : null,
          pEvidence,
          stale && doc ? <span className="editor-updating">{messages.updating}</span> : null,
        ]}
        trailing={<span className="ub-hint">{messages.canvasHint}</span>}
      />
    </div>
  );
}
