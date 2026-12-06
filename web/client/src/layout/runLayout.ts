// The editor's entry point for automatic layout (issue #790): computes the layout in a web worker
// and returns the one `batch` op to send, or null when nothing moves. Where workers are not
// available (tests, very old browsers), ELK runs on the main thread instead.

import {
  computeLayout,
  layoutOp,
  type LayoutEdge,
  type LayoutNode,
  type LayoutOp,
  type Position,
} from './layout';

type Positions = Map<string, Position>;

/** Something that lays out a network: the worker, or ELK on the main thread. */
export type Layouter = (nodes: LayoutNode[], edges: LayoutEdge[]) => Promise<Positions>;

/** ELK on the main thread, loaded only when needed. */
export const mainThreadLayouter: Layouter = async (nodes, edges) => {
  const { default: ELK } = await import('elkjs/lib/elk.bundled.js');
  return computeLayout(new ELK(), nodes, edges);
};

/**
 * A layouter backed by one web worker, started on the first call and reused for every call after
 * it. If the worker crashes it is terminated, and the next call starts a new one.
 */
export function workerLayouter(
  makeWorker: () => Worker = () =>
    new Worker(new URL('./layout.worker.ts', import.meta.url), { type: 'module' }),
): Layouter {
  let worker: Worker | null = null;
  let nextId = 0;
  const waiting = new Map<number, { resolve: (p: Positions) => void; reject: (e: Error) => void }>();
  return (nodes, edges) => {
    if (!worker) {
      worker = makeWorker();
      worker.onmessage = (event: MessageEvent) => {
        const { id, positions, error } = event.data as {
          id: number;
          positions?: [string, Position][];
          error?: string;
        };
        const call = waiting.get(id);
        if (!call) {
          return;
        }
        waiting.delete(id);
        if (error !== undefined) {
          call.reject(new Error(error));
        } else {
          call.resolve(new Map(positions));
        }
      };
      worker.onerror = (event: ErrorEvent) => {
        worker?.terminate();
        worker = null;
        for (const call of waiting.values()) {
          call.reject(new Error(event.message || 'the layout worker failed'));
        }
        waiting.clear();
      };
    }
    const id = ++nextId;
    return new Promise<Positions>((resolve, reject) => {
      waiting.set(id, { resolve, reject });
      worker!.postMessage({ id, nodes, edges });
    });
  };
}

let shared: Layouter | null = null;

/**
 * The layouter to use here: a worker if the browser has them, else the main thread. It is made
 * once and shared, so every layout reuses the same worker instead of starting a new one.
 */
export function defaultLayouter(): Layouter {
  shared ??= typeof Worker === 'undefined' ? mainThreadLayouter : workerLayouter();
  return shared;
}

/** Lays out the network and returns the op to send, or null if no node moves. */
export async function layoutNetwork(
  nodes: LayoutNode[],
  edges: LayoutEdge[],
  layouter: Layouter = defaultLayouter(),
): Promise<LayoutOp | null> {
  if (nodes.length === 0) {
    return null;
  }
  return layoutOp(nodes, await layouter(nodes, edges));
}
