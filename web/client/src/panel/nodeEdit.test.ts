import type { NetworkDoc, NetworkNode } from '../protocol/types';
import {
  cellValue,
  changed,
  draftOf,
  draftStatesOf,
  fillZerosRow,
  format,
  isReorder,
  moveState,
  normalizeRow,
  parentHeaders,
  parseCell,
  parseUtility,
  renameOp,
  rowOk,
  rowSum,
  rowValues,
  setCell,
  setCptOp,
  setStatesOp,
  setUtilityOp,
  statesOps,
  statesProblem,
  uniformTable,
  utilityChanged,
  utilityValue,
  validName,
  type DraftRow,
} from './nodeEdit';

const table = {
  defaultTable: false,
  rows: [
    { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
    { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] },
  ],
};

/** A row as if every cell had been typed. */
function typed(cells: string[]) {
  return { given: {}, cells, exact: cells.map(() => null) };
}

const wet: NetworkNode = { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 0, y: 0, table };

describe('table drafts', () => {
  it('shows each probability with six significant digits', () => {
    expect(draftOf(table)).toEqual([
      { given: { Rain: 'yes' }, cells: ['0.9', '0.1'], exact: [0.9, 0.1] },
      { given: { Rain: 'no' }, cells: ['0.333333', '0.666667'], exact: [1 / 3, 2 / 3] },
    ]);
    expect(format(0.5)).toBe('0.5');
    expect(format(1)).toBe('1');
    expect(format(0)).toBe('0');
  });

  it('shows small probabilities instead of rounding them to 0', () => {
    expect(format(1e-9)).toBe('1e-9');
    expect(format(2.5e-7)).toBe('2.5e-7');
    expect(format(0.000012345678)).toBe('0.0000123457');
    expect(format(1 - 1e-9)).toBe('1');
    // and what is shown reads back as a probability
    expect(parseCell(format(1e-9))).toBe(1e-9);
  });

  it('reads cells as probabilities, and nothing else', () => {
    expect(parseCell('0.25')).toBe(0.25);
    expect(parseCell(' .5 ')).toBe(0.5);
    expect(parseCell('0,75')).toBe(0.75);
    expect(parseCell('1')).toBe(1);
    expect(parseCell('1e-3')).toBe(0.001);
    for (const bad of ['', '-0.1', '1.5', 'abc', '0.5.1', '50%']) {
      expect(parseCell(bad)).toBeNull();
    }
  });

  it('checks that rows sum to 1 within the action layer tolerance', () => {
    const draft = draftOf(table);
    expect(draft.every(rowOk)).toBe(true); // 0.333333 + 0.666667
    expect(rowSum(typed(['0.2', '0.3']))).toBeCloseTo(0.5);
    expect(rowOk(typed(['0.2', '0.3']))).toBe(false);
    expect(rowOk(typed(['0.99995', '0']))).toBe(true);
    expect(rowOk(typed(['0.9998', '0']))).toBe(false);
    expect(rowSum(typed(['0.2', 'x']))).toBeNull();
  });

  it('normalizes a row by its sum, and leaves rows it cannot', () => {
    expect(normalizeRow(typed(['1', '3'])).cells).toEqual(['0.25', '0.75']);
    expect(normalizeRow(typed(['0.2', '0.3', '0.5'])).cells).toEqual(['0.2', '0.3', '0.5']);
    expect(normalizeRow(typed(['1', '1', '1'])).cells).toEqual(['0.333333', '0.333333', '0.333333']);
    const zero = typed(['0', '0']);
    expect(normalizeRow(zero)).toBe(zero);
    const bad = typed(['x', '1']);
    expect(normalizeRow(bad)).toBe(bad);
    const negative = typed(['-1', '2']);
    expect(normalizeRow(negative)).toBe(negative);
  });

  it('edits one cell and knows when the draft differs from the table', () => {
    const draft = draftOf(table);
    expect(changed(draft, table)).toBe(false);
    const edited = setCell(draft, 0, 1, '0.2');
    expect(edited[0].cells).toEqual(['0.9', '0.2']);
    expect(draft[0].cells).toEqual(['0.9', '0.1']);
    expect(changed(edited, table)).toBe(true);
    expect(changed(setCell(edited, 0, 1, '0.1'), table)).toBe(false);
  });

  it('keeps exact values for cells nobody typed in', () => {
    const exactTable = {
      defaultTable: false,
      rows: [
        { given: { Rain: 'yes' }, probabilities: [1e-9, 1 - 1e-9] },
        { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] },
      ],
    };
    const draft = draftOf(exactTable);
    expect(draft[0].cells).toEqual(['1e-9', '1']);
    expect(changed(draft, exactTable)).toBe(false);
    expect(draft.every(rowOk)).toBe(true);

    // edit the second row only: the first goes back exactly as it was
    const edited = setCell(setCell(draft, 1, 0, '0.25'), 1, 1, '0.75');
    expect(setCptOp('WetGrass', edited).args.rows).toEqual([
      { given: { Rain: 'yes' }, probabilities: [1e-9, 1 - 1e-9] },
      { given: { Rain: 'no' }, probabilities: [0.25, 0.75] },
    ]);

    // typing in one cell of a row keeps the other cell exact
    const one = setCell(draft, 1, 0, '0.5');
    expect(cellValue(one[1], 0)).toBe(0.5);
    expect(cellValue(one[1], 1)).toBe(2 / 3);
  });

  it('normalizes with exact values and keeps the result exact', () => {
    const draft = draftOf({ defaultTable: false, rows: [{ given: {}, probabilities: [1 / 3, 2 / 3] }] });
    const doubled = setCell(draft, 0, 1, '1.3333333333'); // 1/3 untouched, the other typed
    const normalized = normalizeRow(doubled[0]);
    expect(normalized.exact[0]).toBeCloseTo(1 / 3 / (1 / 3 + 1.3333333333), 15);
    expect(normalized.exact[0]! + normalized.exact[1]!).toBeCloseTo(1, 15);
    expect(normalizeRow(typed(['1', '1', '1'])).exact).toEqual([1 / 3, 1 / 3, 1 / 3]);
  });

  it('sends set_cpt with rows keyed by the parents, untouched values exact', () => {
    const draft = setCell(setCell(draftOf(table), 0, 0, '0.8'), 0, 1, '0.2');
    expect(setCptOp('WetGrass', draft)).toEqual({
      action: 'set_cpt',
      args: {
        node: 'WetGrass',
        rows: [
          { given: { Rain: 'yes' }, probabilities: [0.8, 0.2] },
          { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] },
        ],
      },
    });
  });
});

