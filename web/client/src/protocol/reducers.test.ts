import { describe, expect, it } from 'vitest';
import { applyOp, configurations, freePosition } from './reducers';
import type { NetworkDoc } from './types';
import steps from './fixtures/garden-steps.json';

// garden-steps.json was recorded from the real server (NetworkService.state after each op of a
// session that uses every action the reducers know); see the PR for #786.
interface Step {
  action: string | null;
  args?: Record<string, unknown>;
  state: NetworkDoc;
}
const recorded = steps as unknown as Step[];

/** The document without what the reducers don't track (version, notices), numbers rounded. */
function comparable(doc: NetworkDoc, skipTables: string[]) {
  const { version: _version, dataNotice: _notice, ...rest } = doc;
  return JSON.parse(
    JSON.stringify({
      ...rest,
      nodes: rest.nodes.map((n) => (skipTables.includes(n.name) ? { ...n, table: 'stale' } : n)),
    }),
    (_key, value) => (typeof value === 'number' ? Math.round(value * 1e6) / 1e6 : value),
  );
}

describe('reducers against states recorded from the server', () => {
  for (let i = 1; i < recorded.length; i++) {
    const step = recorded[i];
    it(`step ${i}: ${step.action}`, () => {
      const applied = applyOp(recorded[i - 1].state, step.action!, step.args);
      expect(applied.ok).toBe(true);
      // a stale table must be one the server really holds: compare everything but its values
      expect(comparable(applied.doc, applied.stale)).toEqual(comparable(step.state, applied.stale));
      for (const name of applied.stale) {
        expect(applied.doc.nodes.find((n) => n.name === name)?.table).toBeNull();
      }
    });
  }

  it('marks tables stale only where the server changes them in a way the op does not say', () => {
    const staleByAction = new Map<string, string[]>();
    for (let i = 1; i < recorded.length; i++) {
      staleByAction.set(`${i}:${recorded[i].action}`, applyOp(recorded[i - 1].state, recorded[i].action!, recorded[i].args).stale);
    }
    expect(staleByAction.get('7:set_cpt') ?? []).toEqual([]);
    expect(staleByAction.get('5:add_edge')).toEqual(['WetGrass']);
  });
});

