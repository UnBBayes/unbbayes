// The privacy notice's own page, /privacy (issue #3830), as the server sends it. The words may still be a placeholder: the
// page then answers 503, and looks the same.
import { expect, test } from '@playwright/test';

test('the page says it is about privacy, and the start page does not', async ({ request }) => {
  // deploy.sh tells the notice from the start page by that word, because any unknown address answers with the start page
  const start = await request.get('/');
  expect(start.status()).toBe(200);
  expect(await start.text()).not.toMatch(/privac[yi]/i);
  const notice = await request.get('/privacy');
  expect([200, 503]).toContain(notice.status());
  expect(await notice.text()).toMatch(/privac[yi]/i);
});

for (const [locale, title, other, otherTitle] of [
  ['en-US', 'Privacy notice', 'Português', 'Aviso de privacidade'],
  ['pt-BR', 'Aviso de privacidade', 'English', 'Privacy notice'],
]) {
  test.describe(locale, () => {
    test.use({ locale, viewport: { width: 360, height: 740 }, javaScriptEnabled: false });
    test('reads in both languages on a phone, without JavaScript', async ({ page }) => {
      await page.goto('/privacy#guests');
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(title);
      await expect(page.locator('#guests')).toBeInViewport();
      await page.getByRole('link', { name: other }).click();
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(otherTitle);
      await expect(page.getByRole('link', { name: 'UnBBayes', exact: true })).toHaveAttribute('href', '/');
    });
  });
}

test('is dark where the system is, unless the person chose light in the editor', async ({ page }) => {
  const back = () => page.evaluate(() => getComputedStyle(document.body).backgroundColor);
  const dark = 'rgb(30, 33, 41)';
  await page.emulateMedia({ colorScheme: 'dark' });
  await page.goto('/privacy');
  expect(await back()).toBe(dark);
  await page.evaluate(() => localStorage.setItem('unbbayes.theme', 'light'));
  await page.reload();
  expect(await back()).toBe('rgb(255, 255, 255)');
  await page.emulateMedia({ colorScheme: 'light' });
  await page.evaluate(() => localStorage.setItem('unbbayes.theme', 'dark'));
  await page.reload();
  expect(await back()).toBe(dark);
  await page.setViewportSize({ width: 320, height: 640 });
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320);
});

// #3921: the last column, how long data is kept, was cut on a phone, and nothing showed that the table scrolled
for (const lang of ['en', 'pt']) {
  test(`the tables are read whole on a phone (${lang})`, async ({ page }) => {
    const tables = page.getByRole('table');
    await page.setViewportSize({ width: 1400, height: 900 });
    await page.goto(`/privacy?lang=${lang}`);
    await expect(tables).toHaveCount(3);
    const cell = tables.first().getByRole('cell').nth(2);
    const title = () => cell.evaluate((td) => getComputedStyle(td, '::before').content);
    expect(await title()).toBe('none');
    expect(await cell.evaluate((td) => getComputedStyle(td).display)).toBe('table-cell');
    for (const width of [375, 320]) {
      await page.setViewportSize({ width, height: 700 });
      const wider = await page.locator('.table, .table *').evaluateAll((all) =>
        all.filter((e) => !e.closest('thead') && (e.scrollWidth > e.clientWidth + 1 && e.clientWidth > 0 || e.getBoundingClientRect().right > innerWidth)).map((e) => e.outerHTML.slice(0, 80)));
      expect(wider, `${width} px`).toEqual([]);
      expect(await title()).toContain(lang === 'en' ? 'How long: ' : 'Por quanto tempo: ');
      // still a table, with its titles, for a screen reader
      await expect(tables.first().getByRole('columnheader')).toHaveCount(3);
      await expect(tables.first().getByRole('row').nth(1).getByRole('cell')).toHaveCount(3);
    }
  });
}

// the terms of use are the same kind of page (#3863)
test('the terms of use open in both languages on a phone, and the start page does not name them', async ({ page, request }) => {
  expect(await (await request.get('/')).text()).not.toMatch(/terms of use|termos de uso/i); // deploy.sh looks for these words
  await page.setViewportSize({ width: 360, height: 740 });
  await page.goto('/terms?lang=pt');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Termos de uso');
  await page.getByRole('link', { name: 'English' }).click();
  await expect(page).toHaveURL(/\/terms\?lang=en$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Terms of use');
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(360);
});
