import { afterEach, describe, expect, it, vi } from 'vitest';
import type { NetworkNode } from '../protocol/types';
import { inLightTheme, networkHtml, printHtml, tableHtml } from './print';

function node(over: Partial<NetworkNode>): NetworkNode {
  return { name: 'N', type: 'chance', states: ['yes', 'no'], parents: [], children: [], x: 0, y: 0, ...over };
}

const labels = { probability: 'Probability' };

describe('tableHtml (#958)', () => {
  it('prints a root node as one column of probabilities', () => {
    const html = tableHtml(node({ name: 'Rain', table: { defaultTable: false, rows: [{ given: {}, probabilities: [0.2, 0.8] }] } }), labels)!;
    const doc = new DOMParser().parseFromString(html, 'text/html');
    expect(doc.querySelector('h1')?.textContent).toBe('Rain');
    expect(Array.from(doc.querySelectorAll('thead th')).map((t) => t.textContent)).toEqual(['Rain', 'Probability']);
    expect(Array.from(doc.querySelectorAll('tbody tr')).map((r) => r.textContent)).toEqual(['yes0.2000', 'no0.8000']);
  });

  it('prints the desktop orientation: a header row per parent, merged cells, a row per state', () => {
    const rows = [
      { given: { A: 'a1', B: 'b1' }, probabilities: [0.1, 0.9] },
      { given: { A: 'a1', B: 'b2' }, probabilities: [0.2, 0.8] },
      { given: { A: 'a2', B: 'b1' }, probabilities: [0.3, 0.7] },
      { given: { A: 'a2', B: 'b2' }, probabilities: [0.4, 0.6] },
    ];
    const html = tableHtml(node({ name: 'C', parents: ['A', 'B'], table: { defaultTable: false, rows } }), labels)!;
    const doc = new DOMParser().parseFromString(html, 'text/html');
    const head = Array.from(doc.querySelectorAll('thead tr'));
    expect(head).toHaveLength(2);
    expect(Array.from(head[0].querySelectorAll('th[scope=col]')).map((t) => [t.textContent, t.getAttribute('colspan')])).toEqual([
      ['a1', '2'],
      ['a2', '2'],
    ]);
    expect(Array.from(head[1].querySelectorAll('th[scope=col]')).map((t) => t.textContent)).toEqual(['b1', 'b2', 'b1', 'b2']);
    expect(Array.from(doc.querySelectorAll('tbody tr')[0].querySelectorAll('td')).map((t) => t.textContent)).toEqual(['0.1000', '0.2000', '0.3000', '0.4000']);
  });

  it('escapes names and descriptions', () => {
    const html = tableHtml(node({ name: 'X', description: '<b>&"', table: { defaultTable: false, rows: [{ given: {}, probabilities: [0.5, 0.5] }] } }), labels)!;
    expect(html).not.toContain('<b>');
    expect(new DOMParser().parseFromString(html, 'text/html').querySelector('p')?.textContent).toBe('<b>&"');
  });

  it('has nothing to print without a table', () => {
    expect(tableHtml(node({ table: null }), labels)).toBeNull();
    expect(tableHtml(node({ type: 'decision' }), labels)).toBeNull();
  });
});

describe('printHtml (#958)', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    document.body.innerHTML = '';
  });

  it('shows only its content while the print dialog is open, then removes it and cleans up', async () => {
    let during: Element | null = null;
    vi.spyOn(window, 'print').mockImplementation(() => {
      during = document.querySelector('.ub-print-root');
    });
    const cleanup = vi.fn();
    await printHtml('<h1>Asia</h1>', true, cleanup);
    expect(during).not.toBeNull();
    expect(during!.innerHTML).toContain('size: landscape');
    expect(during!.querySelector('h1')?.textContent).toBe('Asia');
    window.dispatchEvent(new Event('afterprint'));
    expect(document.querySelector('.ub-print-root')).toBeNull();
    expect(cleanup).toHaveBeenCalledTimes(1);
  });

  it('puts the network image under its name', () => {
    const doc = new DOMParser().parseFromString(networkHtml('Asia "net"', 'blob:x'), 'text/html');
    expect(doc.querySelector('h1')?.textContent).toBe('Asia "net"');
    expect(doc.querySelector('img')?.getAttribute('src')).toBe('blob:x');
  });
});

describe('inLightTheme (#958)', () => {
  it('renders in the light theme and puts the dark theme back', async () => {
    document.documentElement.dataset.theme = 'dark';
    const seen = await inLightTheme(async () => document.documentElement.dataset.theme);
    expect(seen).toBe('light');
    expect(document.documentElement.dataset.theme).toBe('dark');
  });

  it('puts the theme back when rendering fails', async () => {
    document.documentElement.dataset.theme = 'dark';
    await expect(inLightTheme(() => Promise.reject(new Error('no')))).rejects.toThrow('no');
    expect(document.documentElement.dataset.theme).toBe('dark');
  });
});
