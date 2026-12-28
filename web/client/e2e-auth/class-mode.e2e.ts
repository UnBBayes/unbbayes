// Class mode (issue #3888) in real browsers: the owner lets everybody else only watch, and lets them edit again.
import { expect, test, type Browser, type Page } from '@playwright/test';

const chip = (page: Page) => page.getByRole('button', { name: 'Others only watch' });
const viewOnly = (page: Page) => page.getByRole('button', { name: 'View only' });
const strip = (page: Page) => page.getByRole('complementary', { name: 'Shared with you' });
const ready = (page: Page) => expect(page.getByRole('contentinfo')).toContainText('Connected');
const WATCHING = 'You can only watch for now. The owner switched editing off for everybody.';
const AGAIN = 'You can edit this network again.';

async function signIn(page: Page, person: string) {
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('button', { name: 'Continue with Test University' }).click();
  await page.getByRole('link', { name: `Continue as ${person}` }).click();
  await expect(page.getByRole('button', { name: `Account: ${person}` })).toBeVisible();
}

/** A call of the page's own, so that it has the page's cookies and CSRF token. */
async function call<T>(page: Page, method: string, path: string, body?: unknown): Promise<T> {
  return page.evaluate(
    async ([m, p, b]) => {
      const response = await fetch(p!, { method: m!, headers: { 'Content-Type': 'application/json' }, ...(b ? { body: b } : {}) });
      if (!response.ok) {
        throw new Error(`${m} ${p} answered ${response.status}: ${await response.text()}`);
      }
      return response.status === 204 ? null : response.json();
    },
    [method, path, body === undefined ? null : JSON.stringify(body)],
  ) as Promise<T>;
}

/** Ana, signed in, at her network of two nodes, and what she can do there. */
async function teacher(browser: Browser) {
  const page = await (await browser.newContext()).newPage();
  await signIn(page, 'Ana Souza');
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name: 'Class' });
  const act = (action: string, args: object) => call(page, 'POST', `/api/v1/networks/${id}/actions/${action}`, args);
  await act('add_node', { name: 'Rain', states: ['yes', 'no'], x: 100, y: 100 });
  await act('add_node', { name: 'Sun', states: ['yes', 'no'], x: 500, y: 100 });
  await page.goto(`/?network=${id}`);
  await ready(page);
  const link = async (role: string) => `/n/${id}#s=${(await call<{ token: string }>(page, 'POST', `/api/networks/${id}/share-links`, { role })).token}`;
  return { page, id, act, link, editing: (onlyOwner: boolean) => call(page, 'PUT', `/api/networks/${id}/editing`, { onlyOwner }) };
}

async function visitor(browser: Browser, path: string) {
  const page = await (await browser.newContext()).newPage();
  await page.goto(path);
  await ready(page);
  await expect(strip(page)).toBeVisible();
  return page;
}

const place = (page: Page, name: string) => page.locator(`.react-flow__node[data-id="${name}"]`).evaluate((e) => (e as HTMLElement).style.transform);

