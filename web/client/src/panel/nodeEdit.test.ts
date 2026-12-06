import type { NetworkNode } from '../protocol/types';
import { changed, draftOf, format, normalizeRow, parseCell, renameOp, rowOk, rowSum, setCell, setCptOp, setStatesOp, statesProblem, validName } from './nodeEdit';

const table = {
  defaultTable: false,
  rows: [
    { given: { Rain: 'yes' }, probabilities: [0.9, 0.1] },
    { given: { Rain: 'no' }, probabilities: [1 / 3, 2 / 3] },
  ],
};

const wet: NetworkNode = { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 0, y: 0, table };

describe('table drafts', () => {
  it('shows each probability with at most six decimals', () => {
    expect(draftOf(table)).toEqual([
      { given: { Rain: 'yes' }, cells: ['0.9', '0.1'] },
      { given: { Rain: 'no' }, cells: ['0.333333', '0.666667'] },
    ]);
    expect(format(0.5)).toBe('0.5');
    expect(format(1)).toBe('1');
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
    expect(rowSum({ given: {}, cells: ['0.2', '0.3'] })).toBeCloseTo(0.5);
    expect(rowOk({ given: {}, cells: ['0.2', '0.3'] })).toBe(false);
    expect(rowOk({ given: {}, cells: ['0.99995', '0'] })).toBe(true);
    expect(rowOk({ given: {}, cells: ['0.9998', '0'] })).toBe(false);
    expect(rowSum({ given: {}, cells: ['0.2', 'x'] })).toBeNull();
  });

  it('normalizes a row by its sum, and leaves rows it cannot', () => {
    expect(normalizeRow({ given: {}, cells: ['1', '3'] }).cells).toEqual(['0.25', '0.75']);
    expect(normalizeRow({ given: {}, cells: ['0.2', '0.3', '0.5'] }).cells).toEqual(['0.2', '0.3', '0.5']);
    expect(normalizeRow({ given: {}, cells: ['1', '1', '1'] }).cells).toEqual(['0.333333', '0.333333', '0.333333']);
    const zero = { given: {}, cells: ['0', '0'] };
    expect(normalizeRow(zero)).toBe(zero);
    const bad = { given: {}, cells: ['x', '1'] };
    expect(normalizeRow(bad)).toBe(bad);
    const negative = { given: {}, cells: ['-1', '2'] };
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

  it('sends set_cpt with rows keyed by the parents and normalize for the rounding', () => {
    const draft = setCell(setCell(draftOf(table), 0, 0, '0.8'), 0, 1, '0.2');
    expect(setCptOp('WetGrass', draft)).toEqual({
      action: 'set_cpt',
      args: {
        node: 'WetGrass',
        rows: [
          { given: { Rain: 'yes' }, probabilities: [0.8, 0.2] },
          { given: { Rain: 'no' }, probabilities: [0.333333, 0.666667] },
        ],
        normalize: true,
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
