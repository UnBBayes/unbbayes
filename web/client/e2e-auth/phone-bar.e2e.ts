// The top bar on a phone with accounts on (#3645): as a guest, signed in and with "View only", in both languages.
import { expect, test, type Browser, type Page } from '@playwright/test';

/** Screenshots go to UB_AUTH_SHOTS. */
async function shot(page: Page, file: string) {
  if (process.env.UB_AUTH_SHOTS) {
    await page.screenshot({ path: `${process.env.UB_AUTH_SHOTS}/${file}.png` });
  }
}

const WORDS = {
  en: { signIn: 'Sign in', go: 'Continue with Test University', account: 'Account: Ana Souza', more: 'More', share: 'Share', viewOnly: 'View only', undo: 'Undo', export: 'Export', copy: 'Open a copy', signOut: 'Sign out' },
  'pt-BR': { signIn: 'Entrar', go: 'Continuar com Test University', account: 'Conta: Ana Souza', more: 'Mais', share: 'Compartilhar', viewOnly: 'Só leitura', undo: 'Desfazer', export: 'Exportar', copy: 'Abrir uma cópia', signOut: 'Sair' },
} as const;
const NAME = 'A very long name for a network about rain in the orchard';
const pageWidth = (page: Page) => page.evaluate(() => document.documentElement.scrollWidth);

/** A network of one node, made by whoever has the page. */
const make = (page: Page) =>
  page.evaluate(async (name) => {
    const form = new FormData();
    form.append('file', new Blob(['net\n{\n}\nnode Rain\n{\n states = ("yes" "no");\n position = (50 50);\n}\npotential (Rain)\n{\n data = (0.5 0.5);\n}\n']), 'rain.net');
    const { id } = await (await fetch('/api/networks/import', { method: 'POST', body: form })).json();
    await fetch(`/api/networks/${id}`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ name }) });
    return id as string;
  }, NAME);

async function phone(browser: Browser, locale: keyof typeof WORDS) {
  const context = await browser.newContext({ locale, colorScheme: locale === 'en' ? 'light' : 'dark', viewport: { width: 375, height: 812 }, hasTouch: true });
  return { context, page: await context.newPage() };
}

for (const locale of ['en', 'pt-BR'] as const) {
  const words = WORDS[locale];

  test(`the bar fits a phone for a guest, an account and somebody who may only view (${locale})`, async ({ browser }) => {
    const { context, page } = await phone(browser, locale);
    const bar = page.getByRole('banner');
    const more = bar.getByRole('button', { name: words.more, exact: true });

    // a guest: "Sign in" is in the menu
    await page.goto('/');
    expect(await pageWidth(page)).toBe(375);
    await page.goto(`/?network=${await make(page)}`);
    await expect(page.locator('.react-flow__node')).toHaveCount(1);
    await expect(more).toBeInViewport({ ratio: 1 });
    await expect(bar.getByRole('button', { name: words.share })).toBeInViewport({ ratio: 1 });
    expect(await pageWidth(page)).toBe(375);
    await more.tap();
    const saved = page.getByRole('menuitem', { name: words.export, exact: true });
    await saved.tap();
    await shot(page, `94-phone-menu-export-${locale}`);
    await saved.tap();
    await shot(page, `95-phone-menu-guest-${locale}`);
    await page.getByRole('menuitem', { name: words.signIn }).tap();
    await page.getByRole('button', { name: words.go }).tap();
    await page.getByRole('link', { name: 'Continue as Ana Souza' }).tap();
    await expect(page).toHaveURL(/network=|\/$/);

    // an account: its menu is folded in "⋯"
    await page.goto('/');
    await expect(bar.getByRole('button', { name: words.account })).toBeVisible();
    expect(await pageWidth(page)).toBe(375);
    const id = await make(page);
    await page.goto(`/?network=${id}`);
    await expect(page.locator('.react-flow__node')).toHaveCount(1);
    expect(await pageWidth(page)).toBe(375);
    await shot(page, `96-phone-bar-account-${locale}`);
    await more.tap();
    await page.getByRole('menuitem', { name: words.account }).tap();
    await expect(page.getByRole('menuitem', { name: words.signOut })).toBeInViewport({ ratio: 1 });
    await shot(page, `97-phone-menu-account-${locale}`);
    await page.keyboard.press('Escape');
    // the whole bar of a wider window fits too, with the longest of everything in it
    await page.setViewportSize({ width: 768, height: 812 });
    await expect(bar.getByRole('button', { name: words.undo })).toBeInViewport({ ratio: 1 });
    await shot(page, `96-tablet-bar-${locale}`);
    for (const width of [600, 768, 1100, 1101, 1200, 1280, 1281]) {
      await page.setViewportSize({ width, height: 812 });
      await expect(more).toHaveCount(width <= 1100 ? 1 : 0);
      expect(await pageWidth(page), `at ${width}`).toBe(width);
      expect(await bar.evaluate((b) => b.scrollWidth <= b.clientWidth), `the bar at ${width}`).toBe(true);
      expect((await bar.getByRole('heading', { level: 1 }).boundingBox())!.width, `the network's name at ${width}`).toBeGreaterThan(80);
      expect((await bar.locator('.ub-logo').boundingBox())!.width, `the mark at ${width}`).toBe(28);
    }
    const token = await page.evaluate(
      async (network) =>
        (await (await fetch(`/api/networks/${network}/share-links`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{"role":"viewer"}' })).json()).token as string,
      id,
    );
    await context.close();

    // somebody who may only view: the menu's commands say why they are off
    const visitor = await phone(browser, locale);
    await visitor.page.goto(`/n/${id}#s=${token}`);
    await expect(visitor.page.getByRole('button', { name: words.viewOnly })).toBeInViewport({ ratio: 1 });
    expect(await pageWidth(visitor.page)).toBe(375);
    await visitor.page.getByRole('button', { name: words.more, exact: true }).tap();
    await shot(visitor.page, `98-phone-menu-view-only-${locale}`);
    await visitor.page.getByRole('menuitem', { name: words.undo }).tap({ force: true }); // it says it is off, and why
    await expect(visitor.page.getByRole('dialog', { name: words.viewOnly }).getByRole('button', { name: words.copy })).toBeInViewport({ ratio: 1 });
    await shot(visitor.page, `99-phone-view-only-why-${locale}`);
    await visitor.context.close();
  });
}
