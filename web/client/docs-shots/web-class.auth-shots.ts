// Screenshots of the tutorial "Show a network to your class" (docs/tutorials/web-class.md and its Portuguese twin, #3611),
// light and dark, in one language per run. It does what the page says, with the labels taken from src/i18n.ts, so it fails
// when the interface changes. Run it with `npm run docs-shots-auth` as web-sign-in.auth-shots.ts.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const words = m.account;
const assets = process.env.UB_SHOTS_OUT ?? resolve(import.meta.dirname, '../../../docs/assets');
const dir = resolve(assets, pt ? 'tutorials/web-class-pt' : 'tutorials/web-class');
const provider = 'Example University';

/** Saves the visible page in both themes, `name.png` and `name-dark.png`; a short pause lets animations settle. */
async function shot(page: Page, name: string) {
  mkdirSync(dir, { recursive: true });
  for (const theme of ['light', 'dark'] as const) {
    await page.emulateMedia({ colorScheme: theme });
    await page.waitForTimeout(700);
    await page.screenshot({ path: resolve(dir, theme === 'light' ? `${name}.png` : `${name}-dark.png`) });
  }
  await page.emulateMedia({ colorScheme: 'light' });
}

/** A node's card, and the button there that observes `yes`. */
const card = (page: Page, node: string) => page.getByTestId(`node-${node}`);
const yes = (page: Page, node: string) => card(page, node).getByRole('button', { name: / = (yes|sim)$/ });
const connected = (page: Page) => expect(page.getByRole('contentinfo')).toContainText(/Connected|Conectad/);

test('screenshots of showing a network to a class', async ({ page, browser }) => {
  await page.context().grantPermissions(['clipboard-read', 'clipboard-write']);
  const link = () => page.evaluate(() => navigator.clipboard.readText());

  // the teacher signs in and opens the chest clinic from the gallery
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: words.signIn }).click();
  await page.getByRole('button', { name: words.continueWith(provider) }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('button', { name: words.menuLabel('Ana Souza') })).toBeVisible();
  await page.getByRole('tab', { name: new RegExp(`^${words.galleryTab}`) }).click();
  await page.getByRole('button', { name: m.example('asia').title, exact: true }).click();
  await expect(page.locator('.react-flow__node')).toHaveCount(8);
  await connected(page);

  // 1. a link that lets the class watch
  const share = page.getByRole('dialog').filter({ has: page.getByRole('switch', { name: words.onlyWatch }) });
  await page.getByRole('button', { name: words.share, exact: true }).click();
  await share.getByRole('combobox', { name: words.linkAllows }).selectOption('viewer');
  await share.getByRole('button', { name: words.newLink }).click();
  await share.getByRole('button', { name: words.copy, exact: true }).click();
  const watch = await link();
  await shot(page, '1-share');
  await page.keyboard.press('Escape');

  // 2. a student opens it, without an account, and sees the teacher's evidence
  const opened = async (address: string) => {
    const context = await browser.newContext({ locale: pt ? 'pt-BR' : 'en-US', viewport: { width: 1600, height: 950 } });
    const other = await context.newPage();
    await other.goto(address);
    await connected(other);
    return other;
  };
  const student = await opened(watch);
  await yes(page, 'X').click();
  await expect(card(student, 'X')).toHaveClass(/observed/);
  await shot(student, '2-watching');

  // 3. the student tries something alone, in a copy
  await student.getByRole('button', { name: words.viewOnly }).click();
  await expect(student.getByRole('dialog', { name: words.viewOnly })).toBeVisible();
  await shot(student, '3-open-a-copy');
  const before = student.url();
  await student.getByRole('button', { name: words.openCopy }).last().click();
  await expect.poll(() => student.url()).not.toBe(before);
  await expect(student.locator('.react-flow__node')).toHaveCount(8);
  await connected(student);
  await yes(student, 'X').click();
  await yes(student, 'S').click();
  await expect(card(student, 'S')).toHaveClass(/observed/);
  await shot(student, '4-the-copy');
  await expect(card(page, 'S')).not.toHaveClass(/observed/);
  await student.context().close();

  // 4. class mode: a link to edit, with everybody else only watching at first
  await page.getByRole('button', { name: words.share, exact: true }).click();
  await share.getByRole('switch', { name: words.onlyWatch }).click();
  await expect(share.getByRole('switch', { name: words.onlyWatch })).toHaveAttribute('aria-checked', 'true');
  await share.getByRole('combobox', { name: words.linkAllows }).selectOption('editor');
  await share.getByRole('button', { name: words.newLink }).click();
  await share.getByRole('button', { name: words.copy, exact: true }).last().click();
  const work = await link();
  await shot(page, '5-only-watches');
  await page.keyboard.press('Escape');

  const learner = await opened(work);
  await expect(learner.getByRole('button', { name: words.viewOnly })).toBeVisible();
  await shot(learner, '6-learner-watches');

  // 5. the teacher switches editing on
  await page.getByRole('button', { name: words.onlyWatchChip }).click();
  const chip = page.getByRole('dialog', { name: words.onlyWatchChip });
  await expect(chip).toBeVisible();
  await shot(page, '7-switch-off');
  await chip.getByRole('button', { name: words.switchOff }).click();
  await expect(learner.getByText(words.editsAgain)).toBeVisible();
  await shot(learner, '8-learner-edits');
  await learner.context().close();
});
