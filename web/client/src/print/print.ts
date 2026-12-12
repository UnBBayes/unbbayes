// Print the network and a node's table (issue #958), like the desktop's Print graph and Print
// table. What is printed goes in a print-only element at the end of <body>; print.css hides
// everything else on paper, so the shell, panels and controls never print. The network prints
// as the SVG that image export makes (#909), in the light theme and fitted to the page.

import type { NetworkNode } from '../protocol/types';
import { parentHeaders, type DraftRow } from '../panel/nodeEdit';
import './print.css';

const ROOT_CLASS = 'ub-print-root';

/** Escapes text for HTML. */
function esc(text: string): string {
  return text.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

/** A probability as the table panel shows it, to four places. */
function cell(p: number): string {
  return p.toFixed(4);
}

export interface TableLabels {
  probability: string;
}

/**
 * A chance node's table as HTML in the desktop's orientation: one header row per parent
 * (neighbouring cells with the same states merged), then one row per state. Null when the node
 * has no table to print (a decision node, or a table not read yet).
 */
export function tableHtml(node: NetworkNode, labels: TableLabels): string | null {
  const rows = node.table?.rows;
  if (!rows || rows.length === 0) {
    return null;
  }
  const draft: DraftRow[] = rows.map((r) => ({ given: r.given, cells: [], exact: [] }));
  const headers = parentHeaders(node.parents, draft);
  const head =
    headers.length > 0
      ? headers
          .map((h) => `<tr><th scope="row">${esc(h.parent)}</th>${h.cells.map((c) => `<th scope="col" colspan="${c.span}">${esc(c.state)}</th>`).join('')}</tr>`)
          .join('')
      : `<tr><th scope="row">${esc(node.name)}</th><th scope="col">${esc(labels.probability)}</th></tr>`;
  const body = node.states
    .map((state, j) => `<tr><th scope="row">${esc(state)}</th>${rows.map((r) => `<td>${cell(r.probabilities[j])}</td>`).join('')}</tr>`)
    .join('');
  const description = node.description && node.description !== node.name ? `<p>${esc(node.description)}</p>` : '';
  return `<h1>${esc(node.name)}</h1>${description}<table class="print-cpt"><thead>${head}</thead><tbody>${body}</tbody></table>`;
}

/** The network as an image, with its name above it. */
export function networkHtml(name: string, imageUrl: string): string {
  return `<h1>${esc(name)}</h1><img class="print-network" src="${esc(imageUrl)}" alt="${esc(name)}" />`;
}

/** Waits for every image in {@code root} to load (or fail), so the print has them. */
async function imagesLoaded(root: HTMLElement): Promise<void> {
  await Promise.all(
    Array.from(root.querySelectorAll('img')).map(
      (img) =>
        img.complete ||
        new Promise<void>((resolve) => {
          img.addEventListener('load', () => resolve(), { once: true });
          img.addEventListener('error', () => resolve(), { once: true });
        }),
    ),
  );
}

/**
 * Prints {@code html} alone, in landscape when asked, then removes it. {@code cleanup} runs once
 * the print dialog closes (to free an object URL, for example).
 */
export async function printHtml(html: string, landscape: boolean, cleanup?: () => void): Promise<void> {
  document.querySelectorAll(`.${ROOT_CLASS}`).forEach((old) => old.remove());
  const root = document.createElement('div');
  root.className = ROOT_CLASS;
  root.setAttribute('aria-hidden', 'true');
  root.innerHTML = `<style>@page { size: ${landscape ? 'landscape' : 'portrait'}; margin: 12mm; }</style>${html}`;
  document.body.appendChild(root);
  let done = false;
  const finish = () => {
    if (!done) {
      done = true;
      root.remove();
      cleanup?.();
    }
  };
  window.addEventListener('afterprint', finish, { once: true });
  await imagesLoaded(root);
  window.print();
  // browsers where print() returns before the dialog closes still fire afterprint; where it
  // returns after, afterprint has fired already
  setTimeout(finish, 60_000);
}

/**
 * Runs {@code render} with the light theme, so a print on paper doesn't come out dark, then
 * puts the person's theme back.
 */
export async function inLightTheme<T>(render: () => Promise<T>): Promise<T> {
  const root = document.documentElement;
  const theme = root.dataset.theme;
  root.dataset.theme = 'light';
  try {
    return await render();
  } finally {
    if (theme === undefined) {
      delete root.dataset.theme;
    } else {
      root.dataset.theme = theme;
    }
  }
}
