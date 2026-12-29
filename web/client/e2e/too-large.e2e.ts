// A change too large to send (#3670), with Pathfinder against the real server: the page asks before a delete that
// can't be undone, and after a change that the server refuses the ones that follow are still saved.
import { expect, test, type Page } from '@playwright/test';
import { openFile, waitForEditor } from './helpers';

/** Waits until the server has this many nodes. The page shows an edit before the server has it, and a reload loses it then. */
async function saved(page: Page, count: number) {
  const id = new URL(page.url()).searchParams.get('network')!;
  await expect
    .poll(async () => (await (await page.request.get(`/api/networks/${encodeURIComponent(id)}/export?format=net`)).text()).match(/^\s*node /gm)?.length ?? 0, { timeout: 30_000 })
    .toBe(count);
}

const nodes = (page: Page, count: number) => expect(page.getByRole('contentinfo')).toContainText(`${count} node${count === 1 ? '' : 's'} `, { timeout: 30_000 });

test('deleting all of Pathfinder asks first, and the edits after it are saved', async ({ page }) => {
  await openFile(page, 'Pathfinder.net');
  await nodes(page, 135);
  await page.keyboard.press('ControlOrMeta+a');
  await page.keyboard.press('Delete');
  const question = page.getByRole('alertdialog');
  await expect(question).toContainText("this can't be undone");
  await expect(question.getByRole('button', { name: 'Cancel' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(question).toHaveCount(0);
  await nodes(page, 135);

  await page.keyboard.press('Delete');
  await question.getByRole('button', { name: 'Delete' }).click();
  await nodes(page, 0);
  await expect(page.getByRole('button', { name: 'Undo', exact: true })).toBeDisabled();
  await page.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await nodes(page, 1);
  await saved(page, 1);
  await page.reload();
  await waitForEditor(page);
  await nodes(page, 1);
});

test('an undo that the server closes the connection on is said once, and the next edit is saved', async ({ page }) => {
  test.setTimeout(90_000); // the page connects again a few times, with megabytes to send
  // the page believes in a much larger limit than the server has, as with an operator's lower one
  let closed = 0;
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    server.onMessage((message) => {
      const text = message.toString();
      ws.send(text.includes('"type":"ready"') ? JSON.stringify({ ...JSON.parse(text), maxMessage: 50_000_000 }) : text);
    });
    server.onClose((code, reason) => {
      closed += code === 1009 ? 1 : 0;
      void ws.close({ code, reason });
    });
  });
  await openFile(page, 'Pathfinder.net');
  await nodes(page, 135);
  await page.keyboard.press('ControlOrMeta+a');
  await page.keyboard.press('Delete');
  await nodes(page, 0);
  await expect(page.getByRole('alertdialog')).toHaveCount(0);
  await page.getByRole('button', { name: 'Undo', exact: true }).click();
  const notice = page.getByRole('alert').filter({ hasText: "That is too large to undo in one step, so it wasn't undone." });
  await expect(notice).toBeVisible({ timeout: 30_000 });
  await waitForEditor(page);
  await nodes(page, 0);
  await expect(page.getByRole('button', { name: 'Undo', exact: true })).toBeDisabled();
  const before = closed;
  expect(before).toBeGreaterThan(0);

  await page.locator('.react-flow__pane').dblclick({ position: { x: 300, y: 300 } });
  await nodes(page, 1);
  await expect(notice, 'it stays until it is closed').toBeVisible();
  // also on a phone with a panel open, where the canvas is a narrow strip
  await page.setViewportSize({ width: 375, height: 760 });
  await expect(page.getByLabel('Filter nodes').first()).toBeVisible();
  await expect(notice).toBeInViewport({ ratio: 1 });
  // it stays behind an open menu, and the end of the panel can be scrolled above it
  await page.getByRole('banner').getByRole('button', { name: 'More' }).click();
  const [menu, over] = await page.evaluate(() => ['[role="menu"]', '.ub-notices'].map((s) => {
    let e = document.querySelector(s) as HTMLElement | null;
    while (e && getComputedStyle(e).zIndex === 'auto') {
      e = e.parentElement;
    }
    return Number(e && getComputedStyle(e).zIndex);
  }));
  expect(over).toBeLessThan(menu);
  await page.keyboard.press('Escape');
  await page.getByLabel('Filter nodes').first().scrollIntoViewIfNeeded();
  const room = await page.locator('.evidence-tree, .evidence-outline').first().evaluate((e) => parseFloat(getComputedStyle(e).paddingBottom));
  const reach = await page.evaluate(() => document.querySelector('.editor-body')!.getBoundingClientRect().bottom - document.querySelector('.ub-notices')!.getBoundingClientRect().top);
  expect(room).toBeGreaterThanOrEqual(reach);
  await notice.getByRole('button').click();
  await expect(notice).toHaveCount(0);
  await saved(page, 1);
  await page.reload();
  await waitForEditor(page);
  await nodes(page, 1);
  expect(closed, 'it is not sent again').toBe(before);
});
