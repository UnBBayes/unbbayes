import { describe, expect, it } from 'vitest';

import type { NetworkDoc, NetworkNode } from '../protocol/types';
import { addPhrase, duplicatePhrase, evidenceNodes, explanationDraft, explanationOp, sameExplanation } from './explanation';

const doc: NetworkDoc = {
  networkId: 'n1',
  version: 1,
  name: 'X',
  nodes: [
    { name: 'A', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    { name: 'B', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    { name: 'C', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    { name: 'D', type: 'decision', states: ['go', 'stay'], parents: [], children: [], x: 0, y: 0 },
  ],
  edges: [],
  evidence: {},
  defaultTables: [],
};
const a = doc.nodes[0];

describe('explanation draft (#970)', () => {
  it('offers the other chance nodes, one phrase each', () => {
    expect(evidenceNodes(doc, a)).toEqual(['B', 'C']);
    let draft = { ...explanationDraft(a), explanation: true };
    draft = addPhrase(doc, a, draft);
    draft = addPhrase(doc, a, draft);
    expect(draft.phrases.map((p) => p.node)).toEqual(['B', 'C']);
    expect(addPhrase(doc, a, draft)).toBe(draft); // none left
  });

  it('finds a node named twice', () => {
    expect(duplicatePhrase({ explanation: true, description: '', phrases: [{ node: 'B', type: 'na', phrase: '' }, { node: 'B', type: 'trigger', phrase: '' }] })).toBe('B');
    expect(duplicatePhrase({ explanation: true, description: '', phrases: [{ node: 'B', type: 'na', phrase: '' }] })).toBeNull();
  });

  it('compares with the node and builds the op', () => {
    const explained: NetworkNode = { ...a, explanation: { description: 'Why', phrases: [{ node: 'B', type: 'exclusive', phrase: 'Only B' }] } };
    const draft = explanationDraft(explained);
    expect(sameExplanation(explained, draft)).toBe(true);
    expect(sameExplanation(a, explanationDraft(a))).toBe(true);
    // unticked, the text typed doesn't count
    expect(sameExplanation(a, { explanation: false, description: 'typed', phrases: [] })).toBe(true);
    expect(sameExplanation(explained, { ...draft, explanation: false })).toBe(false);
    expect(explanationOp(explained, draft)).toEqual({
      action: 'set_explanation',
      args: { name: 'A', explanation: true, description: 'Why', phrases: [{ node: 'B', type: 'exclusive', phrase: 'Only B' }] },
    });
    expect(explanationOp(explained, { ...draft, explanation: false })).toEqual({ action: 'set_explanation', args: { name: 'A', explanation: false } });
  });
});
