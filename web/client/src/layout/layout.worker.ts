// Runs ELK off the page's main thread (issue #790), so laying out a large network never freezes
// the editor. The page sends {id, nodes, edges}; the worker answers {id, positions} or {id, error}.

import ELK from 'elkjs/lib/elk.bundled.js';
import { computeLayout, type LayoutEdge, type LayoutNode } from './layout';

interface Request {
  id: number;
  nodes: LayoutNode[];
  edges: LayoutEdge[];
}

const elk = new ELK();

self.onmessage = async (event: MessageEvent<Request>) => {
  const { id, nodes, edges } = event.data;
  try {
    const positions = await computeLayout(elk, nodes, edges);
    self.postMessage({ id, positions: [...positions.entries()] });
  } catch (error) {
    self.postMessage({ id, error: error instanceof Error ? error.message : String(error) });
  }
};
