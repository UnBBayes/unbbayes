// Screenshots of signing in for the web editor's tutorial and guide (#3680), run with `npm run docs-shots-auth` (English)
// and `UB_DOCS_LOCALE=pt npm run docs-shots-auth` (Portuguese). Like the browser tests of sign-in it needs an empty
// PostgreSQL (UB_AUTH_DB; playwright.auth.config.ts says how to start one) and signs in at the small provider of
// e2e-auth/provider.mjs. Google and GitHub are here with made-up ids, so that the dialog has their buttons as on the public
// copy; nothing here presses those, and neither is ever contacted.
import { defineConfig } from '@playwright/test';

import docs from './playwright.docs.config';

const port = Number(process.env.UB_DOCS_AUTH_PORT ?? 18094);
const providerPort = port + 1;
const site = `http://localhost:${port}`;
const provider = `http://localhost:${providerPort}`;
const jar = /java -jar (\S+)/.exec((docs.webServer as { command: string }).command)![1];

const settings = {
  'server.port': port,
  'server.address': 'localhost',
  'spring.profiles.active': 'postgres',
  'spring.datasource.url': process.env.UB_AUTH_DB ?? 'jdbc:postgresql://127.0.0.1:5432/postgres',
  'spring.datasource.username': 'postgres',
  'spring.datasource.password': process.env.UB_AUTH_DB_PASSWORD ?? 'test',
  'unbbayes.web.allowed-origins': site,
  'unbbayes.web.list-networks': 'gallery',
  'unbbayes.web.auth.mode': 'on',
  'unbbayes.web.auth.base-url': site,
  'unbbayes.web.auth.google.client-id': 'made-up',
  'unbbayes.web.auth.google.client-secret': 'made-up',
  'unbbayes.web.auth.github.client-id': 'made-up',
  'unbbayes.web.auth.github.client-secret': 'made-up',
  'unbbayes.web.auth.oidc.uni.name': 'Example University',
  'unbbayes.web.auth.oidc.uni.issuer-uri': provider,
  'unbbayes.web.auth.oidc.uni.client-id': 'test-client',
  'unbbayes.web.auth.oidc.uni.client-secret': 'test-secret',
};

export default defineConfig({
  ...docs,
  testMatch: '**/*.auth-shots.ts',
  // the dialogs are read more easily in a smaller window than the guide's first pictures
  use: { ...docs.use, baseURL: site, viewport: { width: 1280, height: 800 } },
  webServer: [
    {
      command: `node e2e-auth/provider.mjs ${providerPort} ${site}/auth/callback/`,
      url: `${provider}/.well-known/openid-configuration`,
      reuseExistingServer: false,
    },
    {
      command: `java -jar ${jar} ${Object.entries(settings).map(([name, value]) => `"--${name}=${value}"`).join(' ')}`,
      url: `${site}/actuator/health`,
      timeout: 120_000,
      reuseExistingServer: false,
      stdout: 'ignore',
      stderr: 'pipe',
    },
  ],
});
