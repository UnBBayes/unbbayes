// Browser check of a deployed preview (#1393): the four flows of the web release gate plus the two-visitor
// isolation of #1879, in Firefox and WebKit (Chromium too), against a URL that is already running. Started
// by hand from the "Web preview browsers" workflow, with PREVIEW_URL set. Nothing here starts a server.
import { defineConfig, devices } from '@playwright/test';

const url = process.env.PREVIEW_URL;
if (!url) {
  throw new Error('set PREVIEW_URL to the preview to check, e.g. https://rc6---unbbayes-web-xxxx.a.run.app');
}

export default defineConfig({
  testDir: 'e2e-preview',
  testMatch: '**/*.preview.ts',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  // A test may wait up to about a minute for the server's creation limit (reserveCreations), so the default 30 s is too short.
  timeout: 150_000,
  reporter: [['list']],
  use: { baseURL: url, viewport: { width: 1400, height: 860 }, trace: 'off' },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1400, height: 860 } } },
    { name: 'firefox', use: { ...devices['Desktop Firefox'], viewport: { width: 1400, height: 860 } } },
    { name: 'webkit', use: { ...devices['Desktop Safari'], viewport: { width: 1400, height: 860 } } },
  ],
});
