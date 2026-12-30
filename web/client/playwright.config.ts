// Browser tests of the editor (issue #959), run with `npm run e2e`. They start the service's jar,
// which serves the editor built into it (`mvn -Pclient package` in web/server), on a port of its
// own with the in-memory store, so every run starts empty. The numbers they check come from
// e2e/fixtures/desktop.json, which web/server's E2eFixtureTest checks against the desktop's core.
import { defineConfig, devices } from '@playwright/test';
import { readdirSync } from 'node:fs';

const port = Number(process.env.UB_E2E_PORT ?? 18080);

/** The jar to start: UB_E2E_JAR, else the one in web/server/target. */
export function jar(): string {
  if (process.env.UB_E2E_JAR) {
    return process.env.UB_E2E_JAR;
  }
  const target = '../server/target';
  const found = readdirSync(target).find((f) => /^unbbayes-web-server-.*\.jar$/.test(f));
  if (!found) {
    throw new Error('no jar in web/server/target: run mvn -Pclient package there, or set UB_E2E_JAR');
  }
  return `${target}/${found}`;
}

export default defineConfig({
  testDir: 'e2e',
  testMatch: '**/*.e2e.ts',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  forbidOnly: !!process.env.CI,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: `http://127.0.0.1:${port}`,
    viewport: { width: 1400, height: 860 },
    trace: 'off',
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1400, height: 860 } } },
    // the paint check (#1880) also runs in the other two engines the editor's users have, where they are
    // installed: the web CI sets UB_E2E_ENGINES=all; the release build and a local run use Chromium only
    ...(process.env.UB_E2E_ENGINES === 'all'
      ? [
          { name: 'firefox', testMatch: '**/paint.e2e.ts', use: { ...devices['Desktop Firefox'], viewport: { width: 1400, height: 860 } } },
          { name: 'webkit', testMatch: '**/paint.e2e.ts', use: { ...devices['Desktop Safari'], viewport: { width: 1400, height: 860 } } },
        ]
      : []),
  ],
  webServer: {
    command: `java -jar ${jar()} --server.port=${port} --server.address=127.0.0.1 --unbbayes.web.limits.create-per-minute=1000 --unbbayes.web.auth.privacy-notice=/privacy --unbbayes.web.auth.terms-of-use=/terms --unbbayes.web.gallery.enabled=true`,
    url: `http://127.0.0.1:${port}/actuator/health`,
    timeout: 120_000,
    reuseExistingServer: false,
    stdout: 'ignore',
    stderr: 'pipe',
  },
});
