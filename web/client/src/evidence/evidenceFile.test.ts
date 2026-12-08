import { describe, expect, it } from 'vitest';

import type { NetworkDoc } from '../protocol/types';
import { evidenceFileText, parseEvidenceFile } from './evidenceFile';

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

  it('reads names, indexes from 0, quotes and comments, and reports what it skips', () => {
    const parsed = parseEvidenceFile('# a comment\nX: yes\nS 1 # inline\nD: "no"\nMoon: full\nX: maybe\n', doc);
    expect(parsed.evidence).toEqual({ X: 'yes', S: 'no', D: 'no' });
    expect(parsed.unknownNodes).toEqual(['Moon']);
    expect(parsed.unknownStates).toEqual(['X: maybe']);
  });

  it('reads back what it writes', () => {
    expect(parseEvidenceFile(evidenceFileText(doc).text, doc).evidence).toEqual({ X: 'yes' });
  });
});
