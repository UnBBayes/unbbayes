// Automatic layout of a network (docs/design/web-platform.md, D6: ELK does the layout; issue #790,
// phase 2 slice 8). ELK's layered algorithm puts parents above their children. The result is applied
// as ONE `batch` op of `move_node` calls, so a layout is one step in the log.

import type { ELK, ElkNode } from 'elkjs/lib/elk-api';

/**
 * A node to lay out: its name, its current position if any, and its size on the canvas. A position
 * is the node's centre, as in the core (`Node.getPosition`, `move_node`); the desktop draws a node's
 * shape from its position minus half its width and height.
 */
export interface LayoutNode {
  name: string;
  x?: number;
  y?: number;
  width?: number;
  height?: number;
}

/** An arc, from parent to child. */
export interface LayoutEdge {
  from: string;
  to: string;
}

export interface Position {
  x: number;
  y: number;
}

/** The size of a node with its belief bars, when the canvas does not give one. */
export const NODE_WIDTH = 160;
export const NODE_HEIGHT = 80;

/** Space between nodes in a layer, and between layers. */
export const NODE_SPACING = 40;
export const LAYER_SPACING = 60;

/** The options for ELK: layered, top to bottom, the same input always gives the same output. */
export const ELK_OPTIONS: Record<string, string> = {
  'elk.algorithm': 'layered',
  'elk.direction': 'DOWN',
  'elk.spacing.nodeNode': String(NODE_SPACING),
  'elk.layered.spacing.nodeNodeBetweenLayers': String(LAYER_SPACING),
  'elk.spacing.componentComponent': String(NODE_SPACING),
  'elk.randomSeed': '1',
  'elk.edgeRouting': 'POLYLINE',
};

/**
 * The ELK graph for a network. Nodes and arcs are sorted by name, so the layout does not depend on
 * the order the canvas lists them in. Arcs to or from an unknown node are left out.
 */
export function toElkGraph(nodes: LayoutNode[], edges: LayoutEdge[]): ElkNode {
  const names = new Set(nodes.map((n) => n.name));
  const sortedNodes = [...nodes].sort((a, b) => compare(a.name, b.name));
  const sortedEdges = edges
    .filter((e) => names.has(e.from) && names.has(e.to) && e.from !== e.to)
    .sort((a, b) => compare(a.from, b.from) || compare(a.to, b.to));
  return {
    id: 'root',
    layoutOptions: ELK_OPTIONS,
    children: sortedNodes.map((n) => ({
      id: n.name,
      width: n.width ?? NODE_WIDTH,
      height: n.height ?? NODE_HEIGHT,
    })),
    edges: sortedEdges.map((e, i) => ({ id: `e${i}`, sources: [e.from], targets: [e.to] })),
  };
}

/**
 * The new position of every node: its centre, rounded to whole pixels. ELK gives each node's
 * top-left corner, so half the node's size is added to it.
 */
export async function computeLayout(
  elk: Pick<ELK, 'layout'>,
  nodes: LayoutNode[],
  edges: LayoutEdge[],
): Promise<Map<string, Position>> {
  const positions = new Map<string, Position>();
  if (nodes.length === 0) {
    return positions;
  }
  const result = await elk.layout(toElkGraph(nodes, edges));
  for (const child of result.children ?? []) {
    const x = (child.x ?? 0) + (child.width ?? NODE_WIDTH) / 2;
    const y = (child.y ?? 0) + (child.height ?? NODE_HEIGHT) / 2;
    positions.set(child.id, { x: Math.round(x), y: Math.round(y) });
  }
  return positions;
}

/** A `move_node` call, as the action layer takes it (#615). */
export interface MoveNodeCall {
  action: 'move_node';
  args: { name: string; x: number; y: number };
}

/** The op a layout sends: one `batch`, so the whole layout is one version. */
export interface LayoutOp {
  action: 'batch';
  args: { actions: MoveNodeCall[] };
}

/**
 * The op that moves the nodes to their new positions, or null if none moves. A node whose
 * position changes by less than `tolerance` pixels on both axes is left out.
 */
export function layoutOp(
  nodes: LayoutNode[],
  positions: Map<string, Position>,
  tolerance = 0.5,
): LayoutOp | null {
  const actions: MoveNodeCall[] = [];
  for (const node of [...nodes].sort((a, b) => compare(a.name, b.name))) {
    const to = positions.get(node.name);
    if (!to) {
      continue;
    }
    const moved =
      node.x === undefined ||
      node.y === undefined ||
      Math.abs(node.x - to.x) >= tolerance ||
      Math.abs(node.y - to.y) >= tolerance;
    if (moved) {
      actions.push({ action: 'move_node', args: { name: node.name, x: to.x, y: to.y } });
    }
  }
  return actions.length === 0 ? null : { action: 'batch', args: { actions } };
}

/** Compares names by UTF-16 code units, the same in every locale. */
function compare(a: string, b: string): number {
  return a < b ? -1 : a > b ? 1 : 0;
}
