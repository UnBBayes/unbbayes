import type { NetworkDoc } from '../protocol/types';
import { MAX_CLIP_CHARS, MAX_OP_CHARS, copyNodes, isOversizedClip, opChars, parseClip, pasteOps } from './clipboard';
import { exportFrame, imageFileName, svgBlob } from './exportImage';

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
  it('copies the nodes, the arcs between them, and the tables whose parents come along', () => {
    const clip = copyNodes(doc, ['Rain', 'Wet', 'Pick'])!;
    expect(clip.nodes.map((n) => n.name)).toEqual(['Rain', 'Wet', 'Pick']);
    expect(clip.nodes[2]).toEqual({ name: 'Pick', type: 'decision', states: ['a', 'b'], x: 300, y: 20 });
    expect(clip.edges).toEqual([{ from: 'Rain', to: 'Wet' }]);
    expect(clip.nodes[0]).toMatchObject({ description: 'Did it rain?', rows: [{ given: {}, probabilities: [0.2, 0.8] }] });
    expect(clip.nodes[1].rows).toHaveLength(2);

    // without its parent a table can't be used, and no arc comes along
    const alone = copyNodes(doc, ['Wet'])!;
    expect(alone.nodes[0].rows).toBeUndefined();
    expect(alone.edges).toEqual([]);
    expect(copyNodes(doc, ['Nope'])).toBeNull();
  });

  it('pastes decision and utility nodes with their types, and a utility table (#908)', () => {
    const id: NetworkDoc = {
      ...doc,
      nodes: [
        { name: 'Go', type: 'decision', states: ['yes', 'no'], parents: [], children: ['Pay'], x: 0, y: 0 },
        { name: 'Pay', type: 'utility', states: ['Utility'], parents: ['Go'], children: [], x: 0, y: 100, table: { rows: [{ given: { Go: 'yes' }, probabilities: [10] }, { given: { Go: 'no' }, probabilities: [-2] }], defaultTable: false } },
      ],
      edges: [{ from: 'Go', to: 'Pay' }],
    };
    const clip = parseClip(JSON.stringify(copyNodes(id, ['Go', 'Pay'])))!;
    const actions = (pasteOps(id, clip, { x: 0, y: 0 })!.op.args as { actions: { action: string; args: Record<string, unknown> }[] }).actions;
    expect(actions[0]).toEqual({ action: 'add_node', args: { name: 'Go_copy', type: 'decision', states: ['yes', 'no'], x: 0, y: 0 } });
    expect(actions[1]).toEqual({ action: 'add_node', args: { name: 'Pay_copy', type: 'utility', x: 0, y: 100 } });
    expect(actions[2]).toEqual({ action: 'add_edge', args: { from: 'Go_copy', to: 'Pay_copy' } });
    expect(actions[3]).toEqual({ action: 'set_cpt', args: { node: 'Pay_copy', rows: [{ given: { Go_copy: 'yes' }, probabilities: [10] }, { given: { Go_copy: 'no' }, probabilities: [-2] }] } });
    expect(parseClip(JSON.stringify({ ...clip, nodes: [{ ...clip.nodes[0], type: 'banana' }] }))).toBeNull();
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

  it('refuses a clip that is malformed anywhere, so a paste never throws on it', () => {
    const node = { name: 'A', states: ['yes', 'no'], x: 0, y: 0 };
    const clip = (nodes: unknown[], edges: unknown[] = []) => JSON.stringify({ kind: 'unbbayes/nodes', nodes, edges });
    expect(parseClip(clip([node]))).not.toBeNull();
    for (const bad of [
      clip([{ ...node, rows: 5 }]),
      clip([{ ...node, rows: [{}] }]),
      clip([{ ...node, rows: [{ given: { P: 1 }, probabilities: [0.5, 0.5] }] }]),
      clip([{ ...node, rows: [{ given: {}, probabilities: [0.5, 'x'] }] }]),
      clip([{ ...node, rows: [{ given: {}, probabilities: [0.5, null] }] }]),
      clip([{ ...node, description: 7 }]),
      clip([node], [null]),
      clip([node], [{ from: 'A' }]),
      clip([node], [{ from: 'A', to: 3 }]),
      clip([node, node]),
      clip([null]),
      clip([{ ...node, x: '1' }]),
      '{"kind":"unbbayes/nodes","nodes":[],"edges":{}}',
      'null',
      '[]',
    ]) {
      expect(parseClip(bad), bad).toBeNull();
    }
    // nothing it accepts makes pasteOps throw
    const ok = parseClip(clip([{ ...node, description: 'd', rows: [{ given: {}, probabilities: [0.5, 0.5] }] }]))!;
    expect(() => pasteOps(doc, ok, { x: 0, y: 0 })).not.toThrow();
  });

  it('does not parse clipboard text over the limit, but knows a huge clip of its own', () => {
    const node = { name: 'A', states: ['yes', 'no'], x: 0, y: 0, description: 'x'.repeat(MAX_CLIP_CHARS) };
    const text = JSON.stringify({ kind: 'unbbayes/nodes', nodes: [node], edges: [] });
    expect(parseClip(text)).toBeNull();
    expect(isOversizedClip(text)).toBe(true);
    expect(isOversizedClip('x'.repeat(MAX_CLIP_CHARS + 1))).toBe(false);
    expect(isOversizedClip(JSON.stringify(copyNodes(doc, ['Rain'])))).toBe(false);
  });

  it('measures the op as the store sends it', () => {
    const pasted = pasteOps(doc, copyNodes(doc, ['Rain', 'Wet'])!, { x: 0, y: 0 })!;
    expect(opChars(pasted.op)).toBe(JSON.stringify({ type: 'op', ...pasted.op }).length);
    expect(opChars(pasted.op)).toBeLessThan(MAX_OP_CHARS);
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

  it('turns html-to-image\'s SVG data URL into a file', async () => {
    const blob = svgBlob('data:image/svg+xml;charset=utf-8,' + encodeURIComponent('<svg a="%"/>'));
    expect(blob.type).toBe('image/svg+xml');
    expect(await blob.text()).toBe('<svg a="%"/>');
  });

  it('puts the background under the whole SVG, not on the moved viewport (#958)', async () => {
    const url = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent('<svg width="10"><foreignObject/></svg>');
    expect(await svgBlob(url, '#F6F7F9').text()).toBe('<svg width="10"><rect width="100%" height="100%" fill="#F6F7F9"/><foreignObject/></svg>');
    expect(await svgBlob(url, 'rgb(1, 2, 3)"/><script>').text()).toContain('fill="rgb(1, 2, 3)script"');
    expect(await svgBlob(url).text()).toBe('<svg width="10"><foreignObject/></svg>');
  });
});
