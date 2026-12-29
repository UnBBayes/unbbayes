// A large network over a slow connection (#3809): it comes in pieces that the page confirms, opens at the first attempt, and
// has the change that somebody else made while it was loading.
import { expect, test } from '@playwright/test';
import { openFile, waitForEditor } from './helpers';

test('a large network opens at the first attempt over a slow connection', async ({ page, context }) => {
  test.setTimeout(90_000);
  await openFile(page, 'Pathfinder.net');
  const status = page.getByRole('contentinfo');
  await expect(status).toContainText('135 nodes ', { timeout: 30_000 });

  const slow = await context.newPage();
  let connections = 0;
  let pieces = 0;
  let confirmed = 0;
  // every piece takes a while to arrive, one after the other
  await slow.routeWebSocket(/\/ws\/networks\//, (ws) => {
    connections++;
    const server = ws.connectToServer();
    let line = Promise.resolve();
    server.onMessage((message) => {
      const piece = /^[+.]/.test(message.toString());
      pieces += piece ? 1 : 0;
      line = line.then(async () => {
        await new Promise((resolve) => setTimeout(resolve, piece ? 200 : 0));
        ws.send(message);
      });
    });
    ws.onMessage((message) => {
      confirmed += message.toString() === '{"type":"piece"}' ? 1 : 0;
      server.send(message);
    });
  });
  await slow.goto(page.url());
  await expect.poll(() => confirmed).toBeGreaterThan(0);
  await expect(slow.getByRole('contentinfo')).not.toContainText('135 nodes ');
  // somebody else adds a node meanwhile
  await page.locator('.react-flow__pane').dblclick({ position: { x: 5, y: 5 } });
  await expect(status).toContainText('136 nodes ');

  await waitForEditor(slow);
  await expect(slow.getByRole('contentinfo')).toContainText('136 nodes ', { timeout: 60_000 });
  expect(connections).toBe(1);
  expect(pieces).toBeGreaterThan(8);
  await expect.poll(() => confirmed).toBe(pieces);
});
