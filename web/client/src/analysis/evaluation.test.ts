import { describe, expect, it } from 'vitest';

import type { NetworkDoc } from '../protocol/types';
import { evaluationArgs, initialSetup } from './evaluation';

const node = (name: string, type = 'chance') => ({ name, type, states: ['yes', 'no'], parents: [], children: [], x: 0, y: 0 });

const doc: NetworkDoc = {
  networkId: 'n',
  version: 1,
  name: 'asia',
  nodes: [node('A'), node('S'), node('L'), node('X'), node('D')],
  edges: [],
  evidence: { D: 'yes', S: { not: 'no' } },
  defaultTables: [],
};

describe('initialSetup', () => {
  it('picks the first chance node and keeps observed states as conditions', () => {
    const setup = initialSetup(doc);
    expect(setup.target).toBe('A');
    expect(setup.conditions).toEqual({ A: '', S: '', L: '', X: '', D: 'yes' });
    expect(setup.method).toBe('approximate');
    expect(setup.sampleSize).toBe('10000');
  });

  it('takes the asked target, without its own finding as a condition', () => {
    expect(initialSetup(doc, 'D')).toMatchObject({ target: 'D', conditions: { D: '' } });
  });
});

describe('evaluationArgs', () => {
  it('sends target, evidence in node order, conditions and costs', () => {
    const setup = { ...initialSetup(doc, 'L'), evidence: { X: true, A: true }, costs: { X: '30', A: '0' }, seed: '61' };
    expect(evaluationArgs(doc, setup)).toEqual({
      args: { target: 'L', evidence: ['A', 'X'], conditions: { D: 'yes' }, costs: { X: 30 }, sampleSize: 10000, seed: 61 },
    });
  });

  it('drops a condition on an evidence node and sends no sample fields for exact', () => {
    const setup = { ...initialSetup(doc, 'L'), evidence: { D: true }, method: 'exact' as const, seed: '5' };
    expect(evaluationArgs(doc, setup)).toEqual({ args: { target: 'L', evidence: ['D'], method: 'exact' } });
  });

  it('sends no conditions for exact, which would drop them (TL review)', () => {
    const setup = { ...initialSetup(doc, 'L'), evidence: { X: true }, method: 'exact' as const };
    expect(setup.conditions.D).toBe('yes');
    expect(evaluationArgs(doc, setup)).toEqual({ args: { target: 'L', evidence: ['X'], method: 'exact' } });
  });

  it('names the first problem', () => {
    const base = initialSetup(doc, 'L');
    expect(evaluationArgs(doc, base)).toEqual({ problem: 'evidence' });
    expect(evaluationArgs(doc, { ...base, target: 'Nope' })).toEqual({ problem: 'target' });
    const withEvidence = { ...base, evidence: { X: true } };
    expect(evaluationArgs(doc, { ...withEvidence, sampleSize: '2.5' })).toEqual({ problem: 'sampleSize' });
    expect(evaluationArgs(doc, { ...withEvidence, sampleSize: '0' })).toEqual({ problem: 'sampleSize' });
    expect(evaluationArgs(doc, { ...withEvidence, seed: 'x' })).toEqual({ problem: 'seed' });
    expect(evaluationArgs(doc, { ...withEvidence, costs: { X: '-1' } })).toEqual({ problem: 'cost' });
  });
});
