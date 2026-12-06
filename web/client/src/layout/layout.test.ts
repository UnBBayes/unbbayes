import ELK from 'elkjs/lib/elk.bundled.js';
import { describe, expect, it } from 'vitest';
import type { ELK as ElkApi, ElkNode } from 'elkjs/lib/elk-api';
import {
  NODE_HEIGHT,
  NODE_WIDTH,
  computeLayout,
  layoutOp,
  toElkGraph,
  type LayoutEdge,
  type LayoutNode,
  type Position,
} from './layout';
import { defaultLayouter, layoutNetwork, mainThreadLayouter, workerLayouter } from './runLayout';

const elk = new ELK();

// Asia (the chest clinic network), with every node at the origin as a new network would have them.
const ASIA_ARCS: [string, string][] = [
  ['VisitAsia', 'Tuberculosis'],
  ['Smoker', 'Cancer'],
  ['Smoker', 'Bronchitis'],
  ['Tuberculosis', 'TbOrCa'],
  ['Cancer', 'TbOrCa'],
  ['TbOrCa', 'XRay'],
  ['TbOrCa', 'Dyspnea'],
  ['Bronchitis', 'Dyspnea'],
];
const asiaEdges: LayoutEdge[] = ASIA_ARCS.map(([from, to]) => ({ from, to }));
const asiaNodes: LayoutNode[] = [...new Set(ASIA_ARCS.flat())].map((name) => ({ name, x: 0, y: 0 }));

function overlap(a: Position, b: Position): boolean {
  return Math.abs(a.x - b.x) < NODE_WIDTH && Math.abs(a.y - b.y) < NODE_HEIGHT;
}

describe('computeLayout', () => {
  it('puts every parent above its children', async () => {
    const at = await computeLayout(elk, asiaNodes, asiaEdges);
    expect(at.size).toBe(asiaNodes.length);
    for (const { from, to } of asiaEdges) {
      expect(at.get(from)!.y + NODE_HEIGHT, `${from} above ${to}`).toBeLessThanOrEqual(at.get(to)!.y);
    }
  });

  it('never puts two nodes on top of each other', async () => {
    const at = await computeLayout(elk, asiaNodes, asiaEdges);
    const names = [...at.keys()];
    for (let i = 0; i < names.length; i++) {
      for (let j = i + 1; j < names.length; j++) {
        expect(overlap(at.get(names[i])!, at.get(names[j])!), `${names[i]} and ${names[j]}`).toBe(false);
      }
    }
  });

  it('gives the same layout whatever the order of the nodes and arcs', async () => {
    const first = await computeLayout(elk, asiaNodes, asiaEdges);
    const shuffled = await computeLayout(elk, [...asiaNodes].reverse(), [...asiaEdges].reverse());
    const again = await computeLayout(new ELK(), asiaNodes, asiaEdges);
    expect([...shuffled.entries()].sort()).toEqual([...first.entries()].sort());
    expect([...again.entries()].sort()).toEqual([...first.entries()].sort());
  });

  it('uses whole pixels and non-negative coordinates', async () => {
    const at = await computeLayout(elk, asiaNodes, asiaEdges);
    for (const p of at.values()) {
      expect(Number.isInteger(p.x) && Number.isInteger(p.y)).toBe(true);
      expect(p.x).toBeGreaterThanOrEqual(0);
      expect(p.y).toBeGreaterThanOrEqual(0);
    }
  });

  it('returns node centres, as move_node expects, not the top-left corners ELK gives', async () => {
    const fakeElk = {
      layout: async (graph: ElkNode) => ({
        ...graph,
        children: (graph.children ?? []).map((c, i) => ({ ...c, x: 100 * i, y: 10 })),
      }),
    } as unknown as Pick<ElkApi, 'layout'>;
    const at = await computeLayout(fakeElk, [{ name: 'A' }, { name: 'B', width: 50, height: 30 }], []);
    expect(at.get('A')).toEqual({ x: NODE_WIDTH / 2, y: 10 + NODE_HEIGHT / 2 });
    expect(at.get('B')).toEqual({ x: 100 + 25, y: 10 + 15 });
  });

  it('puts each centre half a node inside ELK\'s box for that node', async () => {
    const graph = await elk.layout(toElkGraph(asiaNodes, asiaEdges));
    const at = await computeLayout(elk, asiaNodes, asiaEdges);
    for (const c of graph.children ?? []) {
      expect(at.get(c.id)).toEqual({
        x: Math.round(c.x! + NODE_WIDTH / 2),
        y: Math.round(c.y! + NODE_HEIGHT / 2),
      });
    }
  });

  it('lays out an empty network, one node, and disconnected parts', async () => {
    expect((await computeLayout(elk, [], [])).size).toBe(0);
    const one = await computeLayout(elk, [{ name: 'A' }], []);
    expect(one.get('A')).toEqual({ x: expect.any(Number), y: expect.any(Number) });
    const parts = await computeLayout(
      elk,
      [{ name: 'A' }, { name: 'B' }, { name: 'C' }, { name: 'D' }],
      [
        { from: 'A', to: 'B' },
        { from: 'C', to: 'D' },
      ],
    );
    expect(parts.size).toBe(4);
    expect(overlap(parts.get('A')!, parts.get('C')!)).toBe(false);
    expect(overlap(parts.get('B')!, parts.get('D')!)).toBe(false);
  });

  it('respects the size the canvas gives a node', async () => {
    const at = await computeLayout(
      elk,
      [
        { name: 'Wide', width: 400, height: 50 },
        { name: 'Next', width: 400, height: 50 },
      ],
      [],
    );
    expect(Math.abs(at.get('Wide')!.x - at.get('Next')!.x) >= 400 || Math.abs(at.get('Wide')!.y - at.get('Next')!.y) >= 50).toBe(true);
  });
});

