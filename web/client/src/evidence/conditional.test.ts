import { describe, expect, it } from 'vitest';

import type { NetworkDoc } from '../protocol/types';
import { combinations, comboKey, conditionalOp, conditionCandidates, initialGiven, initialWeights } from './conditional';

const doc = {
  nodes: [
    { name: 'Age', type: 'chance', states: ['old', 'young'], parents: [], children: ['Disease'] },
    { name: 'Sex', type: 'chance', states: ['f', 'm'], parents: [], children: ['Disease'] },
    { name: 'Disease', type: 'chance', states: ['yes', 'no'], parents: ['Age', 'Sex'], children: [] },
    { name: 'Cost', type: 'utility', states: ['Utility'], parents: ['Disease'], children: [] },
  ],
  evidence: {},
} as unknown as NetworkDoc;
const disease = doc.nodes[2];

describe('conditional likelihood (#966)', () => {
  it('offers chance and decision nodes, and starts from the parents', () => {
    expect(conditionCandidates(doc, disease).map((n) => n.name)).toEqual(['Age', 'Sex']);
    expect(initialGiven(doc, disease, null)).toEqual(['Age', 'Sex']);
    expect(initialGiven(doc, disease, { conditional: [{ given: { Sex: 'f' }, weights: [1, 1] }] })).toEqual(['Sex']);
  });

  it('lists every combination, the first node slowest', () => {
    expect(combinations(doc, ['Age', 'Sex'])).toEqual([
      { Age: 'old', Sex: 'f' },
      { Age: 'old', Sex: 'm' },
      { Age: 'young', Sex: 'f' },
      { Age: 'young', Sex: 'm' },
    ]);
    expect(combinations(doc, [])).toEqual([]);
  });

  it('starts from the finding and builds the op', () => {
    const combos = combinations(doc, ['Age']);
    const finding = { conditional: [{ given: { Age: 'young' }, weights: [0.4, 0.6] }] };
    const weights = initialWeights(disease, combos, ['Age'], finding);
    expect(weights[comboKey({ Age: 'young' }, ['Age'])]).toEqual(['0.4', '0.6']);
    expect(weights[comboKey({ Age: 'old' }, ['Age'])]).toEqual(['1', '1']);
    expect(conditionalOp('Disease', combos, ['Age'], weights).op).toEqual({
      action: 'set_evidence',
      args: { evidence: { Disease: { conditional: [{ given: { Age: 'old' }, weights: [1, 1] }, { given: { Age: 'young' }, weights: [0.4, 0.6] }] } } },
    });
  });

  it('says why it cannot send', () => {
    expect(conditionalOp('Disease', [], [], {}).problem).toBe('noGiven');
    const combos = combinations(doc, ['Age']);
    const key = (s: string) => comboKey({ Age: s }, ['Age']);
    expect(conditionalOp('Disease', combos, ['Age'], { [key('old')]: ['x', '1'], [key('young')]: ['1', '1'] }).problem).toBe('invalid');
    expect(conditionalOp('Disease', combos, ['Age'], { [key('old')]: ['0', '0'], [key('young')]: ['0', '0'] }).problem).toBe('allZero');
  });
});
