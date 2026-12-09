import { describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import type { NetworkDoc } from '../protocol/types';
import { MAX_PROBLEMS, MAX_SCENARIOS, parseScenarioCsv, resultsCsv } from './scenarios';

const doc = {
  nodes: [
    { name: 'X', type: 'chance', states: ['yes', 'no'] },
    { name: 'Smoker', type: 'chance', states: ['yes', 'no'] },
    { name: 'U', type: 'utility', states: ['Utility'] },
  ],
} as unknown as NetworkDoc;
const en = messagesFor('en');
const texts = { unknownColumn: en.scenariosUnknownColumn, unknownState: en.scenariosUnknownState, noRows: en.scenariosNoRows, tooMany: en.scenariosTooMany };

describe('scenario CSV (#962)', () => {
  it('refuses more scenarios than one call takes, and keeps at most MAX_PROBLEMS problems', () => {
    const rows = (n: number) => 'X\n' + 'yes\n'.repeat(n);
    expect(parseScenarioCsv(rows(MAX_SCENARIOS), doc, texts).scenarios).toHaveLength(MAX_SCENARIOS);
    const tooMany = parseScenarioCsv(rows(MAX_SCENARIOS + 1), doc, texts);
    expect(tooMany.scenarios).toEqual([]);
    expect(tooMany.problems).toEqual(['The file has 1,001 scenarios; at most 1,000 run at once. Split it into smaller files.']);
    const bad = parseScenarioCsv('X\n' + 'maybe\n'.repeat(500), doc, texts);
    expect(bad.problems).toHaveLength(MAX_PROBLEMS);
    expect(bad.problemCount).toBe(500);
  });

  it('reads the desktop tab-separated form, ? and blanks as unknown, case ignored', () => {
    const file = parseScenarioCsv('x\tSMOKER\nYes\t?\n\tno\n', doc, texts);
    expect(file.problems).toEqual([]);
    expect(file.columns).toEqual(['X', 'Smoker']);
    expect(file.scenarios).toEqual([{ X: 'yes' }, { Smoker: 'no' }]);
  });

  it('reads commas, semicolons and quotes', () => {
    expect(parseScenarioCsv('X,Smoker\r\n"yes",no\r\n', doc, texts).scenarios).toEqual([{ X: 'yes', Smoker: 'no' }]);
    expect(parseScenarioCsv('X;Smoker\nyes;no\n', doc, texts).scenarios).toEqual([{ X: 'yes', Smoker: 'no' }]);
  });

  it('refuses unknown columns, utility nodes, unknown states and empty files', () => {
    expect(parseScenarioCsv('X,U,Moon\nmaybe,1,2\n', doc, texts).problems).toEqual([
      en.scenariosUnknownColumn('U'),
      en.scenariosUnknownColumn('Moon'),
      en.scenariosUnknownState(1, 'X', 'maybe'),
    ]);
    expect(parseScenarioCsv('X\n', doc, texts).problems).toEqual([en.scenariosNoRows]);
  });

  it('writes the results with the evidence and an "impossible" row', () => {
    const file = parseScenarioCsv('X\nyes\nno\n', doc, texts);
    const csv = resultsCsv(
      file,
      {
        targets: [{ node: 'Smoker', states: ['yes', 'no'] }],
        scenarios: [{ posteriors: [{ node: 'Smoker', probabilities: [0.6, 0.4] }], probabilityOfEvidence: 0.1 }, { error: 'x' }],
      },
      'impossible',
    );
    expect(csv).toBe('scenario,X,P(Smoker=yes),P(Smoker=no),P(evidence)\n1,yes,0.6,0.4,0.1\n2,no,impossible,impossible,impossible\n');
  });
});
