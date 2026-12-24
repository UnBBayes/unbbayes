// The release's smoke test (tools/release/web/smoke-test.sh) passes on a server with sign-in, where it has to work as a guest
// (#1353), and on one without. It is what tells an operator that a deploy worked.
import { expect, test } from '@playwright/test';
import { execFile } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { promisify } from 'node:util';
import { beforeAccounts } from '../playwright.auth.config';

const script = fileURLToPath(new URL('../../../tools/release/web/smoke-test.sh', import.meta.url));

/** What the script printed; an exit code other than 0 fails the test with it. */
const smoke = (server: string) => promisify(execFile)('bash', [script, server], { env: { ...process.env, SMOKE_ALLOW_REMOTE: '1' }, timeout: 25_000 });

test('the smoke test passes with sign-in on, as a guest, and with sign-in off', async ({ baseURL }) => {
  const [on, off] = await Promise.all([smoke(baseURL!), smoke(beforeAccounts)]); // each listens for five seconds
  expect(on.stderr).toBe('');
  expect(on.stdout).toContain('as a guest: sign-in is on');
  expect(on.stdout).toContain('smoke test passed');

  expect(off.stderr).toBe('');
  expect(off.stdout).not.toContain('guest');
  expect(off.stdout).toContain('smoke test passed');
});
