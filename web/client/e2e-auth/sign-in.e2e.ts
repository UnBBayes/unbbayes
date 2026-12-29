// Signing in, in a real browser (issue #1347, docs/design/web-sign-in-ux.md): the whole way to a provider and back, with
// a screenshot of each step in UB_AUTH_SHOTS (if set).
import { expect, test, type Page } from '@playwright/test';

async function shot(page: Page, name: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${name}.png` });
  }
}

const chip = (page: Page, name = 'Ana Souza') => page.getByRole('button', { name: `Account: ${name}` });

async function choose(page: Page, provider: string, who: string) {
  await page.getByRole('button', { name: `Continue with ${provider}` }).click();
  await page.getByRole('link', { name: who }).click();
}

async function signIn(page: Page, path = '/') {
  await page.goto(path);
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await choose(page, 'Test University', 'Continue as Ana Souza');
  await expect(chip(page)).toBeVisible();
}

test('signs in, stays signed in, and signs out', async ({ page, context }) => {
  await page.goto('/');
  const open = page.getByRole('banner').getByRole('button', { name: 'Sign in' });
  await expect(open).toBeVisible();
  await shot(page, '01-guest');
  await open.click();
  await expect(page.getByRole('dialog')).toBeVisible();
  // by name, and the first one has the focus
  await expect(page.getByRole('button', { name: /^Continue with/ })).toHaveText(['Continue with Test Lab', 'Continue with Test University']);
  await expect(page.getByRole('button', { name: 'Continue with Test Lab' })).toBeFocused();
  await shot(page, '02-dialog');
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await expect(page.getByRole('heading', { name: 'Test provider' })).toBeVisible();
  await shot(page, '03-provider');
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();

  await expect(page.getByText('Signed in as Ana Souza.')).toBeVisible();
  await shot(page, '04-signed-in');
  // the outcome is gone from the address, so a reload does not greet again
  expect(new URL(page.url()).search).toBe('');
  const session = (await context.cookies()).find((c) => c.name === '__Host-ubb_session');
  expect(session).toMatchObject({ httpOnly: true, secure: true, sameSite: 'Lax', path: '/' });
  await page.reload();
  await expect(chip(page)).toBeVisible();
  await expect(page.getByText('Signed in as Ana Souza.')).toHaveCount(0);

  await chip(page).click();
  await expect(page.getByRole('menu')).toContainText('Signed in with Test University');
  await shot(page, '05-menu');
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
  await expect(open).toBeVisible();
  await shot(page, '06-signed-out');
  await page.reload();
  await expect(open).toBeVisible();
});

test('a cancelled sign-in comes back with the reason and signs nobody in', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await choose(page, 'Test University', 'Cancel');
  await expect(page.getByRole('dialog').getByRole('alert')).toHaveText("Sign-in with Test University didn't finish. Try again, or use another provider.");
  await shot(page, '07-cancelled');
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
});

test('Escape closes the dialog from the moment it is there, and after a click on its text', async ({ page }) => {
  // the first key a person can press: as soon as the dialog is in the page, before the browser paints it (#3444)
  await page.addInitScript(() => {
    new MutationObserver((_, observer) => {
      if (document.querySelector('[role=dialog]')) {
        observer.disconnect();
        document.documentElement.dataset.early = 'pressed';
        document.activeElement!.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true }));
      }
    }).observe(document, { childList: true, subtree: true });
  });
  // back from a cancelled sign-in, the page opens the dialog by itself
  await page.goto('/?signin=failed&provider=uni');
  await expect(page.locator('html')).toHaveAttribute('data-early', 'pressed');
  await expect(page.getByRole('dialog')).toHaveCount(0);

  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('dialog').getByRole('heading').click();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).toHaveCount(0);
});

test('a form whose token is gone comes back to the page, not to a bare error', async ({ page, context }) => {
  await page.goto('/account');
  await page.getByRole('main').getByRole('button', { name: 'Sign in' }).click();
  await context.clearCookies();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await expect(page.getByRole('dialog').getByRole('alert')).toHaveText('This page had been open for too long. Try again now.');
  await choose(page, 'Test University', 'Continue as Ana Souza');
  await expect(page.getByRole('heading', { name: 'Sign-in methods' })).toBeVisible();
});

test('the account page: name, a second method, and signing out everywhere', async ({ page, browser }) => {
  await signIn(page, '/account');
  await expect(page.getByRole('button', { name: 'Unlink Test University' })).toBeDisabled();
  await shot(page, '08-account');

  await page.getByRole('textbox', { name: 'Display name' }).fill('Ana Lima');
  await page.getByRole('button', { name: 'Save' }).click();
  await expect(chip(page, 'Ana Lima')).toBeVisible();
  await page.getByRole('textbox', { name: 'Display name' }).fill('Ana Souza');
  await page.getByRole('button', { name: 'Save' }).click();
  await expect(chip(page)).toBeVisible();

  await page.getByRole('button', { name: 'Link Test Lab' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByText('You can now sign in with Test Lab too.')).toBeVisible();
  await shot(page, '09-linked');

  // the second method opens the same account in another browser
  const other = await browser.newContext();
  const laptop = await other.newPage();
  await laptop.goto('/account');
  await laptop.getByRole('main').getByRole('button', { name: 'Sign in' }).click();
  await choose(laptop, 'Test Lab', 'Continue as Ana Souza');
  await expect(laptop.getByRole('button', { name: 'Unlink Test University' })).toBeEnabled();

  await page.getByRole('button', { name: 'Unlink Test Lab' }).click();
  await expect(page.getByText('Test Lab no longer signs you in.')).toBeVisible();
  await page.getByRole('button', { name: 'Sign out everywhere' }).click();
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();
  await laptop.reload();
  await expect(laptop.getByText('Sign in to see your account.')).toBeVisible();
  await other.close();
});

test('comes back to the network that was open', async ({ page }) => {
  await signIn(page);
  await page.getByRole('button', { name: 'New network' }).click();
  await expect(page).toHaveURL(/\?network=/);
  const network = page.url();
  await expect(chip(page)).toBeVisible();
  await shot(page, '10-editor');
  await chip(page).click();
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
  await expect(page.getByRole('banner').getByRole('button', { name: 'Sign in' })).toBeVisible();

  // now the sign-in starts from the network's own page, and must end there
  await page.goto(network);
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  // the greeting comes too if the page can't hear whether there are networks to keep (#4039)
  await page.route('**/api/account/claimable', (route) => route.fulfill({ status: 503 }));
  await choose(page, 'Test University', 'Continue as Ana Souza');
  await expect(page.locator('.ub-toasts').getByText('Signed in as Ana Souza.')).toBeVisible();
  expect(page.url()).toBe(network);
});

test('dark, Portuguese and a phone', async ({ browser }) => {
  const context = await browser.newContext({ colorScheme: 'dark', locale: 'pt-BR' });
  const page = await context.newPage();
  // Google's and GitHub's own buttons, only drawn: neither is ever contacted
  await page.route('**/api/account', (route) =>
    route.fulfill({ json: { signedIn: false, providers: [{ id: 'google', name: 'Google' }, { id: 'github', name: 'GitHub' }] } }),
  );
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Entrar' }).click();
  await expect(page.getByRole('button', { name: 'Continuar com GitHub' })).toBeVisible();
  await shot(page, '11-dialog-dark-pt');
  await page.emulateMedia({ colorScheme: 'light' });
  await shot(page, '12-dialog-light-pt');
  await page.setViewportSize({ width: 375, height: 700 });
  const box = await page.getByRole('dialog').boundingBox();
  expect(box).toMatchObject({ x: 0, y: 0, width: 375, height: 700 });
  await shot(page, '13-dialog-phone');
  await page.unroute('**/api/account');
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto('/account');
  await page.getByRole('main').getByRole('button', { name: 'Entrar' }).click();
  await page.getByRole('button', { name: 'Continuar com Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('heading', { name: 'Formas de entrar', exact: true })).toBeVisible();
  await shot(page, '14-account-dark-pt');
  await context.close();
});
