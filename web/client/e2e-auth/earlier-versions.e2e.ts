// Who may read what a network was before (issue #3885), in a real browser: with a link to view, only what it is now; with a
// link to edit, its earlier versions too. And a viewer's page that lost its connection goes on without the past edits.
import { expect, test, type Browser, type Page } from '@playwright/test';

/** The node that was in the network and was removed again. */
const REMOVED = 'RemovedNode';

/** A call of the page's own, so that it has the page's cookies and CSRF token. */
async function call(page: Page, method: string, path: string, body?: unknown) {
  return page.evaluate(
    async ([m, p, b]) => {
      const response = await fetch(p!, { method: m!, headers: { 'Content-Type': 'application/json' }, ...(b ? { body: b } : {}) });
      return { status: response.status, text: await response.text() };
    },
    [method, path, body === undefined ? null : JSON.stringify(body)] as const,
  );
}

/** What a socket of the page's own gets, up to `ready`: the kinds of the messages, and their text. */
async function socket(page: Page, id: string, since: number) {
  return page.evaluate(
    ([network, from]) =>
      new Promise<{ types: string[]; text: string }>((done, failed) => {
        const got: string[] = [];
        const ws = new WebSocket(`ws://${location.host}/ws/networks/${network}?since=${from}`);
        ws.onclose = (e) => failed(new Error(`closed with ${e.code} ${e.reason}`));
        ws.onmessage = (e) => {
          got.push(String(e.data));
          if ((JSON.parse(got.at(-1)!) as { type: string }).type === 'ready') {
            ws.onclose = null;
            ws.close();
            done({ types: got.map((m) => (JSON.parse(m) as { type: string }).type), text: got.join('\n') });
          }
        };
      }),
    [id, since] as const,
  );
}

/** Ana's network: version 2 has a node that version 3 has not. */
async function network(browser: Browser) {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('button', { name: 'Account: Ana Souza' })).toBeVisible();
  const made = await call(page, 'POST', '/api/networks', { name: 'Shared' });
  const { id } = JSON.parse(made.text) as { id: string };
  const act = async (action: string, args: unknown) => {
    const done = await call(page, 'POST', `/api/v1/networks/${id}/actions/${action}`, args);
    expect(done.status, done.text).toBe(200);
  };
  const node = (name: string) => act('add_node', { name, states: ['yes', 'no'] });
  await node(REMOVED);
  await act('remove_node', { name: REMOVED });
  await node('Kept');
  const link = async (role: string) => {
    const answer = await call(page, 'POST', `/api/networks/${id}/share-links`, { role });
    return `/n/${id}#s=${(JSON.parse(answer.text) as { token: string }).token}`;
  };
  return { id, act, node, link, close: () => context.close() };
}

test('a link to view shows the network as it is now, and a link to edit its earlier versions too', async ({ browser }) => {
  const ana = await network(browser);
  for (const role of ['editor', 'viewer']) { // the editor first, so that the server remembers the results
    const context = await browser.newContext();
    const page = await context.newPage();
    await page.goto(await ana.link(role));
    await expect(page.getByTestId('node-Kept')).toBeVisible();
    await expect(page.getByText('View only')).toHaveCount(role === 'viewer' ? 1 : 0);
    const at = `/api/networks/${ana.id}`;
    const actions = `/api/v1/networks/${ana.id}/actions`;
    const ways: [string, string, unknown?][] = [
      ['GET', `${at}?version=2`],
      ['GET', `/api/v1/networks/${ana.id}?version=2`],
      ['POST', `${at}/query?version=2`, {}],
      ['POST', `${actions}/get_cpt?version=2`, { node: REMOVED }],
      ['GET', `${actions}/describe_network?args=%7B%7D&version=2`],
    ];
    for (const [method, path, body] of ways) {
      const answer = await call(page, method, path, body);
      expect(answer.status, `${role}: ${method} ${path}`).toBe(role === 'editor' ? 200 : 403);
      expect(answer.text.includes(REMOVED), `${role}: ${method} ${path}`).toBe(role === 'editor');
    }
    for (const path of [at, `${at}?version=4`, `${at}/export`]) {
      const answer = await call(page, 'GET', path);
      expect(answer.status, `${role}: ${path}`).toBe(200);
      expect(answer.text, `${role}: ${path}`).not.toContain(REMOVED);
    }
    const back = await socket(page, ana.id, 1);
    expect(back.types).toEqual(role === 'editor' ? ['op', 'op', 'op', 'ready'] : ['state', 'ready']);
    expect(back.text.includes(REMOVED)).toBe(role === 'editor');
    await context.close();
  }
  await ana.close();
});

test("a viewer's page that lost its connection shows what it missed, without the edits in between", async ({ browser }) => {
  const ana = await network(browser);
  const context = await browser.newContext();
  const page = await context.newPage();
  let down = false;
  let got: string[] = [];
  const open: (() => void)[] = [];
  await page.routeWebSocket(/\/ws\/networks\//, (ws) => {
    if (down) {
      void ws.close({ code: 1001 });
      return;
    }
    const server = ws.connectToServer();
    open.push(() => {
      void server.close();
      void ws.close({ code: 1001 });
    });
    const mine = got; // what the old connection still sends late isn't counted as the new one's
    mine.push(new URL(ws.url()).search);
    server.onMessage((message) => {
      mine.push(String(message));
      ws.send(message);
    });
  });
  await page.goto(await ana.link('viewer'));
  await expect(page.getByTestId('node-Kept')).toBeVisible();

  down = true;
  open.forEach((close) => close());
  got = [];
  await ana.node('Missed');
  await ana.act('remove_node', { name: 'Missed' });
  await ana.node('Later');
  down = false;
  await expect(page.getByTestId('node-Later')).toBeVisible({ timeout: 40_000 }); // the page tries again by itself
  expect(got[0]).toMatch(/since=[1-9]/); // it did ask for the edits since then
  expect(got.join('\n')).not.toContain('Missed');

  await ana.node('Live');
  await expect(page.getByTestId('node-Live')).toBeVisible();
  await expect(page.locator('.react-flow__node')).toHaveCount(3);
  await expect(page.getByText('View only')).toHaveCount(1);
  await context.close();
  await ana.close();
});
