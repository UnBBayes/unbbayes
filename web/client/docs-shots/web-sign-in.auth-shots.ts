// Screenshots of step 11 of the tutorial "Your first network in the browser" (docs/tutorials/web.md and its Portuguese
// twin) and of the guide's part about accounts (docs/user-guide/web-editor.md, docs/pt/editor-web.md), light and dark, in
// one language per run (#3680). It does what the pages say, with the labels taken from src/i18n.ts, so it fails when the
// interface changes. UB_SHOTS_OUT redirects the pictures.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const words = m.account;
const assets = process.env.UB_SHOTS_OUT ?? resolve(import.meta.dirname, '../../../docs/assets');
const guide = resolve(assets, pt ? 'user-guide/web-pt' : 'user-guide/web');
const tutorial = resolve(assets, pt ? 'tutorials/web-pt' : 'tutorials/web');
/** The network of the tutorial's step 8, with the tables of step 6. */
const mine = pt ? 'Meu irrigador' : 'My sprinkler';
const provider = 'Example University';
const sprinkler = `net { }
node Cloudy { states = ("yes" "no"); position = (300 60); }
node Sprinkler { states = ("yes" "no"); position = (140 240); }
node Rain { states = ("yes" "no"); position = (460 240); }
node WetGrass { states = ("yes" "no"); position = (300 420); }
potential (Cloudy) { data = (0.5 0.5); }
potential (Sprinkler | Cloudy) { data = ((0.1 0.9) (0.5 0.5)); }
potential (Rain | Cloudy) { data = ((0.8 0.2) (0.2 0.8)); }
potential (WetGrass | Sprinkler Rain) { data = (((0.99 0.01) (0.9 0.1)) ((0.9 0.1) (0 1))); }
`;

/** Saves the visible page in both themes, `name.png` and `name-dark.png`; a short pause lets animations settle. */
async function shot(page: Page, dir: string, name: string) {
  mkdirSync(dir, { recursive: true });
  for (const theme of ['light', 'dark'] as const) {
    await page.emulateMedia({ colorScheme: theme });
    await page.waitForTimeout(700);
    await page.screenshot({ path: resolve(dir, theme === 'light' ? `${name}.png` : `${name}-dark.png`) });
  }
  await page.emulateMedia({ colorScheme: 'light' });
}

/** From the open sign-in dialog, through the provider and back. */
async function choose(page: Page, person: string) {
  await page.getByRole('button', { name: words.continueWith(provider) }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: words.menuLabel(person) })).toBeVisible();
}

async function openFile(page: Page, name: string, text: string) {
  await page.locator('input[type=file]').first().setInputFiles({ name, mimeType: 'text/plain', buffer: Buffer.from(text) });
}

test('screenshots of signing in, keeping, finding and sharing a network', async ({ page, browser }) => {
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write']);
  const row = page.locator('.home-rows li').filter({ hasText: mine });

  // where step 10 of the tutorial leaves a guest: on the start page, with a copy of the chest clinic and a network of their own
  await page.goto('/');
  await page.getByRole('button', { name: m.example('asia').title, exact: true }).click();
  await expect(page.locator('.react-flow__node')).toHaveCount(8);
  await page.goto('/');
  await openFile(page, 'sprinkler.net', sprinkler);
  await expect(page.locator('.react-flow__node')).toHaveCount(4);
  await page.getByRole('button', { name: new RegExp(`^${m.renameNetwork}:`) }).click();
  await page.getByRole('textbox', { name: m.networkNameLabel }).fill(mine);
  await page.keyboard.press('Enter');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText(mine);
  await page.goto('/');
  await expect(row).toBeVisible();
  await shot(page, tutorial, '12-guest');

  // the guide: a file that is too large for a guest
  await openFile(page, 'large.net', 'x'.repeat(300 * 1024));
  await expect(page.getByRole('dialog')).toContainText('256 KB');
  await shot(page, guide, 'guest-limit');
  await page.getByRole('dialog').getByRole('button', { name: words.notNow }).click();

  // sign in, and keep the network
  await page.getByRole('button', { name: words.signInToKeep }).click();
  await expect(page.getByRole('dialog', { name: words.dialogTitle })).toBeVisible();
  await shot(page, tutorial, '13-sign-in');
  await choose(page, 'Ana Souza');
  const keep = page.getByRole('dialog', { name: words.keepTitle });
  await expect(keep.getByRole('checkbox', { checked: true })).toHaveCount(2);
  await shot(page, tutorial, '14-keep');
  await keep.getByRole('checkbox', { name: 'Chest-clinic' }).uncheck();
  await keep.getByRole('button', { name: words.keepThem(1) }).click();
  await expect(page.getByRole('tab', { name: `${words.myNetworks} (1)` })).toHaveAttribute('aria-selected', 'true');
  await expect(page.getByText(words.kept(1))).toBeVisible();
  await shot(page, tutorial, '15-my-networks');

  // share it
  await row.getByRole('button', { name: `${words.share}: ${mine}` }).click();
  const share = page.getByRole('dialog', { name: words.shareTitle(mine) });
  await share.getByRole('button', { name: words.newLink }).click();
  await expect(share.getByText(words.copyNow)).toBeVisible();
  await share.getByRole('button', { name: words.copy, exact: true }).click();
  await expect(page.getByText(words.linkCopied(false))).toBeVisible();
  const link = await page.evaluate(() => navigator.clipboard.readText());
  await shot(page, tutorial, '16-share');

  // somebody else opens the link; the editor needs the wider window, as in the tutorial's other pictures of it
  const context = await browser.newContext({ locale: pt ? 'pt-BR' : 'en-US', viewport: { width: 1600, height: 950 }, baseURL: new URL(page.url()).origin });
  const other = await context.newPage();
  await other.goto(link);
  const strip = other.getByRole('complementary', { name: words.sharedLabel });
  await strip.getByRole('button', { name: words.signIn }).click();
  await choose(other, 'Bruno Lima');
  await expect(strip.getByRole('button', { name: words.join })).toBeVisible();
  await shot(other, tutorial, '17-join');
  await strip.getByRole('button', { name: words.join }).click();
  await expect(other.getByText(words.joined)).toBeVisible();
  await expect(strip).toHaveCount(0);
  await context.close();

  // the guide: the owner's Share dialog with a person in it, the account and its tokens
  await page.reload();
  await row.getByRole('button', { name: `${words.share}: ${mine}` }).click();
  await expect(share.getByRole('combobox', { name: /Bruno Lima/ })).toBeVisible();
  await shot(page, guide, 'share');
  // with "Can edit", the network can be handed over when the account is deleted
  await share.getByRole('combobox', { name: /Bruno Lima/ }).selectOption('editor');
  await page.keyboard.press('Escape');
  await page.goto('/account');
  await expect(page.getByRole('heading', { name: words.methodsTitle, exact: true })).toBeVisible();
  await shot(page, guide, 'account');
  await page.goto('/account/tokens');
  await expect(page.getByRole('heading', { name: m.tokens.newTitle, exact: true })).toBeVisible();
  await page.getByRole('textbox', { name: m.tokens.name }).fill('Notebook');
  await shot(page, guide, 'tokens');

  // the choice for a shared network when the account is deleted (#3825); the account stays
  await page.goto('/account');
  await page.getByRole('button', { name: words.deleteAccountOpen }).click();
  const leaving = page.getByRole('dialog', { name: words.deleteAccount });
  await leaving.getByRole('combobox', { name: mine }).selectOption({ index: 1 });
  await expect(leaving).toContainText(words.goesTo(1));
  await shot(page, guide, 'delete-account');
});
