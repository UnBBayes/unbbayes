// A small OpenID Connect provider for the sign-in browser tests (issue #1347), on this computer only: it asks who you
// are with a page of buttons, one of them Cancel. Like a real one it wants its own redirect address, the client's
// secret and the PKCE verifier. No real provider is ever contacted. Run: node provider.mjs <port> <redirect base>
import { createHash, createSign, generateKeyPairSync, randomUUID } from 'node:crypto';
import { createServer } from 'node:http';

const port = Number(process.argv[2]);
const redirectBase = process.argv[3];
const issuer = `http://localhost:${port}`;
const CLIENT = 'test-client';
const SECRET = 'test-secret';
const PEOPLE = { ana: 'Ana Souza', bruno: 'Bruno Lima', carla: 'Carla Dias' };

const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
const base64 = (value) => Buffer.from(typeof value === 'string' ? value : JSON.stringify(value)).toString('base64url');
const grants = new Map();

function idToken(grant) {
  const now = Math.floor(Date.now() / 1000);
  const claims = { iss: issuer, aud: CLIENT, sub: grant.person, name: PEOPLE[grant.person], iat: now, exp: now + 300, auth_time: now, nonce: grant.nonce };
  const text = `${base64({ alg: 'RS256', kid: 'k1' })}.${base64(claims)}`;
  return `${text}.${createSign('RSA-SHA256').update(text).sign(privateKey, 'base64url')}`;
}

createServer(async (request, response) => {
  const url = new URL(request.url, issuer);
  const json = (status, body) => response.writeHead(status, { 'Content-Type': 'application/json' }).end(JSON.stringify(body));
  if (url.pathname === '/.well-known/openid-configuration') {
    json(200, {
      issuer,
      authorization_endpoint: `${issuer}/authorize`,
      token_endpoint: `${issuer}/token`,
      jwks_uri: `${issuer}/jwks`,
      userinfo_endpoint: `${issuer}/userinfo`,
      subject_types_supported: ['public'],
      response_types_supported: ['code'],
      id_token_signing_alg_values_supported: ['RS256'],
    });
  } else if (url.pathname === '/jwks') {
    json(200, { keys: [{ ...publicKey.export({ format: 'jwk' }), kid: 'k1', use: 'sig', alg: 'RS256' }] });
  } else if (url.pathname === '/authorize') {
    const q = url.searchParams;
    const back = q.get('redirect_uri') ?? '';
    if (!back.startsWith(redirectBase) || q.get('client_id') !== CLIENT || q.get('code_challenge_method') !== 'S256') {
      json(400, { error: 'invalid_request' });
      return;
    }
    const choice = (label, query) => `<p><a href="${back}?${new URLSearchParams({ ...query, state: q.get('state') }).toString().replaceAll('&', '&amp;')}">${label}</a></p>`;
    const people = Object.entries(PEOPLE).map(([person, name]) => {
      const code = randomUUID();
      grants.set(code, { person, nonce: q.get('nonce'), challenge: q.get('code_challenge'), back });
      return choice(`Continue as ${name}`, { code });
    });
    response
      .writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' })
      .end(`<!doctype html><title>Test provider</title><h1>Test provider</h1>${people.join('')}${choice('Cancel', { error: 'access_denied' })}`);
  } else if (url.pathname === '/token') {
    let text = '';
    for await (const chunk of request) {
      text += chunk;
    }
    const q = new URLSearchParams(text);
    const grant = grants.get(q.get('code'));
    grants.delete(q.get('code'));
    const known = request.headers.authorization === `Basic ${Buffer.from(`${CLIENT}:${SECRET}`).toString('base64')}`;
    const verified = createHash('sha256').update(q.get('code_verifier') ?? '').digest('base64url');
    if (!grant || !known || grant.back !== q.get('redirect_uri') || grant.challenge !== verified) {
      json(400, { error: 'invalid_grant' });
      return;
    }
    json(200, { access_token: grant.person, token_type: 'Bearer', expires_in: 300, scope: 'openid profile', id_token: idToken(grant) });
  } else if (url.pathname === '/userinfo') {
    const person = (request.headers.authorization ?? '').replace('Bearer ', '');
    json(200, { sub: person, name: PEOPLE[person] });
  } else {
    json(404, {});
  }
  // not 'localhost', which Node may take as IPv6 only while Java asks over IPv4
}).listen(port, '127.0.0.1');
