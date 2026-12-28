// Shared steps of the browser tests (#959).
import { expect, type Page, type WebSocket } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

/** examples/bn/net in the repository. */
export const EXAMPLES = fileURLToPath(new URL('../../../examples/bn/net/', import.meta.url));

/** A finding as the editor sends it: a state, {not: state} or {likelihood: [...]}. */
export type Finding = string | { not: string } | { likelihood: number[] };

export interface DesktopCase {
  evidence: Record<string, Finding>;
  /** Each node's posteriors from the desktop's core; a decision's are its expected utilities. */
  posteriors: Record<string, number[]>;
}

/** The desktop's numbers (e2e/fixtures/desktop.json, checked against the core by E2eFixtureTest). */
export const desktop: Record<string, DesktopCase[]> = JSON.parse(readFileSync(new URL('./fixtures/desktop.json', import.meta.url), 'utf8'));

/** The beliefs the browser receives, newest last, read from the editor's WebSocket. */
export class Beliefs {
  private latest: Record<string, number[]> | null = null;
  private version = 0;

  constructor(page: Page) {
    page.on('websocket', (ws: WebSocket) => {
      ws.on('framereceived', ({ payload }) => {
        const message = JSON.parse(typeof payload === 'string' ? payload : payload.toString());
        if (message.type === 'beliefs' && Array.isArray(message.posteriors)) {
          this.latest = Object.fromEntries(message.posteriors.map((p: { node: string; probabilities: number[] }) => [p.node, p.probabilities]));
          this.version++;
        }
      });
    });
  }

  /** How many belief messages came so far. */
  count(): number {
    return this.version;
  }

  /** Waits until the newest beliefs match the desktop's to 1e-6. */
  async toMatch(expected: Record<string, number[]>) {
    await expect
      .poll(() => this.mismatch(expected), { message: 'beliefs as the desktop computes them', timeout: 15_000 })
      .toBeNull();
  }

  private mismatch(expected: Record<string, number[]>): string | null {
    if (!this.latest) {
      return 'no beliefs yet';
    }
    for (const [node, want] of Object.entries(expected)) {
      const have = this.latest[node];
      if (!have) {
        continue; // a decision's expected utilities come another way
      }
      if (have.length !== want.length || have.some((p, i) => Math.abs(p - want[i]) > 1e-6)) {
        return `${node}: ${JSON.stringify(have)} vs desktop ${JSON.stringify(want)}`;
      }
    }
    return null;
  }
}

/** Opens a file from the home page, as a person would, and waits for the editor. */
export async function openFile(page: Page, file: string) {
  await page.goto('/');
  await page.getByLabel('Open a file…').setInputFiles(EXAMPLES + file);
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
}

export async function waitForEditor(page: Page) {
  // a pattern, because a plain text ignores case and is also found in "Disconnected"
  await expect(page.getByRole('status').filter({ hasText: /Connected/ })).toBeVisible({ timeout: 20_000 });
}

/** The ops the editor sends, for checks on what went over the wire. */
export function sentOps(page: Page): { action: string; args: Record<string, unknown> }[] {
  const ops: { action: string; args: Record<string, unknown> }[] = [];
  page.on('websocket', (ws) => {
    ws.on('framesent', ({ payload }) => {
      const message = JSON.parse(typeof payload === 'string' ? payload : payload.toString());
      if (message.type === 'op') {
        ops.push({ action: message.action, args: message.args ?? {} });
      }
    });
  });
  return ops;
}
