import { vi } from 'vitest';
import { act, fireEvent, render, screen, within } from '@testing-library/react';

import { messagesFor } from '../i18n';
import { connectedStore } from '../test/fakeSocket';
import type { NetworkDoc } from '../protocol/types';
import { AnalysisPanel } from './AnalysisPanel';
import { findingText, impactTargets, initialRoles, outcome, points, separationArgs } from './analysis';

const table = { rows: [], defaultTable: true };
const garden: NetworkDoc = {
  networkId: 'n1',
  version: 3,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['WetGrass'], x: 0, y: 0, table },
    { name: 'Sprinkler', type: 'chance', states: ['on', 'off'], parents: [], children: ['WetGrass'], x: 0, y: 0, table },
    { name: 'WetGrass', type: 'chance', states: ['wet', 'dry'], parents: ['Rain', 'Sprinkler'], children: [], x: 0, y: 0, table },
  ],
  edges: [
    { from: 'Rain', to: 'WetGrass' },
    { from: 'Sprinkler', to: 'WetGrass' },
  ],
  evidence: { WetGrass: 'wet' },
  defaultTables: [],
};

const en = messagesFor('en');

describe('analysis helpers (#907)', () => {
  it('offers chance nodes without evidence as targets', () => {
    expect(impactTargets(garden)).toEqual(['Rain', 'Sprinkler']);
  });

  it('starts with the observed nodes given, and builds d_separated arguments in node order', () => {
    const roles = initialRoles({ ...garden, evidence: { WetGrass: 'wet', Rain: { likelihood: [1, 2] } } });
    expect(roles).toEqual({ Rain: '', Sprinkler: '', WetGrass: 'z' });
    expect(separationArgs(garden, roles)).toBeNull();
    expect(separationArgs(garden, { Rain: 'y', Sprinkler: 'x', WetGrass: 'z' })).toEqual({ x: ['Sprinkler'], y: ['Rain'], z: ['WetGrass'] });
  });

  it('writes findings and changes for the impact table', () => {
    expect(findingText('wet', 'soft')).toBe('wet');
    expect(findingText({ not: 'wet' }, 'soft')).toBe('≠ wet');
    expect(findingText({ likelihood: [0.8, 0.2] }, 'soft')).toBe('soft 0.8 : 0.2');
    expect(points(0.1234)).toBe('+12.3');
    expect(points(-0.04)).toBe('−4.0');
    expect(points(0)).toBe('0.0');
  });

  it('reads an answer as data or as the service’s reason', () => {
    expect(outcome({ type: 'accepted', networkId: 'n1', version: 1, clientOpId: 'r', logged: false, duplicate: false, result: { ok: true, action: 'x', data: { a: 1 } } })).toEqual({ ok: true, data: { a: 1 } });
    expect(
      outcome({ type: 'rejected', networkId: 'n1', version: 1, clientOpId: 'r', logged: false, duplicate: false, error: { code: 'invalid_arguments', message: 'Bad.', hint: 'Fix it.' } }),
    ).toEqual({ ok: false, error: 'Bad. Fix it.' });
  });
});

