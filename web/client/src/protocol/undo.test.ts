import { act } from '@testing-library/react';

import { connectedStore } from '../test/fakeSocket';
import { applyOp } from './reducers';
import type { NetworkDoc } from './types';
import { changedSince, footprint, inverseOf, type Op } from './undo';

// Rain -> WetGrass, with a finding on WetGrass
const garden: NetworkDoc = {
  networkId: 'n1',
  version: 4,
  name: 'Garden',
  nodes: [
    {
      name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 100, y: 80, description: 'Rain today',
      table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false },
    },
    {
      name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 100, y: 240,
      table: {
        rows: [
          { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
          { given: { Rain: 'no' }, probabilities: [0.2, 0.8] },
        ],
        defaultTable: false,
      },
    },
  ],
  edges: [{ from: 'Rain', to: 'WetGrass' }],
  evidence: { WetGrass: 'wet' },
  defaultTables: [],
};

/** What the network looks like once {@code ops} ran in order. */
function run(doc: NetworkDoc, ...ops: Op[]): NetworkDoc {
  return ops.reduce((d, op) => {
    const applied = applyOp(d, op.action, op.args);
    expect(applied.ok).toBe(true);
    return applied.doc;
  }, doc);
}

/** The network without what the reducers alone can't know (default flags, stale markers). */
function shape(doc: NetworkDoc) {
  return {
    nodes: doc.nodes
      .map(({ defaultTable: _d, table, ...n }) => ({ ...n, parents: [...n.parents].sort(), children: [...n.children].sort(), rows: table?.rows }))
      .sort((a, b) => a.name.localeCompare(b.name)),
    edges: [...doc.edges].sort((a, b) => `${a.from}${a.to}`.localeCompare(`${b.from}${b.to}`)),
    evidence: doc.evidence,
  };
}

describe('inverseOf', () => {
  const edits: [string, Op][] = [
    ['add_node', { action: 'add_node', args: { name: 'Sun', states: ['up', 'down'], x: 300, y: 80 } }],
    ['remove_node', { action: 'remove_node', args: { name: 'Rain' } }],
    ['add_edge', { action: 'batch', args: { actions: [{ action: 'add_node', args: { name: 'Sun', states: ['up', 'down'], x: 1, y: 1 } }, { action: 'add_edge', args: { from: 'Sun', to: 'WetGrass' } }] } }],
    ['remove_edge', { action: 'remove_edge', args: { from: 'Rain', to: 'WetGrass' } }],
    ['move_node', { action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } }],
    ['rename_node', { action: 'rename_node', args: { name: 'Rain', new_name: 'Storm', description: 'A storm' } }],
    ['set_states (resize)', { action: 'set_states', args: { name: 'Rain', states: ['yes', 'no', 'maybe'] } }],
    ['set_states (rename)', { action: 'set_states', args: { name: 'WetGrass', states: ['soaked', 'dry'] } }],
    ['set_cpt', { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } }],
    ['set_evidence', { action: 'set_evidence', args: { evidence: { Rain: 'no', WetGrass: 'dry' } } }],
    ['clear_evidence', { action: 'clear_evidence', args: {} }],
  ];

  it.each(edits)('takes back %s', (_name, op) => {
    const inverse = inverseOf(garden, op);
    expect(inverse).not.toBeNull();
    const after = run(garden, op);
    expect(shape(after)).not.toEqual(shape(garden));
    // tables a resize made stale come back from the inverse's set_cpt
    expect(shape(run(after, inverse!))).toEqual(shape(garden));
  });

  it('puts back the finding of a removed node', () => {
    const inverse = inverseOf(garden, { action: 'remove_node', args: { name: 'WetGrass' } })!;
    const actions = (inverse.args.actions as Op[]).map((a) => a.action);
    expect(actions).toEqual(['add_node', 'add_edge', 'set_cpt', 'set_evidence']);
  });

  it('takes back a move with one move_node', () => {
    expect(inverseOf(garden, { action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } })).toEqual({ action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } });
  });

  it('gives up on what it cannot take back', () => {
    expect(inverseOf(garden, { action: 'compile', args: {} })).toBeNull();
    expect(inverseOf(garden, { action: 'remove_node', args: { name: 'Nope' } })).toBeNull();
    // a table it never saw can't be put back
    const stale = { ...garden, nodes: [{ ...garden.nodes[0], table: null }, garden.nodes[1]] };
    expect(inverseOf(stale, { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } })).toBeNull();
  });
});

