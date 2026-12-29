// Download my data in a real browser (issue #3825, docs/design/web-sign-in-ux.md §9): the account page saves a ZIP file.
import { readFile } from 'node:fs/promises';

import { expect, test, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

async function signIn(page: Page, person: string) {
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

/** A call of the page's own, so that it has the page's cookies and CSRF token. */
async function call<T>(page: Page, method: string, path: string, body?: unknown): Promise<T> {
  return page.evaluate(
    async ([m, p, b]) => {
      const response = await fetch(p!, { method: m!, headers: { 'Content-Type': 'application/json' }, ...(b ? { body: b } : {}) });
      if (!response.ok) {
        throw new Error(`${m} ${p} answered ${response.status}: ${await response.text()}`);
      }
      return response.status === 204 ? null : response.json();
    },
    [method, path, body === undefined ? null : JSON.stringify(body)],
  ) as Promise<T>;
}

test('a person downloads what the account holds', async ({ page }) => {
  await signIn(page, 'Ana Souza');
  await call(page, 'POST', '/api/networks', { name: 'Chest clinic' });
  await page.goto('/account');
  await expect(page.getByRole('heading', { name: 'Your data' })).toBeVisible();
  await shot(page, '70-your-data');
  const [saved] = await Promise.all([page.waitForEvent('download'), page.getByRole('button', { name: 'Download my data' }).click()]);
  expect(saved.suggestedFilename()).toBe('unbbayes-my-data.zip');
  const zip = await readFile(await saved.path());
  expect(zip.subarray(0, 2).toString()).toBe('PK');
  expect(zip.includes('data.json')).toBe(true);
  expect(zip.includes('networks/Chest_clinic.net')).toBe(true);
});
