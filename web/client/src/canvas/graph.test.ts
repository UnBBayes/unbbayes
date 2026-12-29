import type { NetworkDoc } from '../protocol/types';
import {
  asOne,
  clearAllOp,
  decisionBars,
  mostLikely,
  deleteOps,
  edgeId,
  evidenceOp,
  freeName,
  moveOps,
  stateMarks,
  toFlowEdges,
  toFlowNodes,
  utilitiesOf,
  utilityText,
  wouldCycle,
  type BeliefFlowNode,
  utilitiesNote,
} from './graph';
import { messagesFor } from '../i18n';

const table = { rows: [], defaultTable: true };

// Rain -> WetGrass <- Sprinkler, WetGrass -> Slippery
const garden: NetworkDoc = {
  networkId: 'n1',
  version: 7,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, table },
    { name: 'Sprinkler', type: 'chance', states: ['on', 'off'], parents: [], children: ['WetGrass'], x: 300, y: 80, table },
    { name: 'WetGrass', type: 'chance', states: ['yes', 'no'], parents: ['Rain', 'Sprinkler'], children: ['Slippery'], x: 200, y: 240, table },
    { name: 'Slippery', type: 'chance', states: ['yes', 'no'], parents: ['WetGrass'], children: [], x: 200, y: 400, table },
  ],
  edges: [
    { from: 'Rain', to: 'WetGrass' },
    { from: 'Sprinkler', to: 'WetGrass' },
    { from: 'WetGrass', to: 'Slippery' },
  ],
  evidence: { Rain: 'yes' },
  defaultTables: [],
};

describe('toFlowNodes', () => {
  it('keeps the measured size of a node, so that it is not hidden until it is measured again (#4038)', () => {
    const [first, ...others] = toFlowNodes(garden, null, false);
    const measured = { width: 185, height: 79 };
    const next = toFlowNodes(garden, null, false, [{ ...first, measured }, ...others]);
    expect(next[0].measured).toEqual(measured);
    expect(next[1]).not.toHaveProperty('measured');
  });

  const beliefs = {
    type: 'beliefs' as const,
    networkId: 'n1',
    version: 7,
    posteriors: [
      { node: 'Rain', states: ['yes', 'no'], probabilities: [1, 0] },
      { node: 'WetGrass', states: ['yes', 'no'], probabilities: [0.9, 0.1] },
      // from before set_states: the states don't match, so no bars
      { node: 'Sprinkler', states: ['on', 'off', 'broken'], probabilities: [0.2, 0.7, 0.1] },
    ],
  };

  it('places each node and gives it bars, its finding and whether the bars are stale', () => {
    const nodes = toFlowNodes(garden, beliefs, false);
    expect(nodes.map((n) => [n.id, n.position.x, n.position.y])).toEqual([
      ['Rain', 100, 80],
      ['Sprinkler', 300, 80],
      ['WetGrass', 200, 240],
      ['Slippery', 200, 400],
    ]);
    expect(nodes[0].data).toMatchObject({ finding: 'yes', stale: false, bars: [{ state: 'yes', probability: 1 }, { state: 'no', probability: 0 }] });
    expect(nodes[1].data.bars).toEqual([{ state: 'on', probability: null }, { state: 'off', probability: null }]);
    expect(nodes[2].data.bars[0]).toEqual({ state: 'yes', probability: 0.9 });
    expect(nodes[3].data).toMatchObject({ finding: null, bars: [{ probability: null }, { probability: null }] });
    expect(toFlowNodes(garden, beliefs, true)[0].data.stale).toBe(true);
  });

  it('marks an explanation node, so it is drawn in the explanation colour (#970)', () => {
    const explained = { ...garden, nodes: [{ ...garden.nodes[0], explanation: { description: '', phrases: [] } }, ...garden.nodes.slice(1)] };
    const nodes = toFlowNodes(explained, null, false);
    expect(nodes[0].data.explanation).toBe(true);
    expect(nodes[1].data.explanation).toBeUndefined();
  });

  it('keeps the selection and the position of a node being dragged', () => {
    const previous = toFlowNodes(garden, null, false) as BeliefFlowNode[];
    previous[1] = { ...previous[1], selected: true };
    previous[2] = { ...previous[2], dragging: true, position: { x: 500, y: 500 } };

    const next = toFlowNodes({ ...garden, version: 8 }, null, false, previous);
    expect(next[1].selected).toBe(true);
    expect(next[2].position).toEqual({ x: 500, y: 500 });
    expect(next[0]).toMatchObject({ selected: false, position: { x: 100, y: 80 } });
  });
});