describe('AnalysisPanel (#907)', () => {
  function setup(doc: NetworkDoc = garden) {
    const { store, socket, join } = connectedStore();
    join(doc);
    const onFind = vi.fn();
    const onHighlight = vi.fn();
    const onClose = vi.fn();
    const view = render(<AnalysisPanel store={store} doc={doc} messages={en} enabled onFind={onFind} onHighlight={onHighlight} onClose={onClose} />);
    const reply = (data: Record<string, unknown>) => {
      const op = socket().ops().at(-1)!;
      socket().answer('accepted', op, doc.version, { logged: false, result: { ok: true, action: op.action, data } });
    };
    return { socket, onFind, onHighlight, onClose, reply, view, store };
  }

  it('explains a probability with evidence_impact, links the nodes and highlights the paths', async () => {
    const { socket, onFind, onHighlight, reply } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.change(panel.getByLabelText('Target'), { target: { value: 'Sprinkler' } });
    fireEvent.change(panel.getByLabelText('State'), { target: { value: 'on' } });
    fireEvent.click(panel.getByRole('button', { name: 'Explain' }));
    expect(socket().ops().at(-1)).toMatchObject({ action: 'evidence_impact', args: { target: 'Sprinkler', state: 'on' } });
    expect(panel.getByText('Working…')).toBeTruthy();

    await act(async () =>
      reply({
        target: 'Sprinkler', state: 'on', with: 0.43, prior: 0.1, biggest: 'WetGrass', pathNodes: ['WetGrass', 'Sprinkler'],
        impacts: [{ node: 'WetGrass', finding: 'wet', with: 0.43, without: 0.1, difference: 0.33, direction: 'up', dSeparated: false, paths: [{ nodes: ['WetGrass', 'Sprinkler'], text: 'WetGrass <- Sprinkler' }], morePaths: false }],
      }),
    );
    expect(panel.getByText('P(Sprinkler = on | evidence) = 43.0%, prior 10.0%.')).toBeTruthy();
    expect(panel.getByText('+33.0 pp')).toBeTruthy();
    expect(panel.getByText('WetGrass <- Sprinkler')).toBeTruthy();
    expect(onHighlight).toHaveBeenLastCalledWith(['Sprinkler', 'WetGrass', 'Sprinkler']);
    fireEvent.click(panel.getByRole('button', { name: 'WetGrass' }));
    expect(onFind).toHaveBeenCalledWith('WetGrass');
  });

  it('tests d-separation with the observed nodes given, and lists the separated nodes', async () => {
    const { socket, reply } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Independence' }));
    expect((panel.getByLabelText('WetGrass in Z') as HTMLInputElement).checked).toBe(true);
    expect((panel.getByRole('button', { name: 'Test' }) as HTMLButtonElement).disabled).toBe(true);
    expect(panel.getByText('Mark at least one node as X.')).toBeTruthy();

    fireEvent.click(panel.getByLabelText('Rain in X'));
    fireEvent.click(panel.getByLabelText('Sprinkler in Y'));
    fireEvent.click(panel.getByRole('button', { name: 'Test' }));
    expect(socket().ops().at(-1)).toMatchObject({ action: 'd_separated', args: { x: ['Rain'], y: ['Sprinkler'], z: ['WetGrass'] } });
    await act(async () => reply({ x: ['Rain'], y: ['Sprinkler'], z: ['WetGrass'], dSeparated: false, dSeparatedFromX: [] }));
    expect(panel.getByText('Rain and Sprinkler are not d-separated given WetGrass.')).toBeTruthy();
    expect(panel.getByText('None.')).toBeTruthy();

    // a node has one role: marking it X takes it out of Y
    fireEvent.click(panel.getByLabelText('Sprinkler in X'));
    expect((panel.getByLabelText('Sprinkler in Y') as HTMLInputElement).checked).toBe(false);
    fireEvent.click(panel.getByLabelText('WetGrass in Z'));
    fireEvent.click(panel.getByRole('button', { name: 'Test' }));
    // without a Y only the list is asked for
    expect(socket().ops().at(-1)!.args).toEqual({ x: ['Rain', 'Sprinkler'], z: [] });
  });

  it('checks the network, names each problem and says when the network changed since', async () => {
    const { socket, reply, onHighlight, view, store } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Check' }));
    fireEvent.click(panel.getByRole('button', { name: 'Check network' }));
    expect(socket().ops().at(-1)).toMatchObject({ action: 'check_network' });
    await act(async () =>
      reply({ count: 2, compiles: true, notListed: 0, problems: [
        { node: 'WetGrass', kind: 'default_table', problem: 'The table of WetGrass was never filled in.', fix: 'Ask the user.' },
        { node: null, kind: 'something_new', problem: 'Something else.', fix: '' },
      ] }),
    );
    expect(panel.getByText('2 problems found. It compiles.')).toBeTruthy();
    expect(panel.getByText('Table never filled in')).toBeTruthy();
    expect(panel.getByText('something_new')).toBeTruthy();
    expect(panel.queryByText('Ask the user.')).toBeNull();
    expect(onHighlight).toHaveBeenLastCalledWith(['WetGrass']);

    view.rerender(<AnalysisPanel store={store} doc={{ ...garden, version: 4 }} messages={en} enabled onFind={() => {}} onHighlight={onHighlight} onClose={() => {}} />);
    expect(panel.getByText('The network changed since this ran.')).toBeTruthy();
    fireEvent.click(panel.getByRole('button', { name: 'Run again' }));
    expect(socket().ops().filter((o) => o.action === 'check_network')).toHaveLength(2);
  });

  it('evaluates a target from evidence nodes with conditions and costs, as the desktop (#968)', async () => {
    const { socket, reply, onHighlight } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Evaluation' }));
    fireEvent.change(panel.getByLabelText('Target'), { target: { value: 'Rain' } });
    // the observed state is the starting condition
    expect((panel.getByLabelText('Condition on WetGrass') as HTMLSelectElement).value).toBe('wet');
    expect((panel.getByRole('button', { name: 'Evaluate' }) as HTMLButtonElement).disabled).toBe(true);
    expect(panel.getByText('Mark at least one evidence node.')).toBeTruthy();

    fireEvent.click(panel.getByLabelText('Sprinkler is evidence'));
    fireEvent.change(panel.getByLabelText('Cost of observing Sprinkler'), { target: { value: '5' } });
    fireEvent.change(panel.getByLabelText('Seed (optional)'), { target: { value: '61' } });
    fireEvent.click(panel.getByRole('button', { name: 'Evaluate' }));
    expect(socket().ops().at(-1)).toMatchObject({
      action: 'evaluate',
      args: { target: 'Rain', evidence: ['Sprinkler'], conditions: { WetGrass: 'wet' }, costs: { Sprinkler: 5 }, sampleSize: 10000, seed: 61 },
    });
    await act(async () =>
      reply({
        target: 'Rain', states: ['yes', 'no'], confusionMatrix: [[0.7, 0.2], [0.3, 0.8]], pcc: 0.75, method: 'approximate',
        sampleSize: 10000, seed: 61, standardError: 0.004, unsampledStates: [], conditions: { WetGrass: 'wet' },
        evidence: [{ node: 'Sprinkler', marginalPcc: 0.6, marginalImprovement: 0.15, individualPcc: 0.75, cost: 5, costRate: 0.0666667 }],
      }),
    );
    expect(panel.getByText('Probability of correct classification (PCC): 75.0%')).toBeTruthy();
    expect(panel.getByText('Standard error 0.4%.')).toBeTruthy();
    expect(panel.getByRole('columnheader', { name: 'True: yes' })).toBeTruthy();
    expect(panel.getByRole('rowheader', { name: 'Points to no' })).toBeTruthy();
    expect(panel.getByText('80.0%')).toBeTruthy();
    expect(panel.getByText('+15.0 pp')).toBeTruthy();
    expect(panel.getByText('0.06667')).toBeTruthy();
    expect(onHighlight).toHaveBeenLastCalledWith(['Rain', 'Sprinkler']);

    // the exact method sends no sample fields, and a node that is evidence has no condition
    fireEvent.click(panel.getByLabelText('WetGrass is evidence'));
    expect((panel.getByLabelText('Condition on WetGrass') as HTMLSelectElement).disabled).toBe(true);
    fireEvent.change(panel.getByLabelText('Method'), { target: { value: 'exact' } });
    fireEvent.click(panel.getByRole('button', { name: 'Evaluate' }));
    expect(socket().ops().at(-1)!.args).toEqual({ target: 'Rain', evidence: ['Sprinkler', 'WetGrass'], costs: { Sprinkler: 5 }, method: 'exact' });
  });

  it('shows the service’s reason when it refuses, and clears the highlight when closed', async () => {
    const { socket, onHighlight, onClose, view } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('button', { name: 'Explain' }));
    const op = socket().ops().at(-1)!;
    await act(async () => socket().answer('rejected', op, 3, { error: { code: 'invalid_arguments', message: 'No.', hint: null } }));
    expect(panel.getByRole('alert').textContent).toBe('The service could not answer: No.');
    fireEvent.click(panel.getByRole('button', { name: 'Hide the analysis panel' }));
    expect(onClose).toHaveBeenCalled();
    view.unmount();
    expect(onHighlight).toHaveBeenLastCalledWith([]);
  });

  it('says so when every chance node has evidence', () => {
    setup({ ...garden, evidence: { Rain: 'yes', Sprinkler: 'on', WetGrass: 'wet' } });
    expect(screen.getByText('Every chance node has evidence, so there is nothing to explain.')).toBeTruthy();
  });

  it('runs CSV scenarios with query_scenarios and offers the results as a CSV (#962)', async () => {
    const { socket, reply } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Scenarios' }));
    expect((panel.getByRole('button', { name: 'Run scenarios' }) as HTMLButtonElement).disabled).toBe(true);
    const csv = new File(['rain\twetgrass\nyes\t?\n?\tDRY\n'], 'cases.csv', { type: 'text/csv' });
    await act(async () => {
      fireEvent.change(panel.getByLabelText('Load CSV…'), { target: { files: [csv] } });
    });
    expect(await panel.findByText('cases.csv: 2 scenarios')).toBeTruthy();
    // the node the file has no column for is chosen
    expect((panel.getByLabelText('Sprinkler') as HTMLInputElement).checked).toBe(true);
    expect((panel.getByLabelText('Rain') as HTMLInputElement).checked).toBe(false);
    fireEvent.click(panel.getByRole('button', { name: 'Run scenarios' }));
    expect(socket().ops().at(-1)).toMatchObject({
      action: 'query_scenarios',
      args: { scenarios: [{ Rain: 'yes' }, { WetGrass: 'dry' }], targets: ['Sprinkler'] },
    });
    await act(async () =>
      reply({
        targets: [{ node: 'Sprinkler', states: ['on', 'off'] }],
        scenarios: [{ posteriors: [{ node: 'Sprinkler', probabilities: [0.25, 0.75] }], probabilityOfEvidence: 0.2 }, { error: 'impossible' }],
      }),
    );
    expect(panel.getByRole('columnheader', { name: 'P(Sprinkler=on)' })).toBeTruthy();
    expect(panel.getByText('25.0%')).toBeTruthy();
    expect(panel.getByText('impossible')).toBeTruthy();
    expect((panel.getByRole('button', { name: 'Download results' }) as HTMLButtonElement).disabled).toBe(false);
  });

  it('names the columns and states a scenario file gets wrong', async () => {
    setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Scenarios' }));
    const csv = new File(['Rain,Moon\nmaybe,full\n'], 'bad.csv');
    await act(async () => {
      fireEvent.change(panel.getByLabelText('Load CSV…'), { target: { files: [csv] } });
    });
    const alert = await panel.findByRole('alert');
    expect(alert.textContent).toContain('The column “Moon” is not a chance or decision node of this network.');
    expect(alert.textContent).toContain('Row 1: Rain has no state “maybe”.');
    expect((panel.getByRole('button', { name: 'Run scenarios' }) as HTMLButtonElement).disabled).toBe(true);
  });

  it('shows the junction tree and the log, and rings a clique’s nodes (#965)', async () => {
    const { socket, reply, onHighlight } = setup();
    const panel = within(screen.getByRole('complementary', { name: 'Analysis' }));
    fireEvent.click(panel.getByRole('tab', { name: 'Junction tree' }));
    fireEvent.click(panel.getByRole('button', { name: 'Compile and show' }));
    expect(socket().ops().at(-1)).toMatchObject({ action: 'junction_tree' });
    await act(async () =>
      reply({
        log: 'Moralized with arcs:', logTruncated: false,
        cliques: [{ index: 0, nodes: ['Rain', 'Sprinkler', 'WetGrass'], entries: 8 }],
        separators: [],
      }),
    );
    expect(panel.getByText('1 clique, 0 separators.')).toBeTruthy();
    expect(panel.getByText('Moralized with arcs:')).toBeTruthy();
    fireEvent.click(panel.getByRole('button', { name: 'Clique 0: Rain, Sprinkler, WetGrass (8 entries)' }));
    expect(onHighlight).toHaveBeenLastCalledWith(['Rain', 'Sprinkler', 'WetGrass']);
  });
});