describe('states and names', () => {
  it('finds what the action layer would refuse in a list of states', () => {
    expect(statesProblem(['yes', 'no'])).toBeNull();
    expect(statesProblem(['only'])).toBe('tooFew');
    expect(statesProblem(['yes', ''])).toBe('empty');
    expect(statesProblem(['yes', ' no'])).toBe('invalid');
    expect(statesProblem(['yes', 'say "no"'])).toBe('invalid');
    expect(statesProblem(['yes', 'x'.repeat(65)])).toBe('invalid');
    expect(statesProblem(['yes', 'yes'])).toBe('duplicate');
  });

  it('accepts the names the action layer accepts', () => {
    for (const ok of ['Rain', 'Has_Fever', '_x', 'A1', 'a'.repeat(64)]) {
      expect(validName(ok)).toBe(true);
    }
    for (const bad of ['', '1A', 'Wet Grass', 'Chuva!', 'Nó', 'a'.repeat(65)]) {
      expect(validName(bad)).toBe(false);
    }
  });

  it('builds the set_states and rename_node ops', () => {
    expect(setStatesOp(wet, ['wet', 'dry', 'muddy'])).toEqual({ action: 'set_states', args: { name: 'WetGrass', states: ['wet', 'dry', 'muddy'] } });
    expect(renameOp(wet, 'Grass')).toEqual({ action: 'rename_node', args: { name: 'WetGrass', new_name: 'Grass' } });
  });
});

describe('table functions (#901)', () => {
  const row = (cells: string[]): DraftRow => ({ given: {}, cells, exact: cells.map(() => null) });

  it('fills zero cells with what the row lacks, as the desktop does', () => {
    expect(fillZerosRow(row(['0.5', '0', '0'])).exact).toEqual([0.5, 0.25, 0.25]);
    expect(fillZerosRow(row(['0.6', '0.4'])).exact).toEqual([null, null]); // no zero cell
    expect(fillZerosRow(row(['0.9', '0.3', '0'])).exact).toEqual([null, null, null]); // already over 1
    expect(fillZerosRow(row(['x', '0'])).exact).toEqual([null, null]);
  });

  it('makes every row uniform', () => {
    expect(uniformTable([row(['1', '0', '0'])])[0].exact).toEqual([1 / 3, 1 / 3, 1 / 3]);
  });

  it('sends a typed row divided by its sum, and an untouched row as it was', () => {
    expect(rowValues(row(['0.99995', '0']))).toEqual([1, 0]);
    const exact: DraftRow = { given: {}, cells: ['0.3', '0.7'], exact: [0.30001, 0.69998] };
    expect(rowValues(exact)).toEqual([0.30001, 0.69998]);
  });

  it('merges header cells for the parents in the desktop layout', () => {
    const rows = ['a1b1', 'a1b2', 'a2b1', 'a2b2'].map((k) => ({ given: { A: k.slice(0, 2), B: k.slice(2) }, cells: [], exact: [] }));
    expect(parentHeaders(['A', 'B'], rows)).toEqual([
      { parent: 'A', cells: [{ state: 'a1', span: 2 }, { state: 'a2', span: 2 }] },
      { parent: 'B', cells: [{ state: 'b1', span: 1 }, { state: 'b2', span: 1 }, { state: 'b1', span: 1 }, { state: 'b2', span: 1 }] },
    ]);
  });
});