describe('toFlowEdges', () => {
  it('makes one edge per arc and keeps which are selected', () => {
    const first = toFlowEdges(garden);
    expect(first.map((e) => [e.id, e.source, e.target])).toEqual([
      ['Rain->WetGrass', 'Rain', 'WetGrass'],
      ['Sprinkler->WetGrass', 'Sprinkler', 'WetGrass'],
      ['WetGrass->Slippery', 'WetGrass', 'Slippery'],
    ]);
    expect(first.every((e) => e.type === 'straight')).toBe(true);
    const next = toFlowEdges(garden, [{ ...first[2], selected: true }]);
    expect(next.map((e) => e.selected)).toEqual([false, false, true]);
  });
});

describe('wouldCycle', () => {
  it('refuses loops and arcs back to an ancestor, and allows the rest', () => {
    expect(wouldCycle(garden, 'Rain', 'Rain')).toBe(true);
    expect(wouldCycle(garden, 'WetGrass', 'Rain')).toBe(true);
    expect(wouldCycle(garden, 'Slippery', 'Rain')).toBe(true);
    expect(wouldCycle(garden, 'Rain', 'Slippery')).toBe(false);
    expect(wouldCycle(garden, 'Rain', 'Sprinkler')).toBe(false);
    expect(wouldCycle(garden, 'Slippery', 'Sprinkler')).toBe(true);
  });
});

describe('ops', () => {
  it('names a new node with the first free number', () => {
    expect(freeName(garden, 'Node')).toBe('Node1');
    const taken = { ...garden, nodes: [...garden.nodes, { ...garden.nodes[0], name: 'Node1' }, { ...garden.nodes[0], name: 'Node3' }] };
    expect(freeName(taken, 'Node')).toBe('Node2');
  });

  it('deletes arcs on their own only when neither end is deleted', () => {
    const ops = deleteOps(['WetGrass'], [
      { from: 'Rain', to: 'WetGrass' },
      { from: 'WetGrass', to: 'Slippery' },
    ]);
    expect(ops).toEqual([{ action: 'remove_node', args: { name: 'WetGrass' } }]);

    expect(deleteOps(['Slippery'], [{ from: 'Rain', to: 'WetGrass' }])).toEqual([
      { action: 'remove_edge', args: { from: 'Rain', to: 'WetGrass' } },
      { action: 'remove_node', args: { name: 'Slippery' } },
    ]);
  });

  it('sends one op as it is and several as one batch', () => {
    expect(asOne([])).toBeNull();
    const one = { action: 'remove_node', args: { name: 'Rain' } };
    expect(asOne([one])).toBe(one);
    const two = [one, { action: 'remove_node', args: { name: 'Slippery' } }];
    expect(asOne(two, 'Delete')).toEqual({ action: 'batch', args: { actions: two, name: 'Delete' } });
  });

  it('moves only nodes that moved, to rounded positions', () => {
    expect(
      moveOps(garden, [
        { id: 'Rain', position: { x: 100.2, y: 79.6 } },
        { id: 'WetGrass', position: { x: 251.5, y: 240 } },
        { id: 'Gone', position: { x: 1, y: 1 } },
      ]),
    ).toEqual([{ action: 'move_node', args: { name: 'WetGrass', x: 252, y: 240 } }]);
  });

  it('names an edge by its ends', () => {
    expect(edgeId({ from: 'A', to: 'B' })).toBe('A->B');
  });
});