test('the owner lets the class only watch, and later work in the same network', async ({ browser }) => {
  const ana = await teacher(browser);
  const window2 = await ana.page.context().newPage();
  await window2.goto(`/?network=${ana.id}`);
  await ready(window2);
  const student = await visitor(browser, await ana.link('editor'));
  const looker = await visitor(browser, await ana.link('viewer'));
  const looksLike = await strip(looker).textContent();

  // the student is typing when the teacher begins
  await student.getByTestId('node-Rain').locator('.belief-title').click();
  const cells = student.getByRole('complementary', { name: 'Node Rain' }).locator('.cpt-scroll input');
  await cells.nth(0).fill('0.3');
  await cells.nth(1).fill('0.7');

  await ana.page.getByRole('button', { name: 'Share' }).click();
  const dialog = ana.page.getByRole('dialog', { name: 'Share "Class"' });
  await dialog.getByRole('switch', { name: 'Everybody else only watches' }).click();
  await expect(dialog.getByRole('status').filter({ hasText: 'Everybody else only watches now.' })).toHaveCount(1);
  await expect(dialog.getByRole('switch')).toHaveAttribute('aria-checked', 'true');
  await ana.page.keyboard.press('Escape');
  await expect(chip(ana.page)).toBeVisible();
  await expect(chip(window2)).toBeVisible();

  await expect(student.getByText(WATCHING)).toBeVisible();
  await expect(viewOnly(student)).toBeVisible();
  await expect(strip(student)).toContainText('Someone shared this network with you. You can only watch for now.');
  await expect(cells.nth(0)).toHaveValue('0.3');
  await expect(cells.nth(0)).toBeDisabled();
  await student.getByRole('button', { name: 'Undo', exact: true }).click({ force: true });
  await expect(student.getByRole('dialog', { name: 'View only' })).toContainText('You can edit when the owner switches editing on.');

  // what the teacher does stays visible, evidence too
  await ana.page.getByTestId('node-Sun').getByRole('button', { name: /yes/ }).click();
  await expect(student.getByTestId('node-Sun')).toHaveClass(/observed/);
  // whoever may only view notices nothing
  await expect(looker.getByTestId('node-Sun')).toHaveClass(/observed/);
  expect(await strip(looker).textContent()).toBe(looksLike);
  await expect(looker.locator('.ub-toast')).toHaveCount(0);

  // the next day it is still on, and somebody who comes now watches from the start
  await ana.page.reload();
  await expect(chip(ana.page)).toBeVisible();
  const late = await visitor(browser, await ana.link('editor'));
  await expect(viewOnly(late)).toBeVisible();
  await expect(late.locator('.ub-toast')).toHaveCount(0);

  await chip(ana.page).click();
  await ana.page.getByRole('dialog', { name: 'Others only watch' }).getByRole('button', { name: 'Switch off' }).click();
  await expect(ana.page.getByText('People can edit again, as their link or role says.')).toBeVisible();
  await expect(chip(ana.page)).toHaveCount(0);
  await expect(chip(window2)).toHaveCount(0);
  await expect(student.getByText(AGAIN)).toBeVisible();
  await expect(late.getByText(AGAIN)).toBeVisible();
  await expect(looker.locator('.ub-toast')).toHaveCount(0);
  await expect(cells.nth(0)).toHaveValue('0.3');
  await student.getByRole('complementary', { name: 'Node Rain' }).getByRole('button', { name: 'Apply table' }).click();
  await expect(ana.page.getByTestId('node-Rain')).toContainText('30');
  expect((await call<object[]>(ana.page, 'GET', '/api/networks?scope=mine')).length).toBeGreaterThan(0);
  for (const page of [ana.page, student, looker, late]) {
    await page.context().close();
  }
});

test('a drag and an arc that somebody is just making end when the owner switches editing off', async ({ browser }) => {
  const ana = await teacher(browser);
  const student = await visitor(browser, await ana.link('editor'));
  const before = await place(student, 'Rain');
  const title = (await student.getByTestId('node-Rain').locator('.belief-title').boundingBox())!;
  const at = { x: title.x + title.width / 2, y: title.y + title.height / 2 };
  await student.mouse.move(at.x, at.y);
  await student.mouse.down();
  await student.mouse.move(at.x + 60, at.y + 120, { steps: 5 });
  expect(await place(student, 'Rain')).not.toBe(before);
  await ana.editing(true);
  await expect(student.getByText(WATCHING)).toBeVisible();
  await expect.poll(() => place(student, 'Rain')).toBe(before);
  await student.mouse.move(at.x + 90, at.y + 150, { steps: 3 });
  expect(await place(student, 'Rain')).toBe(before);
  // the button is still down when editing is back: that is no new drag
  await ana.editing(false);
  await expect(student.getByText(AGAIN)).toBeVisible();
  await student.mouse.move(at.x + 120, at.y + 180, { steps: 3 });
  await student.mouse.up();
  expect(await place(student, 'Rain')).toBe(before);

  // the next one is, and an arc ends the same way
  await student.mouse.move(at.x, at.y);
  await student.mouse.down();
  await student.mouse.move(at.x, at.y + 100, { steps: 5 });
  await student.mouse.up();
  await expect.poll(() => place(ana.page, 'Rain')).not.toBe(before);
  const handle = (await student.locator('.react-flow__node[data-id="Rain"] .react-flow__handle.source').first().boundingBox())!;
  await student.mouse.move(handle.x + handle.width / 2, handle.y + handle.height / 2);
  await student.mouse.down();
  await student.mouse.move(handle.x + 80, handle.y + 60, { steps: 5 });
  await expect(student.locator('.react-flow__connection')).toHaveCount(1);
  await ana.editing(true);
  await expect(student.locator('.react-flow__connection')).toHaveCount(0);
  await student.mouse.up();
  await expect(student.locator('.react-flow__edge')).toHaveCount(0);
  await ana.page.context().close();
  await student.context().close();
});

