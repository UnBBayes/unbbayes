import { beforeEach, describe, expect, it } from 'vitest';

import type { BeliefFlowNode } from '../canvas/graph';
import { loadEvidenceOrder, orderNodes, saveEvidenceOrder } from './order';

function node(name: string, x: number, y: number, observed = false): BeliefFlowNode {
  return {
    id: name,
    type: 'belief',
    position: { x, y },
    data: { name, type: 'chance', bars: [], stale: false, finding: observed ? 'yes' : null, color: null },
  };
}

const names = (nodes: BeliefFlowNode[]) => nodes.map((n) => n.data.name);

describe('orderNodes (#963)', () => {
  // file order: c, B, a, d, e
  const nodes = [node('c', 300, 110), node('B', 100, 100), node('a', 200, 300, true), node('d', 50, 300), node('e', 0, 119)];

  it('keeps the file order', () => {
    expect(names(orderNodes(nodes, 'file'))).toEqual(['c', 'B', 'a', 'd', 'e']);
  });

  it('reads rows top to bottom, then left to right, within 20 units of the row top', () => {
    // B (y 100) starts the row; e (119) and c (110) join it; d and a form the next row
    expect(names(orderNodes(nodes, 'graph'))).toEqual(['e', 'B', 'c', 'd', 'a']);
  });

  it('measures the row from its first node, so a slanted chain does not merge', () => {
    const chain = [node('p', 0, 0), node('q', 10, 15), node('r', 20, 30), node('s', 30, 45)];
    expect(names(orderNodes(chain, 'graph'))).toEqual(['p', 'q', 'r', 's']);
    const reversed = [node('p', 30, 0), node('q', 20, 15), node('r', 10, 30), node('s', 0, 45)];
    expect(names(orderNodes(reversed, 'graph'))).toEqual(['q', 'p', 's', 'r']);
  });

  it('breaks ties by file order', () => {
    expect(names(orderNodes([node('y', 0, 0), node('x', 0, 0)], 'graph'))).toEqual(['y', 'x']);
  });

  it('sorts alphabetically ignoring case', () => {
    expect(names(orderNodes(nodes, 'alphabetical'))).toEqual(['a', 'B', 'c', 'd', 'e']);
  });

  it('puts nodes with evidence first, each group by graph position', () => {
    expect(names(orderNodes(nodes, 'evidenceFirst'))).toEqual(['a', 'e', 'B', 'c', 'd']);
  });

  it('does not change its input', () => {
    orderNodes(nodes, 'alphabetical');
    expect(names(nodes)).toEqual(['c', 'B', 'a', 'd', 'e']);
  });
});

describe('the evidence order setting', () => {
  beforeEach(() => localStorage.clear());

  it('defaults to graph position, like the desktop', () => {
    expect(loadEvidenceOrder()).toBe('graph');
  });

  it('is kept per browser and ignores unknown values', () => {
    saveEvidenceOrder('alphabetical');
    expect(loadEvidenceOrder()).toBe('alphabetical');
    localStorage.setItem('unbbayes.evidenceOrder', 'bogus');
    expect(loadEvidenceOrder()).toBe('graph');
  });
});
