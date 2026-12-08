import type { NetworkDoc } from '../protocol/types';
import { copyNodes, parseClip, pasteOps } from './clipboard';
import { exportFrame, imageFileName } from './exportImage';

const doc: NetworkDoc = {
  networkId: 'n1',
  version: 3,
  name: 'Garden',
  nodes: [
    { name: 'Rain', type: 'chance', states: ['yes', 'no'], parents: [], children: ['Wet'], x: 10, y: 20, description: 'Did it rain?', table: { rows: [{ given: {}, probabilities: [0.2, 0.8] }], defaultTable: false } },
    {
      name: 'Wet', type: 'chance', states: ['wet', 'dry'], parents: ['Rain'], children: [], x: 10, y: 200,
      table: { rows: [{ given: { Rain: 'yes' }, probabilities: [0.9, 0.1] }, { given: { Rain: 'no' }, probabilities: [0.1, 0.9] }], defaultTable: false },
    },
    { name: 'Pick', type: 'decision', states: ['a', 'b'], parents: [], children: [], x: 300, y: 20 },
  ],
  edges: [{ from: 'Rain', to: 'Wet' }],
  evidence: {},
  defaultTables: [],
};

describe('clipboard (#909)', () => {
  it('copies chance nodes, the arcs between them, and the tables whose parents come along', () => {
    const clip = copyNodes(doc, ['Rain', 'Wet', 'Pick'])!;
    expect(clip.nodes.map((n) => n.name)).toEqual(['Rain', 'Wet']);
    expect(clip.edges).toEqual([{ from: 'Rain', to: 'Wet' }]);
    expect(clip.nodes[0]).toMatchObject({ description: 'Did it rain?', rows: [{ given: {}, probabilities: [0.2, 0.8] }] });
    expect(clip.nodes[1].rows).toHaveLength(2);

    // without its parent a table can't be used, and no arc comes along
    const alone = copyNodes(doc, ['Wet'])!;
    expect(alone.nodes[0].rows).toBeUndefined();
    expect(alone.edges).toEqual([]);
    expect(copyNodes(doc, ['Pick'])).toBeNull();
  });

  it('pastes as one batch with free names, arcs and tables given by the new names', () => {
    const clip = parseClip(JSON.stringify(copyNodes(doc, ['Rain', 'Wet'])))!;
    const pasted = pasteOps({ ...doc, nodes: [...doc.nodes, { ...doc.nodes[0], name: 'Rain_copy' }] }, clip, { x: 40, y: 40 }, 'Paste')!;
    expect(pasted.names).toEqual(['Rain_copy2', 'Wet_copy']);
    const actions = (pasted.op.args as { actions: { action: string; args: Record<string, unknown> }[] }).actions;
    expect(pasted.op.args).toMatchObject({ name: 'Paste' });
    expect(actions[0]).toEqual({ action: 'add_node', args: { name: 'Rain_copy2', states: ['yes', 'no'], description: 'Did it rain?', x: 50, y: 60 } });
    expect(actions[2]).toEqual({ action: 'add_edge', args: { from: 'Rain_copy2', to: 'Wet_copy' } });
    expect(actions[4]).toEqual({
      action: 'set_cpt',
      args: { node: 'Wet_copy', rows: [{ given: { Rain_copy2: 'yes' }, probabilities: [0.9, 0.1] }, { given: { Rain_copy2: 'no' }, probabilities: [0.1, 0.9] }] },
    });
  });

  it('keeps a name that is free, as when pasting into another network', () => {
    const clip = copyNodes(doc, ['Rain'])!;
    const other = { ...doc, nodes: [] as NetworkDoc['nodes'], edges: [] };
    expect(pasteOps(other, clip, { x: 0, y: 0 })!.op).toMatchObject({ action: 'batch' });
    expect(pasteOps(other, clip, { x: 0, y: 0 })!.names).toEqual(['Rain']);
  });

  it('reads only its own clipboard text', () => {
    expect(parseClip('hello')).toBeNull();
    expect(parseClip('{"kind":"other","nodes":[],"edges":[]}')).toBeNull();
    expect(parseClip('{"kind":"unbbayes/nodes","nodes":[{"name":"A","states":"yes","x":0,"y":0}],"edges":[]}')).toBeNull();
    expect(parseClip(null)).toBeNull();
  });
});

describe('image export (#909)', () => {
  it('frames the network at zoom 1 with a margin, and shrinks a huge one', () => {
    expect(exportFrame({ x: 100, y: 50, width: 400, height: 200 })).toEqual({ width: 464, height: 264, transform: 'translate(-68px, -18px) scale(1)' });
    const huge = exportFrame({ x: 0, y: 0, width: 10000, height: 100 });
    expect(huge.width).toBeLessThanOrEqual(4096);
  });

  it('names the file after the network', () => {
    expect(imageFileName('Chest clinic', 'svg')).toBe('Chest clinic.svg');
    expect(imageFileName('a/b:c', 'png')).toBe('a_b_c.png');
    expect(imageFileName('  ', 'png')).toBe('network.png');
  });
});
