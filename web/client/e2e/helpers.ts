// Shared steps of the browser tests (#959).
import { expect, test, type Locator, type Page, type WebSocket } from '@playwright/test';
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

/**
 * The centre of an element once it has stopped moving: its box is read until two reads, a frame apart, agree.
 * Right after a node is placed the layout is still settling (the inspector opens and narrows the canvas, React
 * Flow measures the handles), and a drag aimed at the first box landed on nothing (#1293).
 */
async function settledCentre(page: Page, locator: Locator) {
  await expect(locator).toBeVisible();
  let last = '';
  let box = (await locator.boundingBox())!;
  for (let i = 0; i < 50; i++) {
    await page.evaluate(() => new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve))));
    box = (await locator.boundingBox())!;
    const now = `${box.x},${box.y},${box.width},${box.height}`;
    if (now === last && box.width > 0) {
      break;
    }
    last = now;
  }
  return { x: box.x + box.width / 2, y: box.y + box.height / 2 };
}

/**
 * Drags from one node's source handle to another's target handle. The handles are measured when the drag starts,
 * and the drag is tried again (at most 3 times) if the canvas shows no arc yet, which cannot make a second one:
 * React Flow ignores a connection that already exists. Every retry is reported (annotation `drag-retry` and a console warning).
 */
export async function connect(page: Page, from: string, to: string) {
  const source = page.getByTestId(`node-${from}`).locator('.react-flow__handle.source');
  const target = page.getByTestId(`node-${to}`).locator('.react-flow__handle.target');
  for (let attempt = 0; attempt < 3; attempt++) {
    const a = await settledCentre(page, source);
    const b = await settledCentre(page, target);
    await page.mouse.move(a.x, a.y);
    await page.mouse.down();
    await page.mouse.move(a.x + (b.x - a.x) / 4, a.y + (b.y - a.y) / 4, { steps: 4 });
    await page.mouse.move(b.x, b.y, { steps: 12 });
    await page.mouse.up();
    try {
      await expect(page.locator('.react-flow__edge')).toHaveCount(1, { timeout: 5000 });
      return;
    } catch {
      // No arc: the drag started before the handles were ready; measure again and retry. Each retry is
      // reported (an annotation in the report and a warning in the log), so that a real regression in drawing
      // arcs shows up as retries on every run instead of passing silently (#1293).
      const note = `${from} -> ${to}: no arc after drag ${attempt + 1} of 3`;
      test.info().annotations.push({ type: 'drag-retry', description: note });
      console.warn(`drag-retry: ${note}`);
    }
  }
}

/** The start page as on a server with the gallery off, which shows the examples (the test server has it on, #1339). */
export const galleryOff = (page: Page) => page.route('**/api/gallery', (route) => route.fulfill({ status: 404 }));
