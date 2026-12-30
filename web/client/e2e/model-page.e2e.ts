// A gallery model's page (#1339): it shows the model for looking only, and one button makes the copy.
import { expect, test } from '@playwright/test';

test('a model is shown for looking only, and two clicks make one copy', async ({ page }) => {
  const made: string[] = [];
  page.on('request', (request) => {
    if (request.method() === 'POST' && new URL(request.url()).pathname === '/api/networks') {
      made.push(request.postData() ?? '');
    }
  });
  await page.goto('/g/asia@1');
  await expect(page.getByText('Gallery model, version 1')).toBeVisible();
  await expect(page.locator('.react-flow__node')).toHaveCount(8);
  await expect(page.getByRole('button', { name: 'View only' })).toBeVisible();
  await page.screenshot({ path: 'test-results/model-page.png' });
  expect(made).toEqual([]);

  const open = page.getByRole('complementary', { name: 'Gallery model' }).getByRole('button', { name: 'Open a copy' });
  await open.evaluate((button: HTMLElement) => {
    button.click();
    button.click();
  });
  await expect(page).toHaveURL(/\/\?network=/);
  await expect(page.getByText("The model hasn't changed.", { exact: false })).toBeVisible();
  await expect(page.locator('.react-flow__node')).toHaveCount(8);
  expect(made).toEqual([JSON.stringify({ from: 'asia@1' })]);
});

test('a model that is not there is said so', async ({ page }) => {
  await page.goto('/g/nothing@1');
  await expect(page.getByRole('heading', { name: "This model isn't in the gallery" })).toBeVisible();
});