describe('footprint', () => {
  it('notices a change by someone else to a node the edit touched, and nothing else', () => {
    const op = { action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] } };
    const after = run(garden, op);
    const print = footprint(garden, after);
    expect(Object.keys(print.nodes)).toEqual(['Rain']);
    expect(changedSince(print, after)).toBeNull();
    expect(changedSince(print, run(after, { action: 'move_node', args: { name: 'WetGrass', x: 1, y: 1 } }))).toBeNull();
    expect(changedSince(print, run(after, { action: 'set_evidence', args: { evidence: { Rain: 'yes' } } }))).toBe('Rain');
  });

  it('leaves out a table that is being read again', () => {
    const op = { action: 'set_states', args: { name: 'WetGrass', states: ['soaked', 'dry'] } };
    const after = run(garden, op);
    expect(after.nodes[1].table).toBeNull(); // stale until read again
    const print = footprint(garden, after);
    const read = { ...after, nodes: [after.nodes[0], { ...after.nodes[1], table: garden.nodes[1].table }] };
    expect(changedSince(print, read)).toBeNull();
  });
});

describe('NetworkStore undo and redo', () => {
  function setup() {
    const { store, socket, join } = connectedStore();
    join(garden);
    const sent = () => socket().ops().map((o) => ({ action: o.action, args: o.args }));
    return { store, socket, sent };
  }

  it('sends the inverse as a normal edit, and redo sends the edit again', () => {
    const { store, socket, sent } = setup();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    expect(store.history).toEqual({ undo: 1, redo: 0 });
    socket().answer('accepted', socket().ops()[0], 5);

    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1]).toEqual({ action: 'move_node', args: { name: 'Rain', x: 100, y: 80 } });
    expect(store.view()!.nodes[0].x).toBe(100);
    expect(store.history).toEqual({ undo: 0, redo: 1 });
    socket().answer('accepted', socket().ops()[1], 6);

    act(() => expect(store.redo()).toBeNull());
    expect(sent()[2]).toEqual({ action: 'move_node', args: { name: 'Rain', x: 5, y: 6 } });
    expect(store.history).toEqual({ undo: 1, redo: 0 });
  });

  it('undoes in reverse order and a new edit clears redo', () => {
    const { store, sent } = setup();
    void store.edit('move_node', { name: 'Rain', x: 5, y: 6 });
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    act(() => void store.undo());
    expect(sent()[2]).toEqual({ action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.2, 0.8] }] } });
    expect(store.history).toEqual({ undo: 1, redo: 1 });
    void store.edit('move_node', { name: 'WetGrass', x: 1, y: 1 });
    expect(store.history).toEqual({ undo: 2, redo: 0 });
    expect(store.redo()).toEqual({ kind: 'nothing' });
  });

  it('refuses to undo over another author\'s change to the same node', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().answer('accepted', socket().ops()[0], 5);
    socket().push({ type: 'op', networkId: 'n1', version: 6, author: 'bob', clientOpId: 'b1', action: 'set_cpt', args: { node: 'Rain', rows: [{ given: {}, probabilities: [0.3, 0.7] }] } });
    let problem: unknown;
    act(() => {
      problem = store.undo();
    });
    expect(problem).toEqual({ kind: 'changed', node: 'Rain' });
    expect(sent()).toHaveLength(1);
    expect(store.history).toEqual({ undo: 0, redo: 0 });
  });

  it('still undoes when someone else changed only other nodes', () => {
    const { store, socket, sent } = setup();
    void store.edit('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.5, 0.5] }] });
    socket().answer('accepted', socket().ops()[0], 5);
    socket().push({ type: 'op', networkId: 'n1', version: 6, author: 'bob', clientOpId: 'b1', action: 'move_node', args: { name: 'WetGrass', x: 0, y: 0 } });
    act(() => expect(store.undo()).toBeNull());
    expect(sent()[1].action).toBe('set_cpt');
  });

  it('forgets an edit the service refused', () => {
    const { store, socket } = setup();
    void store.edit('add_node', { name: 'Sun', states: ['up', 'down'] });
    socket().answer('rejected', socket().ops()[0], 4, { error: { code: 'too_large', message: 'too many nodes', hint: null } });
    expect(store.history).toEqual({ undo: 0, redo: 0 });
  });
});
