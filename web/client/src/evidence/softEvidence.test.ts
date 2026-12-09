import { likelihoodText, modeOf, parseWeight, shares, softEvidenceOp, softValues, weightsOf, weightsProblem } from './softEvidence';

describe('soft evidence (#906)', () => {
  const states = ['yes', 'no', 'maybe'];

  it('starts from the current finding as weights, or all ones', () => {
    expect(weightsOf(states, null)).toEqual(['1', '1', '1']);
    expect(weightsOf(states, 'no')).toEqual(['0', '1', '0']);
    expect(weightsOf(states, { not: 'no' })).toEqual(['1', '0', '1']);
    expect(weightsOf(states, { likelihood: [0.8, 0.2, 0] })).toEqual(['0.8', '0.2', '0']);
    // a likelihood that no longer fits the states is not used
    expect(weightsOf(states, { likelihood: [0.8, 0.2] })).toEqual(['1', '1', '1']);
  });

  it('reads weights of 0 or more, with a dot or a comma', () => {
    expect(parseWeight('0.25')).toBe(0.25);
    expect(parseWeight(' 3 ')).toBe(3);
    expect(parseWeight('0,5')).toBe(0.5);
    expect(parseWeight('1e-3')).toBe(0.001);
    expect(parseWeight('.5')).toBe(0.5);
    expect(parseWeight('')).toBeNull();
    expect(parseWeight('-1')).toBeNull();
    expect(parseWeight('abc')).toBeNull();
    expect(parseWeight('Infinity')).toBeNull();
    expect(parseWeight('.')).toBeNull();
  });

  it('refuses unreadable weights and all zeros, as the service does', () => {
    expect(weightsProblem(['1', '0', '2'])).toBeNull();
    expect(weightsProblem(['1', 'x', '2'])).toBe('invalid');
    expect(weightsProblem(['0', '0', '0'])).toBe('allZero');
    expect(softEvidenceOp('A', ['0', '0', '0'])).toBeNull();
  });

  it('sends one set_evidence with the weights in state order', () => {
    expect(softEvidenceOp('A', ['4', '1', '0'])).toEqual({
      action: 'set_evidence',
      args: { evidence: { A: { likelihood: [4, 1, 0] } } },
    });
  });

  it('shows each weight as a share of their sum', () => {
    expect(shares(['3', '1'])).toEqual([0.75, 0.25]);
    expect(shares(['0', 'x'])).toEqual([0, 0]);
  });

  it('writes a likelihood as ratios for tooltips', () => {
    expect(likelihoodText({ likelihood: [0.8, 0.2] })).toBe('0.8 : 0.2');
    expect(likelihoodText({ likelihood: [1 / 3, 2 / 3] })).toBe('0.3333 : 0.6667');
    expect(likelihoodText('yes')).toBeNull();
    expect(likelihoodText(null)).toBeNull();
  });
});

describe('soft evidence by Jeffrey\'s rule (#967)', () => {
  it('reads and writes {soft}', () => {
    expect(softEvidenceOp('Rain', ['0.7', '0.3'], 'soft')).toEqual({ action: 'set_evidence', args: { evidence: { Rain: { soft: [0.7, 0.3] } } } });
    expect(softValues({ soft: [1, 2] })).toEqual([1, 2]);
    expect(softValues('yes')).toBeNull();
    expect(likelihoodText({ soft: [0.7, 0.3] })).toBe('0.7 : 0.3');
    expect(weightsOf(['a', 'b'], { soft: [0.7, 0.3] })).toEqual(['0.7', '0.3']);
    expect(modeOf({ soft: [1, 1] })).toBe('soft');
    expect(modeOf({ likelihood: [1, 1] })).toBe('likelihood');
  });
});
