// Deleting a network (#1261) and its guard (#1283): only the browser that made it offers Delete,
// an editor that has it open says it was deleted, and Restore brings it back.
import { expect, test } from '@playwright/test';
import { waitForEditor } from './helpers';

test('delete a network from the start page while an editor has it open, then restore it', async ({ page, context, request }) => {
  const created = await request.post('/api/networks', { data: { name: 'Doomed_e2e' } });
  expect(created.status()).toBe(201);
  const { id, ownerToken } = (await created.json()) as { id: string; ownerToken: string };
  expect(ownerToken).toBeTruthy();

  // create keeps the core's name rules (no spaces), so the name is an identifier
  // without the token the service refuses, and the network stays
  expect((await request.delete(`/api/networks/${encodeURIComponent(id)}`)).status()).toBe(403);

  // this browser "made" it: it holds the token, as the start page keeps it after New network
  await context.addInitScript(([key, token]) => localStorage.setItem(key, token), [`unbbayes.owner.${id}`, ownerToken]);

  const editor = await context.newPage();
  await editor.goto(`/?network=${encodeURIComponent(id)}`);
  await waitForEditor(editor);

  await page.goto('/');
  await page.getByRole('button', { name: 'Delete: Doomed_e2e' }).click();
  await expect(page.getByRole('alertdialog')).toContainText('You can restore it');
  await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click();
  await expect(page.getByText(/“Doomed_e2e” was deleted/)).toBeVisible();

  // the open editor is told, and offers Restore and the way back
  await expect(editor.getByText('This network was deleted.')).toBeVisible();
  await expect(editor.getByRole('button', { name: 'Restore' })).toBeVisible();

  // gone from the server's list, and 410 for its URL
  expect((await request.get(`/api/networks/${encodeURIComponent(id)}`)).status()).toBe(410);
  await page.reload();
  await expect(page.getByRole('link', { name: /Doomed_e2e/ })).toHaveCount(0);

  // the editor restores it: back on the server and in the list
  await editor.getByRole('button', { name: 'Restore' }).click();
  await waitForEditor(editor);
  expect((await request.get(`/api/networks/${encodeURIComponent(id)}`)).status()).toBe(200);
  await page.reload();
  await expect(page.getByRole('link', { name: /Doomed_e2e/ })).toBeVisible();
});
