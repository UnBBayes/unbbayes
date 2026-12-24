// API tokens in a real browser (issue #1352, docs/design/web-sign-in-ux.md §10): made on the page, used by a script that
// has no cookies, and revoked. Screenshots go to UB_AUTH_SHOTS (if set).
import { expect, request, test, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

/** The server starts 10 sign-ins from one address in a row and then one every 6 seconds; the other files use them too. */
async function signIn(page: Page) {
  await page.goto('/account/tokens');
  await page.getByRole('main').getByRole('button', { name: 'Sign in' }).click();
  await expect(async () => {
    await page.getByRole('button', { name: 'Continue with Test University' }).click();
    await page.getByRole('link', { name: 'Continue as Ana Souza' }).click({ timeout: 1000 });
  }).toPass({ intervals: [3000], timeout: 20_000 });
}

test('a token opens the API for a script until it is revoked', async ({ page, browser, baseURL }) => {
  await signIn(page);
  // back on this page, not on the start page
  await expect(page.getByText('No tokens. Create one to use UnBBayes from Python or scripts.')).toBeVisible();
  expect(new URL(page.url()).pathname).toBe('/account/tokens');
  await shot(page, '30-tokens-empty');

  await page.getByRole('textbox', { name: 'Name' }).fill('Laptop');
  await page.getByRole('checkbox', { name: /^write/ }).check();
  await page.getByRole('button', { name: 'Create token' }).click();
  const shown = page.getByRole('textbox', { name: 'Token Laptop' });
  await expect(shown).toHaveValue(/^ubb_pat_[a-z2-7]{12}_[\w-]{43}$/);
  const token = await shown.inputValue();
  await expect(page.getByRole('main').getByRole('listitem')).toContainText(['Laptop']);
  await shot(page, '31-token-once');

  const script = await request.newContext({ baseURL, extraHTTPHeaders: { Authorization: `Bearer ${token}` } });
  const made = await script.post('/api/v1/networks', { data: { name: 'From a script' } });
  expect(made.status()).toBe(201);
  const { id } = (await made.json()) as { id: string };
  expect((await script.get(`/api/v1/networks/${id}`)).status()).toBe(200);

  // it is the person's own: their browser opens it. The token's text is gone from the page after a reload
  await page.reload();
  await expect(page.getByRole('main').getByRole('listitem')).toContainText('Last used');
  await expect(page.getByRole('main').getByRole('listitem')).not.toContainText('never');
  expect(await page.content()).not.toContain(token);
  expect((await page.request.get(`/api/networks/${id}`)).status()).toBe(200);

  await page.getByRole('button', { name: 'Revoke Laptop' }).click();
  await expect(page.getByText('Laptop no longer works.')).toBeVisible();
  await expect(page.getByRole('main').getByRole('listitem')).toHaveCount(0);
  const refused = await script.get(`/api/v1/networks/${id}`);
  expect(refused.status()).toBe(401);
  expect(refused.headers()['www-authenticate']).toBe('Bearer');
  await script.dispose();

  // the same sign-in on a phone, dark and in Portuguese: the page fits
  const context = await browser.newContext({
    colorScheme: 'dark',
    locale: 'pt-BR',
    viewport: { width: 375, height: 700 },
    storageState: await page.context().storageState(),
  });
  await onAPhone(await context.newPage());
  await context.close();
});

async function onAPhone(page: Page) {
  await page.goto('/account/tokens');
  await page.getByRole('textbox', { name: 'Nome' }).fill('Um nome comprido, de quarenta caracteres');
  await page.getByRole('button', { name: 'Criar token' }).click();
  await expect(page.getByRole('heading', { name: 'Copie seu token agora. Você não o verá de novo.' })).toBeVisible();
  await expect(page.getByRole('main').getByRole('listitem')).toHaveCount(1);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(375);
  await shot(page, '32-token-phone-dark-pt');
  await page.getByRole('button', { name: /^Revogar/ }).click();
  await expect(page.getByRole('main').getByRole('listitem')).toHaveCount(0);
}
