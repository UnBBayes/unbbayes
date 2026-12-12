// An influence diagram in the browser (#959): the oil wildcatter's expected utilities as the
// desktop computes them.
import { expect, test } from '@playwright/test';
import { desktop, openFile } from './helpers';

test('the oil wildcatter shows the desktop expected utilities', async ({ page }) => {
  await openFile(page, 'oil-wildcatter.net');
  const want = desktop['oil-wildcatter.net'][0].posteriors;
  // Test: test 22.5, no test 20 (the desktop's decision marginals are expected utilities)
  for (const decision of ['Test']) {
    const card = page.getByTestId(`node-${decision}`);
    for (const eu of want[decision]) {
      await expect(card).toContainText(eu.toFixed(1).replace(/\.0$/, ''));
    }
  }
});
