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
  const about = page.getByRole('complementary', { name: 'About this model' });
  await expect(about).toContainText('S. L. Lauritzen and D. J. Spiegelhalter (1988)');
  await expect(about).toContainText("UnBBayes's own file, LGPL");
  await page.screenshot({ path: 'test-results/model-page.png' });
  // a selected node takes its place, and About brings it back
  await page.locator('.react-flow__node[data-id="A"]').click({ position: { x: 20, y: 12 } });
  await expect(about).toBeHidden();
  await page.getByRole('button', { name: 'About', exact: true }).click();
  await expect(about).toBeVisible();
  // where the bar is short, the menu opens it: a small window, and a phone
  await about.getByRole('button', { name: 'Close' }).click();
  for (const width of [800, 390]) {
    await page.setViewportSize({ width, height: 800 });
    await page.getByRole('button', { name: 'More' }).click();
    await page.getByRole('menuitem', { name: 'About this model' }).click();
    await expect(about).toBeVisible();
    await about.getByRole('button', { name: 'Close' }).click();
    await expect(about).toBeHidden();
  }
  await page.setViewportSize({ width: 1400, height: 860 });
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

test('a model whose beliefs could not be loaded says so, and Try again loads them', async ({ page }) => {
  let down = true;
  await page.route('**/api/gallery/*/actions/query', (route) => (down ? route.fulfill({ status: 503, body: '' }) : route.continue()));
  await page.goto('/g/asia@1');
  await expect(page.getByText("We couldn't load the beliefs.")).toBeVisible();
  await expect(page.getByText('503')).toHaveCount(0);
  await page.screenshot({ path: 'test-results/model-no-beliefs.png' });
  down = false;
  await page.getByRole('button', { name: 'Try again' }).click();
  await expect(page.getByText("We couldn't load the beliefs.")).toBeHidden();
  await expect(page.getByTestId('node-X')).toContainText('11.0%');
});

test('a model with a changed copy says so, and offers it or another one', async ({ page }) => {
  await page.route('**/api/networks?from=asia', (route) =>
    route.fulfill({ json: [{ id: 'mine', from: 'asia@1', lastChange: '2027-01-14T10:05:00Z', untouched: false }] }),
  );
  await page.goto('/g/asia@1');
  await expect(page.getByText('You have a copy of this model, last changed 14 January 2027')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Open your copy' })).toHaveAttribute('href', /network=mine/);
  await page.screenshot({ path: 'test-results/model-own-copy.png' });
  await page.getByRole('button', { name: 'Make another copy' }).click();
  await page.waitForURL(/\?network=/);
});

test('a link with ?copy=1 asks to open a copy', async ({ page }) => {
  await page.goto('/g/base-rate@1?copy=1');
  const question = page.getByRole('dialog');
  await expect(question).toContainText('Everybody works in their own copy.');
  await expect(question).toContainText('It starts with this evidence: Test = positive.');
  await page.screenshot({ path: 'test-results/model-question.png' });
  await question.getByRole('button', { name: 'Only look' }).click();
  await expect(question).toBeHidden();
  await expect(page).not.toHaveURL(/copy=1/);
  await page.goto('/g/base-rate@1?copy=1');
  await page.getByRole('dialog').getByRole('button', { name: 'Open a copy' }).click();
  await page.waitForURL(/\?network=/);
});

test('Copy link stands where Share is, with the two addresses', async ({ page }) => {
  await page.goto('/g/base-rate@1');
  await page.getByRole('button', { name: 'Copy link…' }).click();
  const links = page.getByRole('dialog');
  await expect(links.getByLabel('To look at it', { exact: true })).toHaveValue(/\/g\/base-rate@1$/);
  await expect(links.getByRole('textbox', { name: /For a class/ })).toHaveValue(/\/g\/base-rate@1\?copy=1$/);
  await page.screenshot({ path: 'test-results/model-copy-link.png' });
  await page.keyboard.press('Escape');
  await expect(links).toBeHidden();
});

test('the start page of a server with the gallery lists its models, each with its page', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Gallery' })).toBeVisible();
  await page.screenshot({ path: 'test-results/gallery-cards.png' });
  await page.getByRole('link', { name: 'Asia (chest clinic)', exact: true }).click();
  await expect(page).toHaveURL(/\/g\/asia@1$/);
});

test('a card of the start page opens a copy in one click', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Open a copy: Base rate (medical test)' }).click();
  await page.waitForURL(/\?network=/);
  await expect(page.getByText("with the model's starting evidence")).toBeVisible();
});
