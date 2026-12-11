// Screenshots for the web editor's user guide and tutorial (#1205), run with `npm run docs-shots`
// (English) and `UB_DOCS_LOCALE=pt npm run docs-shots` (Portuguese). Like the browser tests, it
// starts the service's jar with the in-memory store, so each language starts from an empty server.
// It uses the Chrome installed on the machine (no browser download) and runs headless.
import { defineConfig } from '@playwright/test';
import { readdirSync } from 'node:fs';

const port = Number(process.env.UB_DOCS_PORT ?? 18090);
const locale = process.env.UB_DOCS_LOCALE === 'pt' ? 'pt-BR' : 'en-US';

/** The jar to start: UB_E2E_JAR, else the one in web/server/target. */
function jar(): string {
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
  testDir: 'docs-shots',
  testMatch: '**/*.shots.ts',
  workers: 1,
  retries: 0,
  timeout: 240_000,
  reporter: 'list',
  use: {
    baseURL: `http://127.0.0.1:${port}`,
    channel: 'chrome',
    headless: true,
    locale,
    colorScheme: 'light',
    // the size of the guide's first screenshots (#972)
    viewport: { width: 1600, height: 950 },
  },
  webServer: {
    command: `java -jar ${jar()} --server.port=${port} --server.address=127.0.0.1 --unbbayes.web.limits.create-per-minute=1000`,
    url: `http://127.0.0.1:${port}/actuator/health`,
    timeout: 120_000,
    reuseExistingServer: false,
  },
});
