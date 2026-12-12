// Getting from an open network back to New network and Open a file (#1256).
import { expect, test } from '@playwright/test';
import { EXAMPLES, openFile, waitForEditor } from './helpers';

test('from an open example, go back to the start page and start a new network', async ({ page }) => {
  await openFile(page, 'asia.net');
  // the logo leads to the start page
  await page.getByRole('link', { name: /start page/i }).click();
  await page.waitForURL((url) => !url.search.includes('network='));
  await page.getByRole('button', { name: 'New network', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
});

test('the File menu starts a new network and opens a file without leaving through the URL', async ({ page }) => {
  await openFile(page, 'asia.net');
  const first = page.url();

  await page.getByRole('button', { name: 'File' }).click();
  await page.getByRole('menuitem', { name: 'New network', exact: true }).click();
  await page.waitForURL((url) => url.href !== first && url.search.includes('network='));
  await waitForEditor(page);

  const second = page.url();
  await page.getByLabel('Open a file…').setInputFiles(EXAMPLES + 'asia.net');
  await page.waitForURL((url) => url.href !== second && url.search.includes('network='));
  await waitForEditor(page);
  await expect(page.getByTestId('node-D')).toBeVisible();
});

test('renaming in the editor shows the new name on the start page and survives a reload (#1262)', async ({ page }) => {
  await openFile(page, 'asia.net');
  const editor = page.url();
  await page.keyboard.press('F2');
  const field = page.getByRole('textbox', { name: 'Network name' });
  await field.fill('Chest clinic rc');
  await field.press('Enter');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Chest clinic rc');

  // the service kept it: a reload reads the new name back
  await page.reload();
  await waitForEditor(page);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Chest clinic rc');

  await page.getByRole('link', { name: /start page/i }).click();
  await page.waitForURL((url) => url.href !== editor && !url.search.includes('network='));
  await expect(page.getByText('Chest clinic rc').first()).toBeVisible();
});