describe('reducers on their own', () => {
  const empty: NetworkDoc = { networkId: 'n', version: 0, name: null, nodes: [], edges: [], evidence: {}, defaultTables: [] };
  const started = applyOp(empty, 'new_network', { name: 'N' }).doc;

  it('renames the network, trimmed, and refuses an empty or a too long name (#1262)', () => {
    expect(applyOp(started, 'rename_network', { name: '  Chest clinic ' }).doc.name).toBe('Chest clinic');
    expect(applyOp(started, 'rename_network', { name: '   ' }).ok).toBe(false);
    expect(applyOp(started, 'rename_network', { name: 'x'.repeat(101) }).ok).toBe(false);
    expect(applyOp(started, 'rename_network', { name: 'y'.repeat(100) }).ok).toBe(true);
    expect(applyOp(started, 'rename_network', {}).ok).toBe(false);
  });

  it('sets and clears a node colour, refusing bad ones (#964)', () => {
    const one = applyOp(started, 'add_node', { name: 'A', states: ['a', 'b'] }).doc;
    const coloured = applyOp(one, 'set_node_color', { name: 'A', color: '#AABBCC' });
    expect(coloured.ok).toBe(true);
    expect(coloured.doc.nodes[0].color).toBe('#aabbcc');
    expect(applyOp(coloured.doc, 'set_node_color', { name: 'A', color: null }).doc.nodes[0].color).toBeUndefined();
    expect(applyOp(coloured.doc, 'set_node_color', { name: 'A' }).doc.nodes[0].color).toBeUndefined();
    expect(applyOp(one, 'set_node_color', { name: 'A', color: 'red' }).ok).toBe(false);
    expect(applyOp(one, 'set_node_color', { name: 'Z', color: '#000000' }).ok).toBe(false);
  });

  it('refuses ops on a network that is not started, and ops it does not know', () => {
    expect(applyOp(empty, 'add_node', { name: 'A', states: ['a', 'b'] }).ok).toBe(false);
    expect(applyOp(started, 'import_network', {}).ok).toBe(false);
    expect(applyOp(started, 'undo', {}).ok).toBe(false);
  });

  it('refuses what the action layer refuses: duplicates, cycles, rows that do not sum to 1', () => {
    let doc = applyOp(started, 'add_node', { name: 'A', states: ['a', 'b'] }).doc;
    doc = applyOp(doc, 'add_node', { name: 'B', states: ['a', 'b'] }).doc;
    expect(applyOp(doc, 'add_node', { name: 'A', states: ['x', 'y'] }).ok).toBe(false);
    doc = applyOp(doc, 'add_edge', { from: 'A', to: 'B' }).doc;
    expect(applyOp(doc, 'add_edge', { from: 'B', to: 'A' }).ok).toBe(false);
    expect(applyOp(doc, 'set_cpt', { node: 'A', probabilities: [0.3, 0.3] }).ok).toBe(false);
    expect(applyOp(doc, 'set_cpt', { node: 'A', probabilities: [3, 1], normalize: true }).doc.nodes[0].table?.rows[0].probabilities).toEqual([0.75, 0.25]);
  });

  describe('conditional findings (#966), as NetworkSession.renameEvidence and pruneEvidence', () => {
    // Test given Disease, a row per state of Disease
    const conditional = {
      conditional: [
        { given: { Disease: 'yes' }, weights: [0.9, 0.1] },
        { given: { Disease: 'no' }, weights: [0.2, 0.8] },
      ],
    };
    let base = applyOp(started, 'add_node', { name: 'Disease', states: ['yes', 'no'] }).doc;
    base = applyOp(base, 'add_node', { name: 'Test', states: ['pos', 'neg'] }).doc;
    base = applyOp(base, 'add_edge', { from: 'Disease', to: 'Test' }).doc;
    base = applyOp(base, 'set_evidence', { evidence: { Test: conditional } }).doc;

    it('renames the given node in every row', () => {
      const doc = applyOp(base, 'rename_node', { name: 'Disease', new_name: 'Illness' }).doc;
      expect(doc.evidence.Test).toEqual({
        conditional: [
          { given: { Illness: 'yes' }, weights: [0.9, 0.1] },
          { given: { Illness: 'no' }, weights: [0.2, 0.8] },
        ],
      });
      expect(base.evidence.Test).toEqual(conditional);
    });

    it('drops the finding when its given node is removed', () => {
      expect(applyOp(base, 'remove_node', { name: 'Disease' }).doc.evidence).toEqual({});
    });

    it('drops the finding when the given node loses a state the rows use, or gains one they miss', () => {
      expect(applyOp(base, 'set_states', { name: 'Disease', states: ['yes', 'maybe'] }).doc.evidence).toEqual({});
      expect(applyOp(base, 'set_states', { name: 'Disease', states: ['yes', 'no', 'maybe'] }).doc.evidence).toEqual({});
      // renaming nothing the rows use keeps it
      expect(applyOp(base, 'set_states', { name: 'Test', states: ['positive', 'negative'] }).doc.evidence.Test).toEqual(conditional);
    });
  });

  it('builds influence diagrams as the action layer does (#908)', () => {
    let doc = applyOp(started, 'add_node', { name: 'D', type: 'decision', states: ['go', 'stay'] }).doc;
    expect(doc.nodes[0]).not.toHaveProperty('table');
    expect(doc.defaultTables).toEqual([]);
    expect(applyOp(doc, 'add_node', { name: 'D2', type: 'decision' }).ok).toBe(false);
    expect(applyOp(doc, 'add_node', { name: 'U2', type: 'utility', states: ['a', 'b'] }).ok).toBe(false);
    expect(applyOp(doc, 'add_node', { name: 'X', type: 'banana', states: ['a', 'b'] }).ok).toBe(false);
    doc = applyOp(doc, 'add_node', { name: 'U', type: 'utility' }).doc;
    expect(doc.nodes[1]).toMatchObject({ type: 'utility', states: ['Utility'], table: { rows: [{ given: {}, probabilities: [0] }], defaultTable: true } });
    doc = applyOp(doc, 'add_node', { name: 'C', states: ['a', 'b'] }).doc;
    // nothing leaves a utility node; an arc into a decision touches no table
    expect(applyOp(doc, 'add_edge', { from: 'U', to: 'C' }).ok).toBe(false);
    const informational = applyOp(doc, 'add_edge', { from: 'C', to: 'D' });
    expect(informational.ok).toBe(true);
    expect(informational.stale).toEqual([]);
    const intoUtility = applyOp(doc, 'add_edge', { from: 'D', to: 'U' });
    expect(intoUtility.stale).toEqual(['U']);
    doc = intoUtility.doc;
    // a utility table: one finite number per row, a flat list accepted, no sums, no normalize
    doc = { ...doc, nodes: doc.nodes.map((n) => (n.name === 'U' ? { ...n, table: { rows: [], defaultTable: true } } : n)) };
    const set = applyOp(doc, 'set_cpt', { node: 'U', probabilities: [120, -3] });
    expect(set.ok).toBe(true);
    expect(set.doc.nodes[1].table?.rows).toEqual([
      { given: { D: 'go' }, probabilities: [120] },
      { given: { D: 'stay' }, probabilities: [-3] },
    ]);
    expect(set.doc.defaultTables).not.toContain('U');
    expect(applyOp(doc, 'set_cpt', { node: 'U', probabilities: [1, 2], normalize: true }).ok).toBe(false);
    expect(applyOp(doc, 'set_cpt', { node: 'U', probabilities: [[1, 2], [3, 4]] }).ok).toBe(false);
    expect(applyOp(doc, 'set_cpt', { node: 'D', probabilities: [1, 0] }).ok).toBe(false);
    expect(applyOp(doc, 'set_states', { name: 'U', states: ['a', 'b'] }).ok).toBe(false);
    // a decision's options resize its utility child's table
    expect(applyOp(doc, 'set_states', { name: 'D', states: ['go', 'stay', 'wait'] }).stale).toEqual(['U']);
  });

  it('leaves the input untouched', () => {
    const before = JSON.stringify(started);
    applyOp(started, 'add_node', { name: 'A', states: ['a', 'b'] });
    expect(JSON.stringify(started)).toBe(before);
  });

  it('places nodes without a position on the same grid as the server, and orders rows like get_cpt', () => {
    expect(freePosition(started)).toEqual({ x: 100, y: 80 });
    let doc = applyOp(started, 'add_node', { name: 'A', states: ['a1', 'a2'] }).doc;
    expect(freePosition(doc)).toEqual({ x: 260, y: 80 });
    doc = applyOp(doc, 'add_node', { name: 'B', states: ['b1', 'b2', 'b3'] }).doc;
    expect(configurations(doc, ['A', 'B']).map((g) => `${g.A}${g.B}`)).toEqual(['a1b1', 'a1b2', 'a1b3', 'a2b1', 'a2b2', 'a2b3']);
  });

  it('applies a batch all or nothing', () => {
    const good = applyOp(started, 'batch', { actions: [{ action: 'add_node', args: { name: 'A', states: ['a', 'b'] } }, { action: 'move_node', args: { name: 'A', x: 5, y: 6 } }] });
    expect(good.ok).toBe(true);
    expect(good.doc.nodes[0]).toMatchObject({ name: 'A', x: 5, y: 6 });
    const bad = applyOp(started, 'batch', { actions: [{ action: 'add_node', args: { name: 'A', states: ['a', 'b'] } }, { action: 'add_edge', args: { from: 'A', to: 'Z' } }] });
    expect(bad.ok).toBe(false);
    expect(bad.doc).toBe(started);
  });
});

