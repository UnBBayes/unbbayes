// A canvas card is painted with the beliefs it holds (#1880). After observing X = yes in the evidence panel
// with a real click, the screen showed X's card still painted "11.0% / no 89.0%" in one embedded Chromium while
// the page itself held 100% / 0%. This checks, in every engine the editor's users have (Chromium, Firefox,
// WebKit), that the card as painted after the click is pixel-equal to the card painted afresh (the view switched
// to Compact and back, which makes the browser draw the card's text again), and that the text is right.
import { expect, test } from '@playwright/test';
import { openFile } from './helpers';

test('the card of an observed node is painted with its new beliefs', async ({ page }, testInfo) => {
  await openFile(page, 'asia.net');
  const card = page.getByTestId('node-X');
  await expect(card).toContainText('11.0%');

  // a real mouse click on the panel's button, as a person does it
  await page.getByLabel('Observe X = yes').first().click();
  await expect(card).toContainText('100%');
  await expect(card).toContainText('0%');
  await page.waitForTimeout(500); // let any transition and repaint settle
  const painted = await card.screenshot();

  // draw the card afresh: Compact hides the bars, Beliefs draws them again
  await page.getByRole('button', { name: 'Compact', exact: true }).click();
  await page.getByRole('button', { name: 'Beliefs', exact: true }).click();
  await expect(card).toContainText('100%');
  await page.waitForTimeout(500);
  const fresh = await card.screenshot();

  // keep both pictures with the report so a difference can be looked at, not guessed
  await testInfo.attach('painted-after-click', { body: painted, contentType: 'image/png' });
  await testInfo.attach('drawn-afresh', { body: fresh, contentType: 'image/png' });
  expect(painted.equals(fresh), 'the card as painted after the click equals the card drawn afresh').toBe(true);
});