describe('statesOps (#901)', () => {
  const doc: NetworkDoc = {
    networkId: 'n', version: 1, name: 'N', evidence: {}, defaultTables: [],
    edges: [{ from: 'D', to: 'U' }],
    nodes: [
      { name: 'D', type: 'decision', states: ['go', 'stay'], parents: [], children: ['U'], x: 0, y: 0 },
      { name: 'U', type: 'utility', states: [], parents: ['D'], children: [], x: 0, y: 0 },
    ],
  };

  it('moves states within the list', () => {
    const draft = draftStatesOf(['a', 'b', 'c']);
    expect(moveState(draft, 2, 0).map((s) => s.name)).toEqual(['c', 'a', 'b']);
    expect(moveState(draft, 0, -1)).toBe(draft);
  });

  it('sends a plain set_states when states are only renamed, added or removed', () => {
    const draft = [{ name: 'leave', from: 0 }, { name: 'stay', from: 1 }];
    expect(statesOps(doc, doc.nodes[0], draft)).toEqual({ action: 'set_states', args: { name: 'D', states: ['leave', 'stay'] } });
    expect(isReorder([...draft, { name: 'x', from: null }], 2)).toBe(false);
  });

  it('refuses a reorder whose child table is not loaded', () => {
    expect(statesOps(doc, doc.nodes[0], moveState(draftStatesOf(['go', 'stay']), 0, 1))).toBeNull();
  });

  it('reorders a decision\'s options and keeps each utility with its option (#908)', () => {
    const loaded: NetworkDoc = {
      ...doc,
      nodes: [doc.nodes[0], { ...doc.nodes[1], table: { rows: [{ given: { D: 'go' }, probabilities: [5] }, { given: { D: 'stay' }, probabilities: [-1] }], defaultTable: false } }],
    };
    const op = statesOps(loaded, loaded.nodes[0], moveState(draftStatesOf(['go', 'stay']), 0, 1))!;
    expect(op.action).toBe('batch');
    const actions = (op.args as { actions: { action: string; args: Record<string, unknown> }[] }).actions;
    expect(actions[0]).toEqual({ action: 'set_states', args: { name: 'D', states: ['stay', 'go'] } });
    // each utility stays with its option, whatever the order
    expect(actions[1]).toEqual({ action: 'set_cpt', args: { node: 'U', rows: [{ given: { D: 'go' }, probabilities: [5] }, { given: { D: 'stay' }, probabilities: [-1] }] } });
  });
});

describe('utility tables (#908)', () => {
  it('reads any finite number, negative and with a decimal comma', () => {
    expect(parseUtility('-12,5')).toBe(-12.5);
    expect(parseUtility('1e3')).toBe(1000);
    expect(parseUtility('+.5')).toBe(0.5);
    for (const bad of ['', 'x', '1-2', '--1', 'Infinity', '1e999']) {
      expect(parseUtility(bad), bad).toBeNull();
    }
  });

  it('sends one value per row, untouched rows exactly', () => {
    const utility = { defaultTable: false, rows: [{ given: { D: 'go' }, probabilities: [1 / 3] }, { given: { D: 'stay' }, probabilities: [0] }] };
    const draft = draftOf(utility);
    expect(utilityChanged(draft, utility)).toBe(false);
    const edited = draft.map((r, i) => (i === 1 ? { ...r, cells: ['-7'], exact: [null] } : r));
    expect(utilityValue(edited[1])).toBe(-7);
    expect(utilityChanged(edited, utility)).toBe(true);
    expect(setUtilityOp('U', edited)).toEqual({ action: 'set_cpt', args: { node: 'U', rows: [{ given: { D: 'go' }, probabilities: [1 / 3] }, { given: { D: 'stay' }, probabilities: [-7] }] } });
  });
});