describe('toElkGraph', () => {
  it('leaves out arcs to unknown nodes and self-loops', () => {
    const graph = toElkGraph(
      [{ name: 'A' }, { name: 'B' }],
      [
        { from: 'A', to: 'B' },
        { from: 'A', to: 'Gone' },
        { from: 'B', to: 'B' },
      ],
    );
    expect(graph.edges).toEqual([{ id: 'e0', sources: ['A'], targets: ['B'] }]);
    expect(graph.children!.map((c) => [c.id, c.width, c.height])).toEqual([
      ['A', NODE_WIDTH, NODE_HEIGHT],
      ['B', NODE_WIDTH, NODE_HEIGHT],
    ]);
  });
});

describe('layoutOp', () => {
  const positions = new Map<string, Position>([
    ['A', { x: 10, y: 20 }],
    ['B', { x: 300, y: 20 }],
  ]);

  it('is one batch of move_node calls, sorted by name', () => {
    expect(layoutOp([{ name: 'B', x: 0, y: 0 }, { name: 'A', x: 0, y: 0 }], positions)).toEqual({
      action: 'batch',
      args: {
        actions: [
          { action: 'move_node', args: { name: 'A', x: 10, y: 20 } },
          { action: 'move_node', args: { name: 'B', x: 300, y: 20 } },
        ],
      },
    });
  });

  it('leaves out nodes that do not move, and is null when none does', () => {
    const op = layoutOp([{ name: 'A', x: 10, y: 20 }, { name: 'B', x: 0, y: 0 }], positions);
    expect(op!.args.actions.map((a) => a.args.name)).toEqual(['B']);
    expect(layoutOp([{ name: 'A', x: 10.2, y: 19.9 }, { name: 'B', x: 300, y: 20 }], positions)).toBeNull();
  });

  it('moves a node that has no position yet', () => {
    expect(layoutOp([{ name: 'A' }], positions)!.args.actions).toHaveLength(1);
  });
});

describe('layoutNetwork', () => {
  it('returns the op for Asia, laid out on the main thread', async () => {
    const op = await layoutNetwork(asiaNodes, asiaEdges, mainThreadLayouter);
    expect(op!.action).toBe('batch');
    expect(op!.args.actions).toHaveLength(asiaNodes.length);
    // laying out the result again moves nothing
    const placed = asiaNodes.map((n) => {
      const call = op!.args.actions.find((a) => a.args.name === n.name)!;
      return { name: n.name, x: call.args.x, y: call.args.y };
    });
    expect(await layoutNetwork(placed, asiaEdges, mainThreadLayouter)).toBeNull();
  });

  it('is null for an empty network', async () => {
    expect(await layoutNetwork([], [], mainThreadLayouter)).toBeNull();
  });
});

/** A stand-in for the layout worker: answers like layout.worker.ts, in the same thread. */
class FakeWorker {
  onmessage: ((event: MessageEvent) => void) | null = null;
  onerror: ((event: ErrorEvent) => void) | null = null;
  posted = 0;
  terminated = false;
  terminate() {
    this.terminated = true;
  }
  constructor(private readonly fail = false) {}
  postMessage(data: { id: number; nodes: LayoutNode[]; edges: LayoutEdge[] }) {
    this.posted++;
    void (async () => {
      if (this.fail) {
        this.onmessage!({ data: { id: data.id, error: 'no layout' } } as MessageEvent);
        return;
      }
      const positions = await computeLayout(elk, data.nodes, data.edges);
      this.onmessage!({ data: { id: data.id, positions: [...positions.entries()] } } as MessageEvent);
    })();
  }
}

describe('workerLayouter', () => {
  it('sends each call to one worker and matches the answers to the calls', async () => {
    let made = 0;
    const fake = new FakeWorker();
    const layouter = workerLayouter(() => {
      made++;
      return fake as unknown as Worker;
    });
    const [asia, pair] = await Promise.all([
      layouter(asiaNodes, asiaEdges),
      layouter([{ name: 'A' }, { name: 'B' }], [{ from: 'A', to: 'B' }]),
    ]);
    expect(made).toBe(1);
    expect(fake.posted).toBe(2);
    expect(asia.size).toBe(asiaNodes.length);
    expect([...pair.keys()].sort()).toEqual(['A', 'B']);
    expect(pair.get('A')!.y).toBeLessThan(pair.get('B')!.y);
  });

  it('passes on a worker error', async () => {
    const layouter = workerLayouter(() => new FakeWorker(true) as unknown as Worker);
    await expect(layouter([{ name: 'A' }], [])).rejects.toThrow('no layout');
  });

  it('terminates a crashed worker and starts a new one on the next call', async () => {
    const made: FakeWorker[] = [];
    const layouter = workerLayouter(() => {
      const worker = new FakeWorker();
      made.push(worker);
      return worker as unknown as Worker;
    });
    const first = layouter([{ name: 'A' }], []);
    made[0].onerror!({ message: 'crashed' } as ErrorEvent);
    await expect(first).rejects.toThrow('crashed');
    expect(made[0].terminated).toBe(true);
    await layouter([{ name: 'A' }], []);
    expect(made).toHaveLength(2);
    expect(made[1].terminated).toBe(false);
  });
});

describe('defaultLayouter', () => {
  it('returns the same layouter every time, so layouts share one worker', () => {
    expect(defaultLayouter()).toBe(defaultLayouter());
  });
});
