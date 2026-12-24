// The visit counter (#1398): off by default, and when a server turns it on, the count request
// never carries a network's id, the only key to it.
import { expect, test } from '@playwright/test';

const COUNTER = 'https://counter.example.test/count';

test('sends nothing anywhere when the server does not turn counting on', async ({ page }) => {
  const external: string[] = [];
  page.on('request', (r) => {
    if (!r.url().startsWith('http://localhost') && !r.url().startsWith('http://127.0.0.1') && !r.url().startsWith('data:')) {
      external.push(r.url());
    }
  });
  await page.goto('/');
  await page.waitForLoadState('networkidle');
  expect(external).toEqual([]);
});

test('counts one visit with a fixed path, and the network id never reaches the count request', async ({ page }) => {
  const created = await page.request.post('/api/networks', { data: { name: 'Counted' } });
  const id = ((await created.json()) as { id: string }).id;
  // a deployment that turned counting on: /api/info names the endpoint. The server is asked once, here, not in the handler
  // with route.fetch(): the page asks three times (counter, account, versions), the test can end after the first answer, and
  // a handler still reading its response then failed the test with "Response has been disposed" (#3191).
  const info = (await (await page.request.get('/api/info')).json()) as Record<string, unknown>;
  await page.route('**/api/info', (route) => route.fulfill({ json: { ...info, analytics: COUNTER } }));
  const counts: { url: string; referer?: string }[] = [];
  await page.route(`${COUNTER}**`, async (route) => {
    counts.push({ url: route.request().url(), referer: await route.request().headerValue('referer') ?? undefined });
    await route.fulfill({ status: 200, contentType: 'image/gif', body: '' });
  });

  await page.goto(`/?network=${encodeURIComponent(id)}`);
  await expect.poll(() => counts.length).toBe(1);

  expect(counts[0].url).toBe(`${COUNTER}?p=%2F&t=UnBBayes&r=`);
  expect(counts[0].url).not.toContain(id);
  expect(counts[0].referer ?? '').not.toContain(id);
  expect(counts[0].referer).toBeUndefined();
});
