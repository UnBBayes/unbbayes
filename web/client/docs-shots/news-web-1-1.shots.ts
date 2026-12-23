// Pictures for the Web 1.1 news post (unbbayes-site, branch news/web-1.1.0; #1688), like news.shots.ts for 1.0.
// Run with UB_NEWS_SCHEME=light|dark UB_NEWS_OUT=<dir> and UB_E2E_JAR on the release jar:
//   npx playwright test -c playwright.docs.config.ts news-web-1-1
// The picture is the editor showing evidence that a REST v1 batch set (the tutorial's step 5): a smoker with dyspnoea.
import { expect, test } from '@playwright/test';
import { mkdirSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { messagesFor } from '../src/i18n';

const m = messagesFor('en');
const scheme = (process.env.UB_NEWS_SCHEME ?? 'light') as 'light' | 'dark';
const out = resolve(process.env.UB_NEWS_OUT ?? 'test-results/news-web-1-1', scheme);
const asiaNet = resolve(import.meta.dirname, '../../../examples/bn/net/asia.net');
test.use({ colorScheme: scheme, viewport: { width: 1700, height: 1000 } });

test(`news picture for Web 1.1 (${scheme})`, async ({ page, request }) => {
  const imported = await request.post('/api/v1/networks/import', {
    multipart: { file: { name: 'asia.net', mimeType: 'application/octet-stream', buffer: readFileSync(asiaNet) } },
  });
  const id: string = (await imported.json()).id;
  const batch = await request.post(`/api/v1/networks/${id}/actions/batch`, {
    data: { name: 'A smoker with dyspnoea', actions: [{ action: 'set_evidence', args: { evidence: { S: 'yes', D: 'yes' } } }] },
  });
  expect(batch.status()).toBe(200);
  await page.goto(`/?network=${id}`);
  await expect(page.getByRole('status').filter({ hasText: m.statusReady })).toBeVisible({ timeout: 20_000 });
  // the numbers the post's caption quotes
  await expect(page.getByTestId('node-B')).toContainText('88.0');
  await expect(page.getByTestId('node-L')).toContainText('14.8');
  await page.getByRole('button', { name: m.fitView }).first().click();
  mkdirSync(out, { recursive: true });
  await page.waitForTimeout(800);
  await page.screenshot({ path: resolve(out, 'editor-rest.png') });
});
