// Opening a start-page example again in this browser reopens its own unedited copy (#1260, #1879).
import { expect, test, type Page } from '@playwright/test';
import { galleryOff, waitForEditor } from './helpers';

/** Opens the Sprinkler example from the start page and waits for the editor; returns the URL. */
async function openSprinkler(page: Page): Promise<string> {
  await galleryOff(page);
  await page.goto('/');
  await page.getByRole('button', { name: 'Sprinkler', exact: true }).click();
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  return page.url();
}

test('opening an example twice without editing gives one network; after an edit, a new copy', async ({ page }) => {
  const first = await openSprinkler(page);
  expect(await openSprinkler(page)).toBe(first);

  // an edit makes the copy the user's own: the example now opens as a fresh copy
  await page.keyboard.press('F2');
  const field = page.getByRole('textbox', { name: 'Network name' });
  await field.fill('My sprinkler');
  await field.press('Enter');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('My sprinkler');
  const fresh = await openSprinkler(page);
  expect(fresh).not.toBe(first);
  // and that fresh copy is reused in turn
  expect(await openSprinkler(page)).toBe(fresh);

  await page.goto('/');
  await expect(page.getByText('My sprinkler')).toBeVisible();
});
