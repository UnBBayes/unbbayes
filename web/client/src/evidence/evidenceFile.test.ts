import { describe, expect, it } from 'vitest';

import type { NetworkDoc } from '../protocol/types';
import { capped, evidenceFileText, parseEvidenceFile } from './evidenceFile';

const doc = {
  name: 'Asia',
  nodes: [
    { name: 'X', type: 'chance', states: ['yes', 'no'] },
    { name: 'S', type: 'chance', states: ['yes', 'no'] },
    { name: 'D', type: 'chance', states: ['yes', 'no'] },
  ],
  evidence: { X: 'yes', S: { not: 'no' } },
} as unknown as NetworkDoc;

describe('evidence files (#962)', () => {
  it('writes the observed states in the desktop format and says what it left out', () => {
    const { text, skipped } = evidenceFileText(doc);
    expect(text).toBe('# UnBBayes evidence for Asia: one "Node: state" per line\nX: yes\n');
    expect(skipped).toEqual(['S']);
  });

  it('reads names, positions from 1 (as EvidenceIO), quotes and comments, and reports what it skips', () => {
    const parsed = parseEvidenceFile('# a comment\nX: yes\nS 2 # inline\nD: "no"\nMoon: full\nX: maybe\nX: 0\n', doc);
    expect(parsed.evidence).toEqual({ X: 'yes', S: 'no', D: 'no' });
    expect(parsed.unknownNodes).toEqual(['Moon']);
    expect(parsed.unknownStates).toEqual(['X: maybe', 'X: 0']);
  });

  it('reads back what it writes', () => {
    expect(parseEvidenceFile(evidenceFileText(doc).text, doc).evidence).toEqual({ X: 'yes' });
  });

  it('writes a name the desktop would misread by its index, so both readers get it back (TL review)', () => {
    const odd = {
      name: 'Odd',
      nodes: [
        { name: 'N', type: 'chance', states: ['1', '2', '3'] },
        { name: 'R', type: 'chance', states: ['0-10', '10-20'] },
        { name: 'P', type: 'chance', states: ['sim', 'não'] },
        { name: 'Q', type: 'chance', states: ['State 0', 'State 1'] },
      ],
      evidence: { N: '2', R: '10-20', P: 'não', Q: 'State 1' },
    } as unknown as NetworkDoc;
    const { text } = evidenceFileText(odd);
    expect(text).toContain('N: 2 # 2\n');
    expect(text).toContain('R: 2 # 10-20\n');
    expect(text).toContain('P: 2 # não\n');
    expect(text).toContain('Q: 2 # State 1\n');
    expect(parseEvidenceFile(text, odd).evidence).toEqual(odd.evidence);
  });

  it('caps a list, saying how many more there were', () => {
    expect(capped([1, 2, 3], 2)).toEqual({ shown: [1, 2], more: 1 });
    expect(capped([1], 2)).toEqual({ shown: [1], more: 0 });
  });
});
