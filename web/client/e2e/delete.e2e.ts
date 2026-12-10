// Deleting a network (#1261): from the start page's row, after confirming; an editor that has it
// open says it was deleted instead of reconnecting.
import { expect, test } from '@playwright/test';
import { waitForEditor } from './helpers';

test('delete a network from the start page while an editor has it open', async ({ page, context, request }) => {
  const created = await request.post('/api/networks', { data: { name: 'Doomed e2e' } });
  expect(created.status()).toBe(201);
  const id = (await created.json()).id as string;

  const editor = await context.newPage();
  await editor.goto(`/?network=${encodeURIComponent(id)}`);
  await waitForEditor(editor);

  await page.goto('/');
  await page.getByRole('button', { name: 'Delete: Doomed e2e' }).click();
  await expect(page.getByRole('alertdialog')).toContainText("can't be undone");
  await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click();
  await expect(page.getByRole('link', { name: /Doomed e2e/ })).toHaveCount(0);

  // the open editor is told, and offers the way back
  await expect(editor.getByText('This network was deleted.')).toBeVisible();
  await expect(editor.getByRole('link', { name: 'Back to the start page' })).toBeVisible();

  // it is gone from the server too, and from the list after a reload
  expect((await request.get(`/api/networks/${encodeURIComponent(id)}`)).status()).toBe(404);
  await page.reload();
  await expect(page.getByRole('link', { name: /Doomed e2e/ })).toHaveCount(0);
});
