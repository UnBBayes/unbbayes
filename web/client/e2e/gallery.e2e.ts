// Opening a gallery model or a file at any address (#1800), in a real browser, with the sources mocked.
import { expect, test, type Page } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

import { jar } from '../playwright.config';
import { EXAMPLES, waitForEditor, galleryOff } from './helpers';

const SOURCE = 'https://www.bnlearn.com/**';
const dialog = (page: Page) => page.getByRole('dialog');

/** The start page says "Connected" too, so first wait until the address is a network's. */
async function waitForNetwork(page: Page) {
  await page.waitForURL(/\/\?network=[^&]+$/); // without the credit's parameter, which the editor takes out
  await waitForEditor(page);
}

test('a gallery link opens our own copy after the licence and credit, and the editor credits the model', async ({ page }) => {
  const outside: string[] = [];
  page.on('request', (r) => !r.url().startsWith('http://127.0.0.1') && outside.push(r.url()));
  await page.goto('/open?gallery=win95pts'); // the name inside this file is win95pts.source
  await expect(dialog(page)).toContainText('Redistribution permitted by the author');
  await page.keyboard.press('Enter'); // the focus starts on Open model
  await waitForNetwork(page);
  await expect(page.getByRole('status').filter({ hasText: 'Credit:' })).toContainText('Opened Win95pts');
  await expect(page.locator('.react-flow__node')).toHaveCount(76);
  await expect(page.getByText('win95pts.source')).toHaveCount(0);
  expect(outside).toEqual([]);
  await page.goto('/');
  await expect(page.getByText('Win95pts (printer troubleshooting)').first()).toBeVisible();
});

test('the start page loads no model: a file is read only when somebody opens it', async ({ page }) => {
  const files: string[] = [];
  page.on('request', (r) => /\.net(\.gz)?(\?|$)/.test(r.url()) && files.push(r.url()));
  await galleryOff(page);
  await page.goto('/');
  // without sign-in there are no tabs: by keyboard to the examples, and from there to the window (#4042)
  await page.getByRole('button', { name: 'Browse the gallery' }).press('Enter');
  await expect(page.getByRole('heading', { name: 'Examples' })).toBeFocused();
  await expect(page.getByRole('heading', { name: 'Examples' })).toBeInViewport();
  await page.getByRole('button', { name: 'From a URL…' }).click();
  await expect(dialog(page)).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('button', { name: 'From a URL…' })).toBeFocused();
  await page.getByRole('button', { name: 'From the gallery or a URL…' }).click();
  await dialog(page).getByRole('button', { name: /Asia/ }).click();
  await expect(dialog(page)).toContainText('LGPL');
  expect(files).toEqual([]);
  await page.getByRole('button', { name: 'Open model' }).click();
  await waitForNetwork(page);
  expect(files).toHaveLength(1);
});

test('the build has our copies of the seven models we may share, and none of the four we only link to', () => {
  const files = execFileSync('jar', ['tf', jar()], { encoding: 'utf8', maxBuffer: 1 << 26 }).split('\n');
  const models = files.filter((f) => /static\/assets\/.*\.net$/.test(f)).map((f) => /assets\/([a-z0-9]+)-/.exec(f)?.[1]);
  expect(models.sort()).toEqual(['alarm', 'asia', 'child', 'hailfinder', 'insurance', 'sachs', 'win95pts']);
  expect(files.filter((f) => /static\/.*(water|mildew|andes|hepar)/i.test(f))).toEqual([]);
});

test('a source that refuses other sites: the user downloads the file and picks it', async ({ page }) => {
  await page.route(SOURCE, (route) => route.fulfill({ status: 200, body: 'net {}', headers: { 'access-control-allow-origin': 'https://elsewhere.org' } }));
  await page.goto('/open?gallery=water');
  await expect(dialog(page)).toContainText('for your own use; cite the paper');
  await page.getByRole('button', { name: 'Open model' }).click();
  await expect(dialog(page).getByRole('alert')).toContainText("the source may not allow it");
  // another file than the model's is not opened as the model
  await dialog(page).locator('input[type=file]').setInputFiles(EXAMPLES + 'asia.net');
  await expect(dialog(page).getByRole('alert')).toContainText("isn't the file we expected");
  await page.getByRole('button', { name: 'Open it anyway' }).click();
  await waitForNetwork(page);
  await expect(page.getByText('Credit:')).toHaveCount(0);
});

test('a source that is down, then answers with another file than the expected one', async ({ page }) => {
  await page.route(SOURCE, (route) => route.fulfill({ status: 503, body: '', headers: { 'access-control-allow-origin': '*' } }));
  await page.goto('/open?gallery=hepar2');
  await page.getByRole('button', { name: 'Open model' }).click();
  await expect(dialog(page).getByRole('alert')).toContainText("The source didn't answer (503)");
  await page.unroute(SOURCE);
  await page.route(SOURCE, (route) => route.fulfill({ status: 200, body: 'net { changed }', headers: { 'access-control-allow-origin': '*' } }));
  await page.getByRole('button', { name: 'Try again' }).click();
  await expect(dialog(page).getByRole('alert')).toContainText("isn't the one we expected");
  await expect(page).toHaveURL(/gallery=hepar2/);
});

test('any https address opens from inside a network, and a file that cannot be read says why', async ({ page }) => {
  const cors = { 'access-control-allow-origin': '*' };
  await page.route('https://files.example.org/**', (route) =>
    route.fulfill({ status: 200, headers: cors, body: route.request().url().endsWith('asia.net') ? readFileSync(EXAMPLES + 'asia.net') : 'not a network' }));
  await page.goto('/open?gallery=asia');
  await page.getByRole('button', { name: 'Open model' }).click();
  await waitForNetwork(page);
  const first = page.url();

  // from the keyboard: the dialog has the focus, Esc closes it, and the menu's button gets the focus back
  const file = page.getByRole('button', { name: 'File', exact: true });
  await file.press('Enter');
  await page.getByRole('menuitem', { name: 'From the gallery or a URL…' }).press('Enter');
  await expect(page.getByRole('textbox', { name: 'Search models…' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog(page)).toHaveCount(0);
  await expect(file).toBeFocused();
  // Help > Keyboard shortcuts had the same problem
  const help = page.getByRole('button', { name: 'Help', exact: true });
  await help.click();
  await page.getByRole('menuitem', { name: /Keyboard shortcuts/ }).click();
  await expect(dialog(page)).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(dialog(page)).toHaveCount(0);

  await page.getByRole('button', { name: 'File', exact: true }).click();
  await page.getByRole('menuitem', { name: 'From the gallery or a URL…' }).click();
  await page.getByRole('textbox', { name: 'URL' }).fill('https://files.example.org/broken.net');
  await page.keyboard.press('Enter');
  await expect(dialog(page).getByRole('alert')).toContainText("UnBBayes couldn't read this file");
  await page.keyboard.press('Escape');
  await expect(dialog(page)).toHaveCount(0);

  await page.getByRole('button', { name: 'File', exact: true }).click();
  await page.getByRole('menuitem', { name: 'From the gallery or a URL…' }).click();
  await page.getByRole('textbox', { name: 'URL' }).fill('https://files.example.org/asia.net');
  await page.keyboard.press('Enter');
  await page.waitForURL((url) => url.href !== first && url.searchParams.has('network'));
  await waitForEditor(page);
});
