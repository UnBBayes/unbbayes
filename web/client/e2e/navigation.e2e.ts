// Getting from an open network back to New network and Open a file (#1256).
import { expect, test } from '@playwright/test';
import { EXAMPLES, openFile, waitForEditor } from './helpers';

test('from an open example, go back to the start page and start a new network', async ({ page }) => {
  await openFile(page, 'asia.net');
  // the logo leads to the start page
  await page.getByRole('link', { name: /start page/i }).click();
  await page.waitForURL((url) => !url.search.includes('network='));
  await page.getByRole('button', { name: 'New network' }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
});

test('the File menu starts a new network and opens a file without leaving through the URL', async ({ page }) => {
  await openFile(page, 'asia.net');
  const first = page.url();

  await page.getByRole('button', { name: 'File' }).click();
  await page.getByRole('menuitem', { name: 'New network' }).click();
  await page.waitForURL((url) => url.href !== first && url.search.includes('network='));
  await waitForEditor(page);

  const second = page.url();
  await page.getByLabel('Open a file…').setInputFiles(EXAMPLES + 'asia.net');
  await page.waitForURL((url) => url.href !== second && url.search.includes('network='));
  await waitForEditor(page);
  await expect(page.getByTestId('node-D')).toBeVisible();
});
