// Screenshots for Web 1.1.0's new tutorial steps (#1688), in one language per run, like web-build.shots.ts:
// - "Script your network with the REST API" (docs/tutorials/web-rest-api.md and its Portuguese twin): the
//   Swagger UI of REST v1, and the editor showing evidence that a REST call set (#1463 to #1467);
// - step 9 of "Build, organise and share" (docs/tutorials/web-build.md): a network with continuous nodes,
//   which the editor shows read-only (#1206 to #1208).
// The REST calls are the tutorial's own (asia.net, set_evidence with If-Match and Idempotency-Key), and the
// test checks the numbers the tutorial quotes, so a change in the server's answers fails here first.
// UB_SHOTS_OUT redirects the pictures.
import { expect, test, type Page } from '@playwright/test';
import { mkdirSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const pt = process.env.UB_DOCS_LOCALE === 'pt';
const m = messagesFor(pt ? 'pt' : 'en');
const assets = process.env.UB_SHOTS_OUT ?? resolve(import.meta.dirname, '../../../docs/assets');
const apiOut = resolve(assets, pt ? 'tutorials/web-rest-api-pt' : 'tutorials/web-rest-api');
const buildOut = resolve(assets, pt ? 'tutorials/web-build-pt' : 'tutorials/web-build');
const asiaNet = resolve(import.meta.dirname, '../../../examples/bn/net/asia.net');
const continuousXml = resolve(import.meta.dirname, '../../../examples/bn/xml-bif/CN.xml');

async function shot(page: Page, dir: string, name: string) {
  mkdirSync(dir, { recursive: true });
  await page.waitForTimeout(700);
  await page.screenshot({ path: resolve(dir, `${name}.png`) });
}

async function waitForEditor(page: Page) {
  await expect(page.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
}

test.setTimeout(90_000);

test('screenshots of the tutorial "Script your network with the REST API"', async ({ page, request }) => {
  // 1. The server and its API: /api/info lists v1, and the Swagger UI documents it
  const info = await (await request.get('/api/info')).json();
  expect(info.api.versions).toContain('v1');
  await page.goto('/swagger-ui.html');
  await expect(page.getByText('/api/v1/networks/{id}/actions/{action}').first()).toBeVisible({ timeout: 20_000 });
  await shot(page, apiOut, '1-swagger');

  // 2. Import the chest clinic from its file, as the tutorial's curl -F does
  const imported = await request.post('/api/v1/networks/import', {
    multipart: { file: { name: 'asia.net', mimeType: 'application/octet-stream', buffer: readFileSync(asiaNet) } },
  });
  expect(imported.status()).toBe(201);
  const id: string = (await imported.json()).id;

  // 3. A query without changing the network: the numbers the tutorial quotes
  const query = await (await request.post(`/api/v1/networks/${id}/query`, {
    data: { targets: ['L', 'T'], evidence: { X: 'yes' } },
  })).json();
  expect(query.summary).toBe('P(L | X = yes) = yes 0.488711, no 0.511289; P(T | X = yes) = yes 0.092411, no 0.907589.');

  // 4. An edit, guarded by the network's ETag and an Idempotency-Key; the editor shows it live
  const read = await request.get(`/api/v1/networks/${id}`);
  const etag = read.headers()['etag'];
  expect(etag).toMatch(/^"1\.[0-9a-f]{8}"$/);
  const key = crypto.randomUUID();
  const edit = await request.post(`/api/v1/networks/${id}/actions/set_evidence`, {
    headers: { 'If-Match': etag, 'Idempotency-Key': key },
    data: { evidence: { X: 'yes' } },
  });
  expect(edit.status()).toBe(200);
  expect(edit.headers()['etag']).toMatch(/^"2\./);
  // the same edit with the old ETag is refused: the network moved on
  const stale = await request.post(`/api/v1/networks/${id}/actions/set_evidence`, {
    headers: { 'If-Match': etag },
    data: { evidence: { S: 'yes' } },
  });
  expect(stale.status()).toBe(412);
  expect((await stale.json()).code).toBe('stale_version');

  await page.goto(`/?network=${id}`);
  await waitForEditor(page);
  await expect(page.getByTestId('node-L')).toContainText('48.9');
  await shot(page, apiOut, '4-evidence-from-rest');
});

test('screenshot of step 9 of "Build, organise and share": continuous nodes', async ({ page }) => {
  await page.goto('/');
  await page.locator('input[type=file]').first().setInputFiles(continuousXml);
  await page.waitForURL(/\?network=/);
  await waitForEditor(page);
  // #2423: no alert the visitor did not cause, and a note that beliefs need the desktop app instead
  await expect(page.getByRole('status').filter({ hasText: m.beliefsNeedDesktop })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.getByText('Global Options')).toHaveCount(0);
  await page.getByTestId('node-C2').locator('.belief-title').click();
  await expect(page.locator('aside.node-panel')).toContainText(m.distributionReadOnly);
  await shot(page, buildOut, '9-continuous');
});