describe('evidence', () => {
  it('observes a clicked state, replacing another finding on the node', () => {
    expect(evidenceOp(garden, 'WetGrass', 'no')).toEqual({ action: 'set_evidence', args: { evidence: { WetGrass: 'no' } } });
    expect(evidenceOp(garden, 'Rain', 'no')).toEqual({ action: 'set_evidence', args: { evidence: { Rain: 'no' } } });
  });

  it('rules a state out with Alt-click, over any other finding, and clears it the second time (#900)', () => {
    expect(evidenceOp(garden, 'Rain', 'no', true)).toEqual({ action: 'set_evidence', args: { evidence: { Rain: { not: 'no' } } } });
    expect(evidenceOp(garden, 'Rain', 'yes', true)).toEqual({ action: 'set_evidence', args: { evidence: { Rain: { not: 'yes' } } } });
    const ruled = { ...garden, evidence: { Rain: { not: 'yes' } } };
    expect(evidenceOp(ruled, 'Rain', 'yes', true)).toEqual({ action: 'clear_evidence', args: { nodes: ['Rain'] } });
    expect(evidenceOp(ruled, 'Rain', 'no', true)).toEqual({ action: 'set_evidence', args: { evidence: { Rain: { not: 'no' } } } });
  });

  it('clears the node when its observed state is clicked again', () => {
    expect(evidenceOp(garden, 'Rain', 'yes')).toEqual({ action: 'clear_evidence', args: { nodes: ['Rain'] } });
  });

  it('observes a ruled-out state or a node with soft evidence instead of clearing it', () => {
    const doc = { ...garden, evidence: { Rain: { not: 'yes' }, WetGrass: { likelihood: [0.8, 0.2] } } };
    expect(evidenceOp(doc, 'Rain', 'yes')).toEqual({ action: 'set_evidence', args: { evidence: { Rain: 'yes' } } });
    expect(evidenceOp(doc, 'WetGrass', 'yes')).toEqual({ action: 'set_evidence', args: { evidence: { WetGrass: 'yes' } } });
  });

  it('sends nothing for an unknown node or state, or a utility node', () => {
    const doc = {
      ...garden,
      nodes: [...garden.nodes, { name: 'Cost', type: 'utility', states: ['u'], parents: [], children: [], x: 0, y: 0 }],
    };
    expect(evidenceOp(doc, 'Nope', 'yes')).toBeNull();
    expect(evidenceOp(doc, 'Rain', 'maybe')).toBeNull();
    expect(evidenceOp(doc, 'Cost', 'u')).toBeNull();
  });

  it('clears all evidence in one op, and sends nothing when there is none', () => {
    expect(clearAllOp(garden)).toEqual({ action: 'clear_evidence', args: {} });
    expect(clearAllOp({ ...garden, evidence: {} })).toBeNull();
  });

  it('marks the observed state, a ruled-out state, and nothing for soft evidence', () => {
    expect(stateMarks(['yes', 'no'], 'no')).toEqual([null, 'observed']);
    expect(stateMarks(['yes', 'no'], { not: 'yes' })).toEqual(['ruledOut', null]);
    expect(stateMarks(['yes', 'no'], { likelihood: [0.5, 0.5] })).toEqual([null, null]);
    expect(stateMarks(['yes', 'no'], null)).toEqual([null, null]);
  });
});