describe('set_explanation (#970)', () => {
  const doc: NetworkDoc = {
    networkId: 'n1',
    version: 1,
    name: 'X',
    nodes: [
      { name: 'A', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
      { name: 'B', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
      { name: 'D', type: 'decision', states: ['go', 'stay'], parents: [], children: [], x: 0, y: 0 },
    ],
    edges: [],
    evidence: {},
    defaultTables: [],
  };
  const phrase = { node: 'B', type: 'trigger', phrase: 'B says so' };

  it('sets, keeps and clears the explanation as the action layer does', () => {
    const set = applyOp(doc, 'set_explanation', { name: 'A', explanation: true, description: 'Why A', phrases: [phrase] });
    expect(set.ok).toBe(true);
    expect(set.doc.nodes[0].explanation).toEqual({ description: 'Why A', phrases: [phrase] });
    // without description or phrases the current ones stay
    const kept = applyOp(set.doc, 'set_explanation', { name: 'A', explanation: true, phrases: [] });
    expect(kept.doc.nodes[0].explanation).toEqual({ description: 'Why A', phrases: [] });
    const cleared = applyOp(set.doc, 'set_explanation', { name: 'A', explanation: false });
    expect(cleared.doc.nodes[0].explanation).toBeUndefined();
    expect(cleared.stale).toEqual([]);
  });

  it('takes back whatever describe_network lists, as the action layer does', () => {
    const set = applyOp(doc, 'set_explanation', { name: 'A', explanation: true, description: 'Why A', phrases: [phrase] });
    const renamed = applyOp(set.doc, 'rename_node', { name: 'B', new_name: 'C' });
    expect(renamed.doc.nodes[0].explanation?.phrases).toEqual([phrase]);
    const again = applyOp(renamed.doc, 'set_explanation', { name: 'A', explanation: true, description: 'Edited', phrases: [phrase] });
    expect(again.ok).toBe(true);
    expect(again.doc.nodes[0].explanation).toEqual({ description: 'Edited', phrases: [phrase] });
    // the inverse of taking the stale phrase out puts it back
    const cleared = applyOp(renamed.doc, 'set_explanation', { name: 'A', explanation: true, phrases: [] });
    expect(applyOp(cleared.doc, 'set_explanation', { name: 'A', explanation: true, phrases: [phrase] }).doc.nodes[0].explanation?.phrases).toEqual([phrase]);
    // any name is kept, a decision node's too; only the node itself is refused
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: true, phrases: [{ ...phrase, node: 'D' }] }).ok).toBe(true);
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: true, phrases: [{ ...phrase, node: 'Gone' }] }).ok).toBe(true);
  });

  it('refuses what the action layer refuses', () => {
    expect(applyOp(doc, 'set_explanation', { name: 'A' }).ok).toBe(false);
    expect(applyOp(doc, 'set_explanation', { name: 'D', explanation: true }).ok).toBe(false);
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: true, phrases: [{ ...phrase, node: 'A' }] }).ok).toBe(false);
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: true, phrases: [{ ...phrase, type: 'sometimes' }] }).ok).toBe(false);
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: true, phrases: [phrase, phrase] }).ok).toBe(false);
    expect(applyOp(doc, 'set_explanation', { name: 'A', explanation: false, description: 'x' }).ok).toBe(false);
  });
});

