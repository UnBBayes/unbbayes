// Two visitors open the same start-page example (#1879). Each gets a copy of their own: what A does (evidence,
// an edit) is never seen by B, in B's page or in B's server copy. Two browser contexts are two browser
// profiles: no shared storage, cookies or tabs. The screenshots (A before and after, B before and after) go to
// test-results/two-visitor/ and are attached to the report; they are the flow `two-visitor` of the final gate.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { waitForEditor, galleryOff } from './helpers';

const SHOTS = 'test-results/two-visitor';

/** Opens Chest clinic from the start page, as a visitor does, and waits for the editor; returns the network id. */
async function openAsia(page: Page): Promise<string> {
  await galleryOff(page);
  await page.goto('/');
  await page.getByRole('button', { name: 'Chest clinic (Asia)', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  await expect(page.getByText('8 nodes · 8 arcs')).toBeVisible();
  return new URL(page.url()).searchParams.get('network')!;
}

test('two visitors opening the same example see only their own evidence and edits', async ({ browser }, testInfo) => {
  mkdirSync(SHOTS, { recursive: true });
  const shot = async (page: Page, name: string) => {
    const path = `${SHOTS}/${name}.png`;
    await page.screenshot({ path });
    await testInfo.attach(name, { path, contentType: 'image/png' });
  };

  const a = await (await browser.newContext()).newPage();
  const b = await (await browser.newContext()).newPage();
  const idA = await openAsia(a);
  const idB = await openAsia(b);
  expect(idB, 'each visitor has a network of their own').not.toBe(idA);
  await shot(a, 'A-before');
  await shot(b, 'B-before');

  // A observes X = yes and renames the network (an edit)
  await a.getByLabel('Observe X = yes').first().click();
  await expect(a.getByText(/P\(evidence\) = /).first()).toBeVisible();
  await a.keyboard.press('F2');
  const field = a.getByRole('textbox', { name: 'Network name' });
  await field.fill("A's clinic");
  await field.press('Enter');
  await expect(a.getByRole('heading', { level: 1 })).toHaveText("A's clinic");
  await a.waitForTimeout(1000);
  await shot(a, 'A-after');

  // B, who is watching the same example, sees none of it, live or after a reload
  await b.waitForTimeout(1500);
  await expect(b.getByText(/P\(evidence\) = /)).toHaveCount(0);
  await expect(b.getByText('No evidence').first()).toBeVisible();
  await expect(b.getByText('8 nodes · 8 arcs')).toBeVisible();
  await b.reload();
  await waitForEditor(b);
  await expect(b.getByText(/P\(evidence\) = /)).toHaveCount(0);
  await expect(b.getByText('No evidence').first()).toBeVisible();
  await expect(b.getByText('8 nodes · 8 arcs')).toBeVisible();
  await expect(b.getByRole('heading', { level: 1 })).not.toHaveText("A's clinic");
  await shot(b, 'B-after');

  // and the server agrees: B's network is still Asia as it was opened
  const exported = await b.request.get(`/api/networks/${encodeURIComponent(idB)}/export?format=net`);
  expect((await exported.text()).match(/^node /gm)).toHaveLength(8);

  await a.context().close();
  await b.context().close();
});