describe('expected utilities on decision cards (#908)', () => {
  it('shows each option between the worst and the best, the best marked', () => {
    const bars = decisionBars(['drill', 'wait', 'sell'], { options: ['drill', 'wait', 'sell'], expectedUtilities: [20, -10, 5], best: 'drill' });
    expect(bars).toEqual([
      { state: 'drill', utility: 20, probability: 1, best: true },
      { state: 'wait', utility: -10, probability: 0, best: false },
      { state: 'sell', utility: 5, probability: 0.5, best: false },
    ]);
    // equal utilities fill every bar; other options than the decision's show nothing
    expect(decisionBars(['a', 'b'], { options: ['a', 'b'], expectedUtilities: [3, 3], best: 'a' }).map((b) => b.probability)).toEqual([1, 1]);
    // equally good options are all marked (#3531), whatever their last digits
    const tie = utilitiesOf({ decisions: [{ node: 'D', options: ['a', 'b', 'c'], expectedUtilities: [3, 3.0000002, 1], best: 'a', bestOptions: ['a', 'b'] }] })!;
    expect(decisionBars(['a', 'b', 'c'], tie.get('D')).map((b) => b.best)).toEqual([true, true, false]);
    expect(decisionBars(['a', 'b'], { options: ['a', 'c'], expectedUtilities: [3, 3], best: 'a' })).toEqual([
      { state: 'a', probability: null },
      { state: 'b', probability: null },
    ]);
    expect(decisionBars(['a'], undefined)).toEqual([{ state: 'a', probability: null }]);
  });

  it('gives an option that the evidence rules out no number, and leaves it out of the scale (#3490)', () => {
    expect(decisionBars(['yes', 'no', 'half'], { options: ['yes', 'no', 'half'], expectedUtilities: [-30, null, -40], best: 'yes' })).toEqual([
      { state: 'yes', utility: -30, probability: 1, best: true },
      { state: 'no', probability: null, impossible: true },
      { state: 'half', utility: -40, probability: 0, best: false },
    ]);
  });

  it('gives the options not chosen no number once the decision is made (#3521)', () => {
    const decided = { options: ['drill', 'wait', 'sell'], expectedUtilities: [0, -10, null], best: 'wait', fixedByEvidence: true };
    expect(decisionBars(decided.options, decided)).toEqual([
      { state: 'drill', probability: null, chosen: 'wait' },
      { state: 'wait', utility: -10, probability: 1, best: false },
      { state: 'sell', probability: null, chosen: 'wait' },
    ]);
    expect(utilitiesOf({ decisions: [{ node: 'D', ...decided }] })!.get('D')).toEqual(decided);
  });

  it('marks no option as the best once the decision is made, whatever the chosen one is worth (#3609)', () => {
    const options = ['drill', 'wait'];
    // the server names the option chosen in best and bestOptions; an older one has no bestOptions
    for (const chosen of options) {
      for (const more of [{}, { bestOptions: [chosen] }]) {
        const eu = { options, expectedUtilities: [20, -10], best: chosen, ...more };
        const made = decisionBars(options, { ...eu, fixedByEvidence: true });
        expect(made.some((b) => b.best)).toBe(false);
        expect(made.find((b) => b.state === chosen)!.utility).toBe(chosen === 'drill' ? 20 : -10);
        // open again
        expect(decisionBars(options, eu).filter((b) => b.best).map((b) => b.state)).toEqual([chosen]);
      }
    }
  });

  it('reads the expected_utilities result and formats a utility', () => {
    const map = utilitiesOf({ decisions: [{ node: 'D', options: ['a'], expectedUtilities: [1], best: 'a', fixedByEvidence: false }, { node: 7 }] })!;
    expect([...map.keys()]).toEqual(['D']);
    expect(utilitiesOf({})).toBeNull();
    expect(utilityText(32.866722)).toBe('32.87');
    expect(utilityText(-70)).toBe('-70');
  });

  it('draws decision cards with the utilities and utility cards without bars', () => {
    const id: NetworkDoc = {
      networkId: 'n', version: 1, name: 'N', evidence: {}, defaultTables: [], edges: [],
      nodes: [
        { name: 'D', type: 'decision', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
        { name: 'U', type: 'utility', states: ['Utility'], parents: [], children: [], x: 0, y: 0 },
      ],
    };
    const nodes = toFlowNodes(id, null, false, [], new Map([['D', { options: ['a', 'b'], expectedUtilities: [1, 2], best: 'b' }]]));
    expect(nodes[0].data.bars.map((b) => b.utility)).toEqual([1, 2]);
    expect(nodes[1].data.bars).toEqual([]);
  });

  it('reads why a decision has no numbers, also when it is made (#3528)', () => {
    const noUtilities = { decide: 'E', enter: ['X'], remove: ['F'] };
    const made = utilitiesOf({ decisions: [{ node: 'D', options: ['a', 'b'], expectedUtilities: [null, null], best: 'a', fixedByEvidence: true, impossible: [], noUtilities: { reason: 'r', ...noUtilities }, noBest: null }] })!.get('D')!;
    expect(decisionBars(['a', 'b'], made)).toEqual([
      { state: 'a', probability: null, missing: noUtilities },
      { state: 'b', probability: null, chosen: 'a' },
    ]);
  });

  it('has the note of the earlier decision, and a missing number before a what-if (#3528)', () => {
    const doc = { edges: [{ from: 'D1', to: 'X' }, { from: 'X', to: 'D2' }] } as NetworkDoc;
    const eu = (more: object) => ({ options: ['a'], expectedUtilities: [null], best: null, ...more });
    const missing = (decide: string) => eu({ noUtilities: { decide, enter: [], remove: [] } });
    const note = (...entries: [string, ReturnType<typeof eu>][]) => utilitiesNote(doc, new Map(entries), messagesFor('en'));
    expect(note(['D2', missing('D1')], ['D1', missing('D2')])).toContain('for D1 yet. This network is too large');
    expect(note(['D1', eu({ noBest: ['F'] })], ['D2', missing('D1')])).toContain('for D2 yet');
    expect(note(['D2', eu({ noBest: ['F'] })], ['D1', eu({ noBest: ['F'] })])).toContain('No best option for D1');
    expect(note(['D1', eu({ best: 'a' })])).toBeNull();
  });
});

describe('the most likely states, drawn in blue (#3034)', () => {
  const of = (...probabilities: (number | null)[]) => mostLikely(probabilities.map((probability, i) => ({ state: `s${i}`, probability })));

  it('are all those that share the longest bar, compared before rounding', () => {
    expect(of(0.2, 0.8)).toEqual([false, true]);
    expect(of(0.50000006, 0.49999994)).toEqual([true, true]);
    expect(of(0.33334, 0.33333, 0.33333)).toEqual([true, false, false]);
  });

  it('are none while the numbers are not known', () => {
    expect(of(null, null)).toEqual([false, false]);
    expect(of(0, 0)).toEqual([false, false]);
  });
});