test("a member's edits from before wait: one is made afterwards, and the one that no longer fits is listed", async ({ browser }) => {
  const ana = await teacher(browser);
  const bruno = await (await browser.newContext()).newPage();
  const line = { open: true };
  await bruno.routeWebSocket(/\/ws\/networks\//, (ws) => {
    const server = ws.connectToServer();
    ws.onMessage((message) => {
      if (line.open) {
        server.send(message);
      }
    });
    server.onMessage((message) => ws.send(message));
  });
  await signIn(bruno, 'Bruno Lima');
  await bruno.goto(await ana.link('editor'));
  await strip(bruno).getByRole('button', { name: 'Join' }).click();
  await expect(strip(bruno)).toHaveCount(0);
  await ready(bruno);

  // two edits that never arrive, and the page is left
  line.open = false;
  bruno.on('dialog', (dialog) => void dialog.accept());
  for (const name of ['Rain', 'Sun']) {
    await bruno.getByTestId(`node-${name}`).locator('.belief-title').click();
    const panel = bruno.getByRole('complementary', { name: `Node ${name}` });
    await panel.locator('.cpt-scroll input').nth(0).fill('0.3');
    await panel.locator('.cpt-scroll input').nth(1).fill('0.7');
    await panel.getByRole('button', { name: 'Apply table' }).click();
  }
  await bruno.goto('/');
  line.open = true;
  await ana.editing(true);
  await ana.act('set_cpt', { node: 'Rain', rows: [{ given: {}, probabilities: [0.9, 0.1] }] });

  await bruno.goto(`/?network=${ana.id}`);
  await expect(viewOnly(bruno)).toBeVisible();
  await expect(bruno.locator('.dropped-edits')).toHaveCount(0);
  await expect(bruno.getByTestId('node-Sun')).toContainText('50');

  await ana.editing(false);
  await expect(bruno.getByText(AGAIN)).toBeVisible();
  await expect(ana.page.getByTestId('node-Sun')).toContainText('30');
  const list = bruno.locator('.dropped-edits');
  await expect(list).toContainText("1 change");
  await list.getByRole('button', { name: 'Show' }).click();
  await expect(list).toContainText("Set Rain's table (someone changed it since)");
  await expect(ana.page.getByTestId('node-Rain')).toContainText('90');
  await ana.page.context().close();
  await bruno.context().close();
});

test("the owner's chip leaves the network's name its room, in Portuguese too", async ({ browser }) => {
  const page = await (await browser.newContext({ locale: 'pt-BR' })).newPage();
  await page.goto('/');
  await page.getByRole('banner').getByRole('button', { name: 'Entrar' }).click();
  await page.getByRole('button', { name: /Test University/ }).click();
  await page.getByRole('link', { name: 'Continue as Ana Souza' }).click();
  await expect(page.getByRole('button', { name: /Ana Souza/ })).toBeVisible();
  const { id } = await call<{ id: string }>(page, 'POST', '/api/networks', { name: 'Clínica do tórax, turma da manhã de 2027' });
  await call(page, 'PUT', `/api/networks/${id}/editing`, { onlyOwner: true });
  await page.goto(`/?network=${id}`);
  const eye = page.getByRole('button', { name: 'Os outros só assistem' });
  // on both sides of every width where the bar changes
  for (const width of [1761, 1760, 1400, 1399, 1101, 375]) {
    await page.setViewportSize({ width, height: 800 });
    // the bar takes its new form a moment after the window
    await expect(async () => {
      const name = (await page.locator('.ub-title').boundingBox())!;
      const brand = await page.locator('.ub-brand').evaluate((e) => Math.max(...[e, ...e.children].map((c) => c.getBoundingClientRect().right)));
      expect(name.width, `the name at ${width} px`).toBeGreaterThan(80);
      expect(brand, `UnBBayes ends before the name at ${width} px`).toBeLessThanOrEqual(name.x);
      expect((await eye.boundingBox())!.x, `the chip is after the name at ${width} px`).toBeGreaterThanOrEqual(name.x + name.width);
    }).toPass({ timeout: 5000 });
  }
  // only the eye now: its words are its tooltip, up to the chip's border
  expect(await eye.evaluate((e) => {
    const { left, top, height } = e.getBoundingClientRect();
    return document.elementFromPoint(left + 3, top + height / 2)?.closest('[title]')?.getAttribute('title');
  })).toBe('Os outros só assistem');
  // a message may use the whole width of a phone
  await page.evaluate(() => document.fonts.ready);
  await eye.click();
  await page.getByRole('button', { name: 'Desligar' }).click();
  const message = page.locator('.ub-toast');
  await expect(message).toContainText('Desligado. Ninguém mais pode editar ainda');
  expect((await message.boundingBox())!.width).toBeGreaterThan(300);
  await page.context().close();
});
