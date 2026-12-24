// One person has room for ten open editors (issue #3592), with a real cookie and real sockets. A whole class behind one
// address is ClassroomTest on the server: thirty browsers would take too long here.
import { expect, test, type Page, type WebSocketRoute } from '@playwright/test';

const footer = (page: Page) => page.getByRole('contentinfo').last();

test('the 11th editor of one person says why it waits, and opens when another is closed', async ({ page, context }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'New network' }).first().click();
  await expect(footer(page)).toContainText('Connected');
  const more = await Promise.all(
    Array.from({ length: 9 }, async () => {
      const tab = await context.newPage();
      await tab.goto(page.url());
      await expect(footer(tab)).toContainText('Connected');
      return tab;
    }),
  );
  const last = await context.newPage();
  await last.goto(page.url());
  const why = last.getByRole('status').filter({ hasText: 'You have UnBBayes open in too many tabs or windows. Close one' });
  await expect(why).toBeVisible();
  await expect(footer(last)).toContainText('Waiting for room');
  await expect(footer(last)).not.toContainText('Double-click');
  expect((await why.boundingBox())!.height, 'a strip of one line').toBe(32);
  if (process.env.UB_AUTH_SHOTS) {
    await last.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/90-no-room.png` });
  }
  await more[0].close();
  await expect(footer(last)).toContainText('Connected', { timeout: 20_000 });
  await expect(why).toHaveCount(0);
});

test('a network that finds no room again keeps its picture and its edits, in Portuguese, in the dark and on a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR' });
  const page = await context.newPage();
  // the server's answer when an address is full, which takes too many browsers to reach here
  let full = false;
  let socket: WebSocketRoute;
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    if (full) {
      void ws.close({ code: 4430 });
      return;
    }
    socket = ws;
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (!full) {
        server.send(message);
      }
    });
  });
  await page.goto('/');
  await page.getByRole('button', { name: 'Nova rede' }).first().click();
  await expect(footer(page)).toContainText('Conectado');
  const nodes = page.locator('.react-flow__node');
  await page.locator('.react-flow__pane').dblclick({ position: { x: 200, y: 200 } });
  await expect(nodes).toHaveCount(1);
  await expect(page.getByText('Atualizando')).toHaveCount(0); // so the server has it

  full = true;
  await page.locator('.react-flow__pane').dblclick({ position: { x: 60, y: 60 } });
  await expect(nodes).toHaveCount(2);
  await socket!.close({ code: 4430 });
  const why = page.getByRole('status').filter({ hasText: 'Há pessoas demais usando o UnBBayes' });
  await expect(why).toContainText('Deixe esta página aberta');
  await expect(nodes).toHaveCount(2);
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/91-no-room-edits-dark-pt.png` });
  }
  await page.setViewportSize({ width: 375, height: 700 });
  const box = (await why.boundingBox())!;
  expect(box.x + box.width).toBeLessThanOrEqual(375); // the top bar is wider than a phone, the strip is not
  expect(await why.evaluate((e) => e.scrollWidth <= e.clientWidth)).toBe(true);
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/92-no-room-phone-dark-pt.png` });
  }
  await page.setViewportSize({ width: 1280, height: 800 });

  full = false;
  await expect(footer(page)).toContainText('Conectado', { timeout: 20_000 });
  await expect(why).toHaveCount(0);
  await page.reload();
  await expect(nodes).toHaveCount(2);
  await context.close();
});
