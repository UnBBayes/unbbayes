// The sign-in flows in a real browser (issue #1347), run with `npm run e2e-auth`: the service's jar with sign-in on, a
// provider of our own on this computer (e2e-auth/provider.mjs), and PostgreSQL, which sessions need. Start an empty one:
//   docker run --rm -d -p 5433:5432 -e POSTGRES_PASSWORD=test postgres:17-alpine
// and set UB_AUTH_DB=jdbc:postgresql://127.0.0.1:5433/postgres (user postgres, password UB_AUTH_DB_PASSWORD or `test`).
import { defineConfig, devices } from '@playwright/test';

import base from './playwright.config';

const port = Number(process.env.UB_AUTH_PORT ?? 18081);
const providerPort = port + 1;
const beforePort = port + 2;
// localhost, not 127.0.0.1: browsers keep Secure cookies over plain http only for it
const site = `http://localhost:${port}`;
const provider = `http://localhost:${providerPort}`;
const jar = /java -jar (\S+)/.exec((base.webServer as { command: string }).command)![1];
const oidc = (id: string, name: string) =>
  `"--unbbayes.web.auth.oidc.${id}.name=${name}" --unbbayes.web.auth.oidc.${id}.issuer-uri=${provider} ` +
  `--unbbayes.web.auth.oidc.${id}.client-id=test-client --unbbayes.web.auth.oidc.${id}.client-secret=test-secret`;

/** When the links of networks from before accounts end (#1349): so far off that the banner does not warn yet. */
export const linksEnd = `${new Date(Date.now() + 60 * 86_400_000).toISOString().slice(0, 10)}T12:00:00Z`;

/** The operator's own privacy notice (#3558): with it the site has its footer and the cookie bar. Only its address is used. */
export const privacyNotice = 'https://example.org/privacy';
export const termsOfUse = 'https://example.org/terms';

/** The service on one port, with the database and whatever `more` sets. */
const service = (servicePort: number, origin: string, more: string) => ({
  command:
    `java -jar ${jar} --server.port=${servicePort} --server.address=localhost --spring.profiles.active=postgres ` +
    `--spring.datasource.url=${process.env.UB_AUTH_DB ?? 'jdbc:postgresql://127.0.0.1:5432/postgres'} --spring.datasource.username=postgres ` +
    `--spring.datasource.password=${process.env.UB_AUTH_DB_PASSWORD ?? 'test'} --unbbayes.web.allowed-origins=${origin} ` +
    // all tests come from one address, and make more networks in a minute than a person may, above all with --repeat-each
    `--unbbayes.web.limits.create-per-minute=1000 ${more}`,
  url: `${origin}/actuator/health`,
  timeout: 120_000,
  reuseExistingServer: false,
  stdout: 'ignore' as const,
  stderr: 'pipe' as const,
});

/** The same database served with sign-in off, as before accounts: a network made here is `legacy` to the other (#2972). */
export const beforeAccounts = `http://localhost:${beforePort}`;

export default defineConfig({
  testDir: 'e2e-auth',
  testMatch: '**/*.e2e.ts',
  outputDir: 'test-results/auth',
  workers: 1,
  retries: 0,
  forbidOnly: !!process.env.CI,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never', outputFolder: 'playwright-report/auth' }]] : 'list',
  use: { ...devices['Desktop Chrome'], baseURL: site, viewport: { width: 1280, height: 800 }, locale: 'en-US', trace: 'off' },
  webServer: [
    {
      command: `node e2e-auth/provider.mjs ${providerPort} ${site}/auth/callback/`,
      url: `${provider}/.well-known/openid-configuration`,
      reuseExistingServer: false,
    },
    service(port, site, `--unbbayes.web.auth.mode=on --unbbayes.web.auth.base-url=${site} --unbbayes.web.limits.sign-ins-per-minute=100 --unbbayes.web.auth.legacy-grace-end=${linksEnd} --unbbayes.web.auth.privacy-notice=${privacyNotice} --unbbayes.web.auth.terms-of-use=${termsOfUse} ${oidc('uni', 'Test University')} ${oidc('lab', 'Test Lab')}`),
    service(beforePort, beforeAccounts, '--unbbayes.web.auth.mode=off'),
  ],
});