describe('the hierarchy (#969)', () => {
  const doc: NetworkDoc = {
    networkId: 'n1',
    version: 1,
    name: 'X',
    nodes: [
      { name: 'A', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
      { name: 'B', type: 'chance', states: ['a', 'b'], parents: [], children: [], x: 0, y: 0 },
    ],
    edges: [],
    evidence: {},
    defaultTables: [],
  };
  const grouped = applyOp(doc, 'set_hierarchy', { hierarchy: [{ folder: 'F', items: ['A'] }] }).doc;

  it('sets folders as HierarchyActions shows them, and [] removes them', () => {
    expect(grouped.hierarchy).toEqual([{ folder: 'F', items: ['A'] }, 'B']);
    expect(applyOp(grouped, 'set_hierarchy', { hierarchy: [] }).doc.hierarchy).toBeUndefined();
  });

  it('follows renames, removals, new nodes and explanation nodes', () => {
    expect(applyOp(grouped, 'rename_node', { name: 'A', new_name: 'Z' }).doc.hierarchy).toEqual([{ folder: 'F', items: ['Z'] }, 'B']);
    expect(applyOp(grouped, 'remove_node', { name: 'A' }).doc.hierarchy).toBeUndefined();
    expect(applyOp(grouped, 'add_node', { name: 'C', states: ['a', 'b'] }).doc.hierarchy).toEqual([{ folder: 'F', items: ['A'] }, 'B', 'C']);
    expect(applyOp(grouped, 'add_node', { name: 'U', type: 'utility' }).doc.hierarchy).toEqual([{ folder: 'F', items: ['A'] }, 'B']);
    const explained = applyOp(grouped, 'set_explanation', { name: 'B', explanation: true }).doc;
    expect(explained.hierarchy).toEqual([{ folder: 'F', items: ['A'] }]);
    expect(applyOp(explained, 'set_explanation', { name: 'B', explanation: false }).doc.hierarchy).toEqual([{ folder: 'F', items: ['A'] }, 'B']);
  });

  it("refuses a node name or description that a folder uses, as the action layer does", () => {
    expect(applyOp(grouped, 'add_node', { name: 'F', states: ['a', 'b'] }).ok).toBe(false);
    expect(applyOp(grouped, 'add_node', { name: 'C', description: 'F', states: ['a', 'b'] }).ok).toBe(false);
    expect(applyOp(grouped, 'rename_node', { name: 'B', new_name: 'F' }).ok).toBe(false);
    expect(applyOp(grouped, 'rename_node', { name: 'B', new_name: 'B', description: 'F' }).ok).toBe(false);
    expect(applyOp(grouped, 'rename_node', { name: 'B', new_name: 'B', description: 'Bee' }).ok).toBe(true);
  });

  it('refuses what the action layer refuses', () => {
    const bad = (hierarchy: unknown) => applyOp(doc, 'set_hierarchy', { hierarchy }).ok;
    expect(bad(undefined)).toBe(false);
    expect(bad(['Nope'])).toBe(false);
    expect(bad(['A', 'A'])).toBe(false);
    expect(bad([{ folder: 'B', items: [] }])).toBe(false);
    expect(bad([{ folder: 'F', items: [] }, { folder: 'F', items: [] }])).toBe(false);
    expect(bad([{ folder: ' F', items: [] }])).toBe(false);
    expect(bad([{ folder: 'F' }])).toBe(false);
    expect(bad([3])).toBe(false);
  });
});
