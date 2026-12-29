# Web login: Google and GitHub sign-in, guests with limits, sharing

**Status:** In review (ADR) · **Issue:** #1346 · **Updated:** 2026-12-23 (revision 3: §1 and §2 as built in
#1347, with the Uber TL's rulings on that issue)

Rommel's decision (relayed by the Chief of Staff): *"let's prioritize login then for the web so we do
this properly. OK to still use as guest, but with limitations. Full feature set with login only and we
should leverage login from gmail, github, etc."* This record makes design D10 ("OIDC login (GitHub,
Google) with owner, editor and viewer roles; no passwords to store", `web-platform.md`) concrete.

## Problem

- The public instance (web.unbbayes.org) has no accounts. A network is as private as its id.
  - Deleting needs an owner token that lives only in the browser that created it (#1283).
  - #1342 stops the list from handing ids out, but anyone with an id can still read and edit.
- Without accounts, three things can't be done properly:
  - networks kept beyond one browser;
  - sharing with roles;
  - API tokens for the Python client (REST v1, #1329).
- Rommel wants a guest mode that still works, with limits, and everything else behind sign-in with an
  account people already have.

## Goals and non-goals

**Goals:**
- Sign in with **Google and GitHub**, designed so another provider is configuration, not code.
- **No passwords**, and **no e-mail addresses**, stored.
- **Guests** keep working under stated limits. These are soft where the server can't identify a
  browser, and the record says which.
- **Signed-in users** get the full feature set.
- **Ownership and sharing:** owner, editor and viewer roles, share links, and a member list the owner
  controls.
- **Today's networks and shared links keep working** through a long, announced grace period.
- **Self-hosted, jar and Docker** keep today's behaviour by default: login is off.
- **API tokens** for the Python client and scripts.

**Non-goals:**
- Organisations, institutional SSO (SAML) and billing.
- Our own MFA: the providers do MFA.
- Live presence and per-author undo (web 2.0).
- Running more than one server instance (§2 says where that matters).
- Implementation, which comes after the Dec 14 budget reset.

## Decision summary

| Question | Decision |
|---|---|
| Library vs hosted identity | **Spring Security OAuth2 Client** in the web server; no hosted identity service |
| Providers | Google (OIDC), GitHub (OAuth 2.0 plus its user API); more through configuration |
| OAuth hardening | fixed redirect URIs; **PKCE on** (confidential client too) where the provider supports it; `state` always; OIDC `nonce`; same-origin return path only; linking starts from a CSRF-protected POST |
| Who is calling | one **`Caller`** resolved once per request or WebSocket handshake: `anonymous`, `guest`, `user`, `link` or `admin`; limits and the Authorizer take it |
| Sessions | **server-side**, in Postgres (Spring Session JDBC); `__Host-` cookies, `HttpOnly`, `Secure`, `SameSite=Lax`; idle 14 days, absolute 90 days |
| Guests | a **server-set `HttpOnly` guest cookie**; limits keyed by it plus the client address, **soft** |
| WebSocket | cookie-authenticated handshake plus an `Origin` allow-list; **the server sets `author`**; per-op role checks; close codes 4401/4403 |
| API | personal access tokens `ubb_pat_<id>_<secret>`, scoped, stored hashed; **bearer wins** over a cookie |
| Today's networks | a **`legacy`** state: the id still grants access for a **90-day grace period** (confirmed by Rommel, 2026-12-12) with a banner, claimable after sign-in; owner-token holders can still claim afterwards, until purge |
| Gallery | **one meaning:** curated, immutable, versioned models (#1329 §2). #1342's "unedited example copies" stand-in was withdrawn in #1882: until that ships the gallery lists nothing |
| Self-hosted | `unbbayes.web.auth.mode=off` by default: today's behaviour |
| Secrets | OAuth client secrets in **Secret Manager**, put there by Rommel; never in the repo or handled by an agent |

## Design

```mermaid
flowchart LR
  B[Browser] -->|"POST /auth/login/{google,github}"| SS[Spring Security OAuth2 client]
  SS -->|"OIDC / OAuth 2.0, PKCE, state"| IdP[(Google · GitHub)]
  SS --> U[UserService: find or create user + identity]
  U --> DB[(Postgres)]
  B -->|session or guest cookie + CSRF| F[CallerFilter → Caller]
  B -->|cookie + Origin| HS[WS handshake → Caller]
  Py[Python client] -->|Bearer ubb_pat_...| F
  F --> API[REST v1]
  HS --> WS[WebSocket ops]
  API --> AZ["Authorizer(Caller, network)"]
  WS --> AZ
  AZ --> NS["NetworkService(Caller, ...)"]
  NS --> LP["LimitsPolicy(Caller)"]
```

### 1. Providers and library

**Options compared**

| | Spring Security OAuth2 Client (in the server) | Hosted identity (Auth0, Clerk, Firebase Auth / Google Identity Platform) | Self-hosted IdP (Keycloak) |
|---|---|---|---|
| Cost | free | free tiers with caps; costs grow with monthly active users (unverified for 2026 prices) | free, but another service to run |
| Data processors | Google or GitHub, at sign-in only | plus the vendor, which holds the user list | none extra |
| Fit | Spring Boot already (`spring-boot-starter-oauth2-client`, `-security`) | a client SDK plus JWT checks | a separate container: too heavy for one free-tier Cloud Run instance |
| Self-hosters | they register their own OAuth app, or leave login off | they'd need a vendor account | they'd run Keycloak |
| Lock-in | none | high | low |

**Decision: Spring Security OAuth2 Client.** **Revisit if** we need SAML or more than about 5
providers.

**OAuth flow, written down because this is where the usual mistakes are made**
- **Fixed redirect URIs.** `unbbayes.web.auth.base-url` (for example `https://web.unbbayes.org`) and
  each registration's `redirect-uri` are set in configuration. They're **never derived from the
  request**, so a forged `Host` header can't steer the callback. The callback is
  `<base-url>/auth/callback/<provider>`.
- **Behind a proxy** (Cloud Run), only the scheme is taken from it: the **last** `X-Forwarded-Proto`
  entry, only `http` or `https`, and only with `unbbayes.web.trust-proxy` on. A forwarded host or port is
  never used. `server.forward-headers-strategy=framework` stays **off**: Spring takes the client's address
  from the *first* `X-Forwarded-For` entry, which the client writes, so anyone could choose their own
  rate-limit key (#1263).
- **Another provider is configuration only:** any OpenID Connect provider under
  `unbbayes.web.auth.oidc.<id>.{name,issuer-uri,client-id,client-secret}`, found from its issuer at
  start-up. The id is stored with each identity, so it is never reused for another issuer.
- **`state`** on every request (Spring's default), checked on the callback.
- **Google:** OIDC `nonce` (default) and **PKCE enabled explicitly**, with
  `OAuth2AuthorizationRequestCustomizers.withPkce()` on the request resolver. Spring turns PKCE on by
  default only for public clients.
- **GitHub:** `state`, and PKCE too: GitHub's documentation lists `code_challenge` (S256) as "strongly
  recommended" for OAuth apps (checked in #1347).
- **Starting sign-in:** `POST /auth/login/{provider}` with the CSRF token. That blocks login CSRF
  (signing a victim into the attacker's account). The token is asked for even when the browser has no
  cookie of ours yet, since that visitor is the one a forged sign-in targets. A `GET` answers 405. Starts
  are limited per client (10 at once, then one every 6 seconds), and a session made only for a sign-in
  ends after 10 idle minutes.
- **Return path:** the page to come back to is stored in the session *before* the redirect. Only a
  same-origin relative path (`/[A-Za-z0-9/_-]*`, matched as a whole, and never with `//`, which a browser
  reads as another site) is accepted, with at most one query parameter: `network`, whose value must have
  the form of this server's ids. Anything else falls back to `/`. The redirect is built from the parsed
  parts and `base-url`, and it never comes from the callback's query. Coming back to a network gives no
  access to it.
- **The outcome** is added to that address for the editor: `signin=done`, `failed` (cancelled, or the
  answer didn't check out) or `error` (this server couldn't store it), and `provider=<id>`.
  A start that is refused before it reaches the provider comes back too, because the button is a form and the
  answer replaces the page: `signin=busy` (too many starts) or `expired` (no valid CSRF token). A client that
  does not ask for HTML gets the plain 429 or 403.
- **Signing out:** `POST /auth/logout` with the CSRF token ends the session and answers 204.
  `POST /api/account/sign-out-everywhere` ends every session of the account.
- **The `SignedOut` event** (user id, and the session id or null for all of them) is published inside the
  server once the sessions are deleted, also when a new sign-in replaces one. `SignedInSockets` closes the
  account's sockets on it with 4401 (#1349). A session that expires publishes nothing, so open sockets are checked
  against their session once an hour.
- **Who am I:** `GET /api/account` (never cached, only with login on) tells the editor who is signed in
  and which providers there are. `/api/info` says `signIn: true` when login is on.
- **Account linking** (adding a second provider) is a state change:
  - it starts from `POST /account/link/{provider}` with the CSRF token;
  - the session records the linking user's id together with the request's random `state`, which serves as
    the nonce: a plain sign-in under way in another tab can't turn into a link;
  - the callback is accepted only in **that same session**, for **that user**, with that `state`;
  - otherwise it aborts, and nothing is linked;
  - an identity that already opens another account stays there, and an account has at most one identity
    per provider;
  - linking doesn't replace the session. The outcome comes back as `signin=linked`, `link-failed`,
    `link-error` (this server couldn't store it), `link-taken` (it opens another account) or `link-exists`
    (another identity of that provider is linked).

  This stops an attacker attaching their Google account to a victim's account.
- **Linking and unlinking need a recent sign-in:** at most 10 minutes ago in this session (the Uber TL's
  ruling on #2954). Otherwise a stolen session could add a provider of its own, which outlives "Sign out
  everywhere". It counts from when the session was made, not from `authenticated_at`, which can be old right
  after a sign-in. A link then comes back with `signin=sign-in-again`; an unlink answers 403
  `recent_sign_in_required`.
- **Unlinking:** `DELETE /api/account/identities/{provider}`. It is refused (409
  `last_sign_in_method`) unless another linked provider still works on this server; the
  account's row is locked meanwhile, so two unlinks at once can't remove both.
  Unlinking ends no session: the account page has "Sign out everywhere" for that.
- **Display name:** `PATCH /api/account` with `{"displayName": …}`, 1 to 40 characters, without control or
  invisible formatting characters.
- **Identity:**
  - **Google:** `sub`. The `name` is taken as a display name the user can edit.
  - **GitHub:** the numeric `id` (the `login` can change), plus the `name` or `login` as the display
    name.
  - **No e-mail is requested or stored** (scopes `openid profile` for Google; `read:user` for GitHub).
    There's no password to recover and no mail sender, so an e-mail would be personal data without a
    use.
- **Provider tokens** are used once during the callback and discarded.
- **Secrets** come from the environment (`UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID`, `…_SECRET`, and the
  same for GitHub). On Cloud Run they're mounted **from Secret Manager by Rommel**, and no agent
  creates, reads or rotates them.

### 2. Callers, sessions, CSRF and the WebSocket

**`Caller`: one seam for identity and limits.** Today `NetworkService` takes a client address string
and one global `Limits`. A `Caller` record is resolved **once** per HTTP request (`CallerFilter`) or
per WebSocket handshake (a `HandshakeInterceptor`), and passed to `NetworkService`, the `Authorizer`
and a new `LimitsPolicy`:

```java
record Caller(Kind kind, String principalId, String displayName, String clientKey, Set<String> scopes) {
  enum Kind { ANONYMOUS, GUEST, USER, LINK, ADMIN }
}
```

- `LimitsPolicy.limitsFor(caller)` returns the guest or signed-in values from §4.
- REST, the WebSocket and MCP all enter `NetworkService` with a `Caller`, so one set of checks
  applies everywhere.
- With `auth.mode=off`, every caller is `ANONYMOUS` with today's limits.

**Sessions and cookies**
- **The user session:** Spring Session JDBC on Neon. Cookie `__Host-ubb_session`, with `Secure`,
  `HttpOnly`, `SameSite=Lax` and `Path=/`.
  - Sign-in **replaces the session**: the old one is deleted and a new one made, so an id planted or read
    before it is worth nothing. Spring Security's own rotation is switched off, because the two together
    kept the old id (found by a test in #1347).
  - It holds five plain values (the account id, the name, the provider, `authenticated_at` and
    `createdAt`) and nothing from the provider. `authenticated_at` is the provider's `auth_time` when it
    sends one, else the moment of the callback.
  - Idle timeout is 14 days. The **absolute lifetime of 90 days** is checked by our filter against a
    `createdAt` session attribute, since Spring Session has no absolute limit.
  - The cookie's `Max-Age` is the 90 days, so closing the browser doesn't sign anyone out. It is written
    only when a session is made, so 14 days there would end a session in daily use; the server ends idle
    sessions itself.
  - Last-access writes happen at most once a minute. Ended sessions are cleaned up once an hour together with
    every other clean-up (`HourlyCleanUp`, #3875), not Spring Session's once a minute, so that a database that sleeps when idle can sleep.
- **The guest cookie** (login on only): `__Host-ubb_guest`, **set by the server** with the first
  network the visitor creates or imports in the editor, `HttpOnly`, `Secure`, `SameSite=Lax`, with a 256-bit random
  value. The server stores only its SHA-256 as the guest principal, on the networks it owns, so the browser never
  needs script-readable tokens. As built in #1348:
  - it lasts 90 days from its last use in the editor (`unbbayes.web.auth.guest-cookie-lifetime`), and the server refuses to
    start if that isn't longer than guest retention plus the soft delete, so it never orphans a live network;
  - only a request that echoes the CSRF cookie gets one, so a script without cookies still gets `401 login_required`
    and not a network it could never open again;
  - requests that a browser sends before the first cookie is back (a double click, two tabs) make one guest: for a
    minute, the server gives the same CSRF token the same new guest. That minute is in the memory of the one server;
  - `/api/v1` ignores it: the public API has no guests (§4).
- **CSRF:** `CookieCsrfTokenRepository` (a `__Host-XSRF-TOKEN` cookie echoed in `X-XSRF-TOKEN`; the prefix
  stops another site under the same domain from planting one) on signing in and on every
  cookie-authenticated state change, whichever cookie authenticates it: session, guest or link grant. **If a request carries `Authorization: Bearer`, the bearer token
  wins and every cookie is ignored.** Only that makes the CSRF exemption for bearer requests safe.

**WebSocket** (`/ws/networks/*`)
- **The handshake:**
  - it is authenticated by the session, guest or link-grant cookie;
  - the `Origin` must be in `unbbayes.web.allowed-origins` (already set in `EditingConfig`);
  - **no tokens in URLs.**
  - The server **accepts the upgrade, then closes** with **4401** (not signed in, or a guest without
    access) or **4403** (signed in without the role). An id that doesn't exist gets the same code, so
    ids aren't confirmed here either. A failed upgrade gives the browser no status, so
    it couldn't tell "not allowed" from "network down".
  - These closes ship with the access rules in **#1349**, which also closes a user's sockets on sign-out.
    `auth.mode` stays `off` in production until then.
- **`author` is set by the server, never by the client:**
  - with login on, `EditingHandler` ignores the `?author=` parameter, and the author is
    `user:<uuid>`, `guest:<first 16 hex of the guest principal>`, `link:<grant id>` or `admin`;
  - **the prefixes `user:`, `guest:`, `link:`, `rest` and the names `admin`, `mcp-agent` and `anonymous` are reserved**: with login
    off, a client-supplied author using them is rejected (`invalid_op`);
  - the idempotent replay key `(network, author, clientOpId)` can't then be forged across principals.
- **Every op** is authorised against the caller's current role (§5).
  - **Revocation** (sign-out, a removed member, a revoked link or token) closes affected sockets
    through an **in-process registry** of open sockets by principal and network.
  - Roles are cached per socket and invalidated by the same registry when they change.
  - **This is correct only with one server instance**, which is the deployment today (`maxScale 1`,
    #1270). More than one instance needs a shared invalidation channel: that's web 2.0's to design.
- **Default security headers:** Spring Security adds `Cache-Control: no-store` and
  `X-Frame-Options: DENY`. They're configured so that the static assets, gallery and #1329 §5's
  `ETag`/`Cache-Control` responses are unchanged. Rollout item 1's test checks that.

**MCP over HTTP (`/mcp`)**
- The admin bearer token stays an **operator credential**. It **bypasses the Authorizer**, is **not a
  user** (author `admin`, no ownership), and is meant for the server's operator only.
- Personal tokens with an `mcp` scope, which act as the user, come later (rollout item 6).

### 3. Data model (Flyway: next free numbers; V1 and V2 are on main today)

```sql
users        (id uuid pk, display_name text, created_at, last_seen_at, deleted_at null,
              gallery_maintainer bool default false)        -- granted by Rommel only (§5a)
identities   (provider text, subject text, user_id uuid fk, created_at, primary key (provider, subject))
network      + owner_user_id uuid null, + owner_guest text null,      -- V5; the hash in hex, like owner_hash (V2)
             + state text check (state in ('legacy','guest','private'))
             + restored_at timestamptz null                           -- V6; restarts a guest network's retention
                                                                      -- no guests table: the hash on the network is enough (#1348)
network_members (network_id, user_id, role check (role in ('viewer','editor')), added_by, added_at,   -- V9
                 primary key (network_id, user_id))
share_links  (id uuid pk, network_id, token_hash text unique,          -- V7; hashes in hex, like owner_hash
              role check (role in ('viewer','editor')),
              created_by, created_at, expires_at null, revoked_at null)
link_grants  (id uuid pk, share_link_id fk, holder_hash text, created_at, expires_at,
              unique (share_link_id, holder_hash))   -- a browser's cookie, or a sign-in's session
api_tokens   (id text pk, user_id, name, secret_hash bytea, scopes text[], created_at,
              last_used_at, expires_at, revoked_at null)
gallery_models (id text, version int, file bytea, provenance jsonb, published_at, published_by uuid,
              unpublished_at null, primary key (id, version))
gallery_events (id bigserial pk, at timestamptz, user_id uuid, action text check (action in
              ('publish','unpublish','grant','revoke')), model_id text, version int null, detail jsonb)
spring_session, spring_session_attributes
```

**Network states**
- **`legacy`:** every network that exists when login is turned on. The id grants read and edit, as
  today. Each one carries a banner, and it can be claimed (below). The grace period is **90 days**
  (confirmed by Rommel, 2026-12-12), counted from the day login goes live on the public instance.
  - At the end of the grace period, after a final 14-day banner, an unclaimed legacy network becomes
    an **orphaned `guest`** network: no guest principal, and §4's retention clock starts (7 days, then
    7 in soft delete).
  - Until it is purged, **its owner-token holder can still read and claim it** (§5). Nobody else can
    reach it, so the end of grace removes link access but doesn't cut off the owner.
  - **As built (#1349):** the operator sets the end, `unbbayes.web.auth.legacy-grace-end`, when sign-in goes live (#1353). The
    row in the database stays `legacy`; from that moment the `Authorizer` treats it as a guest network with no principal. So
    access ends at the date itself, on every path, with no conversion that could be late or stop half-way, and a date
    set wrong can be corrected. Editors that the link had opened are closed within a minute.
  - Retention starts at the end date, or at the network's own last edit or restore if that is later. Claiming a network the clean-up
    has deleted also restores it.
  - Turning sign-in off after the end opens these networks by their link again, like every `legacy` network (§5).
  - The data notice states the dates.
  - There's no e-mail channel, so the banner and the notice are the channel.
- **`guest`:** made by a guest in the web studio (it needs the guest cookie). Readable and editable by
  its guest principal only (guests can't share). Orphaned former legacy networks have no principal (see
  above).
- **Anonymous REST callers can't create or edit any network.** A script, curl or a notebook has no
  cookie jar, so it can't hold a guest principal, and no new `legacy` networks are made after the
  switch. Creating, importing and editing over the API need a signed-in caller or a `write` token;
  without one the answer is `401 login_required` (#1329 §8).
- **`private`:** owned by a user. Readable by the owner, members and link holders; editable by the
  owner and editors.

**Gallery models aren't networks.** They're immutable rows in `gallery_models`, served as
`/gallery/{id}@{version}` (#1329 §2). "Open a copy" creates a guest or private network.
- Until the curated gallery ships (web-1.3.0, by the PM's re-plan), the list setting
  `unbbayes.web.list-networks=gallery` lists nothing (#1882: #1342's stand-in listed visitors' unedited example copies, which exposed their ids to every visitor).
- When `gallery_models` exists, that same setting lists `gallery_models` instead.
- One word, one meaning.

**Claiming** (legacy and guest to private)
- After sign-in, the client offers "Keep the networks you made here". The server knows which ones from
  the guest cookie's principal, and from owner tokens the browser still holds from before (#1283),
  sent once in a CSRF-protected POST.
- A legacy network can also be claimed by anyone holding its owner token. Anyone with only its link
  can't claim it: the link grants access, not ownership.
- Networks made over REST, MCP or in another browser are claimable by presenting their owner token.
  Those without a token stay `legacy` until the grace period ends, and any editor of a legacy network
  can "Save a copy to my account".
- **The call** is `POST /api/v1/networks/{id}/claim` with the token in `X-Owner-Token`, one network at a time, so each
  succeeds or fails on its own. Repeating it does no harm. The owner token stops working, and everyone else who has the
  network open is disconnected at once (4401 or 4403). A guest's network needs no token: the
  guest cookie the browser sends along shows that it made it (#1348). That works only in the editor, not under `/api/v1`,
  which has no guests.
- **What to offer:** `POST /api/account/claimable` takes the owner tokens the browser still holds and answers with the
  guest's networks and the ones among the tokens' that can be claimed. It is a POST so that no token gets into an address.
- **A claim is never refused for the number of networks the account has.** The network exists already, and refusing would
  lose it to its maker when the grace period ends. It counts like any other when the account next makes one.

**Account linking** never attaches an identity because two e-mails match: there are no e-mails, and
linking is explicit (§1).

### 4. Guests and signed-in users

**How guests are identified, honestly** (accepted as soft limits by Rommel, 2026-12-12): by the server-set guest cookie plus the client address. A
guest who clears cookies, uses a private window or a second browser gets a new principal, and a NAT
(a classroom) shares an address. **Per-guest limits are therefore soft:** they shape normal use and
cap automated abuse together with the per-address limits (#1263). They don't stop a determined user.
What signing in unlocks is enforced exactly, because it is keyed to the account.

| | Guest (soft, by guest cookie plus address) | Signed in (by account) |
|---|---|---|
| Gallery | browse and open read-only; "Open a copy" to edit | same |
| Networks at a time | **3** per guest principal | **200** per user |
| Network size | **50 nodes**, compile cap **10⁶ cells** | the server's `max-nodes` (1000), compile cap 10⁷ cells (today's) |
| Kept for | **7 days after the last edit**, then soft-deleted; purged 7 days later | until deleted |
| Import | up to **256 KB** | up to 5 MB (today's upload limit) |
| Export, print | yes | yes |
| Sharing (links, members) | **no** | yes |
| Access | the guest principal (cookie) only | owner, members, link holders |
| Creation rate | **3 per minute** | 10 per minute (today's) |
| Edit rate | **5 per second**, burst 20 | 20 per second, burst 50 (today's) |
| REST and Python | **anonymous read-only gallery only** (list, fetch, query a gallery model without saving), like any caller without credentials (#1329 §8); no tokens | everything, with scoped tokens |
| MCP | **no** | yes (`mcp` scope, later) |
| Assistant / LLM | **no** | per the assistant's rules |

**Errors**
- **`401 login_required`** for limits that signing in lifts: the count, size, import size, sharing and
  the API. For the first three and the compile cap, the error also has `guestLimit` (`networks`, `nodes`, `compile` or `import`; in `details` over
  REST), so the editor can say which it was (#1348). It names what signing in unlocks, and it carries **no `WWW-Authenticate` header**: it's a
  limit, not a challenge.
- **`429 rate_limited`** with `Retry-After` for rates, the creation rate included, for guests and
  users alike.
- **Rates are per account** for a signed-in caller, wherever they are. A guest has their own rates and also shares
  their address's, since a new cookie is a new guest (#1348).
- **Retention** covers networks that have a guest principal. Orphaned legacy ones have the same number of days, from the end of
  their grace period (§3, #1349).
- Every value is a setting (`unbbayes.web.limits.guest.*`), used only when `auth.mode=on`.
- **Anonymous API callers** (no cookie, no token: curl, notebooks, the Python quick-start) are a fourth
  `Caller` kind next to guest, user and token. They may only read and run gallery models, rate-limited
  per address. #1329 §8 has the full table, the Python client's token handling (`unbbayes.login()`,
  environment variable, Colab secrets, keyring; never in a notebook file), and the per-caller limits.
  Both records keep this policy identical.

### 5. Authorization (one `Authorizer`, used by REST, WebSocket and MCP)

| Action | `legacy` | `guest` | `private` |
|---|---|---|---|
| read (open, query, export) | anyone with the id | the guest principal; for an orphaned former legacy network, its owner-token holder until purge | owner, member, link holder |
| edit (ops) | anyone with the id | the guest principal | owner, editor, editor-link holder |
| read earlier versions and past edits (#3885) | as edit | as edit | as edit; a token needs only the scope `read` |
| rename, delete, restore | owner-token holder | the guest principal | owner |
| share (links, members) | — (claim first) | — | owner |
| claim | owner-token holder; the guest principal that made it | the guest principal (after sign-in); for an orphaned former legacy network, its owner-token holder until purge | — |

- A caller who can't read a network gets **`404 unknown_network`**, so ids aren't confirmed.
- A signed-in caller without the needed role gets `403 forbidden_role`.
- **Class mode** (#3888, `network.only_owner_edits`) only takes away: while the owner has switched editing off for everybody
  else, an editor or an editor-link holder may do what a viewer may, over the WebSocket, REST and with an access token. That
  includes earlier versions. Roles and links aren't touched, so switching it off gives back what everybody had, no more. Only
  the owner may switch it, in the browser. **When blocking an account is built (#3876), the switch must not count while its
  owner is blocked:** nobody could edit the network then, and nobody could switch it off.
- **Renaming from the editor** goes over the WebSocket, as every edit does. Where only the owner token's holder may rename,
  the server's `ready` message says `renameNeedsToken`, and the editor sends the token its browser keeps inside the rename
  op, never in the URL (#2972). The server checks it for each such op and keeps it neither in the log nor for the connection.
  A browser without the token is offered no rename.
- Nobody replaces a network with a new one (`new_network`, `create_network`), its owner included: REST has no such action
  on a network, and the WebSocket answers `not_allowed`.
- With `auth.mode=off`, every network made is `legacy`, and `legacy` networks behave as before accounts. **A network made
  while sign-in was on keeps its row of this table** (#2968): nobody is signed in, so a private one answers `404
  unknown_network` (a WebSocket closes with 4404), one made over MCP still opens with its owner token, and the operator's
  token works as with sign-in on. No list shows them. The server starts, and nothing is converted: they are their owners'
  again when sign-in is back on, and networks made in between stay `legacy`.

**Share links**
- **The token travels in the fragment:** `/n/{id}#s=<token>`. The fragment never reaches the server,
  logs or `Referer`, and the page sets `Referrer-Policy: no-referrer`.
- The client exchanges the token with `POST /api/v1/share-links/redeem` (CSRF-protected for cookie
  callers):
  - **For a signed-in caller,** this grants access for the session and shows a **"Join"** button.
    Membership is created only by that click.
  - **For an anonymous caller,** the server sets an `HttpOnly` **link-grant cookie**
    (`__Host-ubb_grant`) naming the grant (`link_grants`). The WebSocket uses that cookie. Their ops
    carry the author `link:<grant id>`.
- **As built (#1349, server):**
  - One `__Host-ubb_grant` cookie holds a random value for every link the browser opens; `link_grants` has a row per link.
    The cookie lasts until the last of its links ends, and each link ends by itself on the server.
  - A grant lasts at most 90 days. Opening the link again renews it.
  - A sign-in holds its grants by its session, so signing out ends them. What the browser opened before signing in stays.
  - A guest is `link:<grant id>` on a network shared with them, and a guest's limits don't apply there.
  - A link's holder without the needed role gets `403 forbidden_role`, signed in or not: signing in would not help.
  - The token is shown once, when the link is made. The server can't show it again, so an older link can't be copied later.
  - An open editor whose link is revoked closes with 4403 at once, and within a minute of the link's own end.
- **Revoking a link** ends every grant made from it immediately, and the registry closes their sockets.
  It doesn't remove members who clicked "Join".
- **The owner sees the member list** (display names, role, joined date) with **Remove**, and can
  revoke links one by one.
- **As built (#1349, members, server):**
  - `POST /api/v1/networks/{id}/members` is the "Join" click. It needs a link that works and an account, and gives the link's
    role. Joining by a link for editors makes a viewer an editor; no link takes a role away.
  - `GET`, `PATCH .../{member}` (the role) and `DELETE .../{member}` are the owner's. The list has the providers next to the
    name, because anyone can choose any name. A network has at most 200 members.
  - Whoever has both a membership and a link may do the most that one of them allows.
  - An open editor whose role changes closes with 1013 and connects again, so that it is told the new one; a removed member's
    closes with 4403.
  - **Removing a member, or making them a viewer, does not revoke the link they came by.** While it works they can join
    again with its role, and revoking it later does not undo that. So the owner revokes the link first.
  - A deleted network keeps its members, and restoring it brings them back.
  - The networks somebody joined are open to their API tokens too, within the token's scopes. No token can join.

### 5a. Gallery maintainers (decided by Rommel, 2026-12-12: "by account")

The gallery itself ships in web-1.3.0. This section fixes the account side now, so #1347 and #1349
leave room for it.

- **The role:** `gallery_maintainer` on a user account. **Only Rommel grants or revokes it**, through an
  operator command (the admin MCP token or a CLI against the database). There's no self-service and
  no request flow. Each grant and revocation is written to `gallery_events`.
- **Publishing:** a maintainer publishes a network from the web editor as a gallery model. That creates
  a new **immutable, versioned** `gallery_models` row (`/gallery/{id}@{version}`, #1329 §2), with
  provenance (source, licence, citation) required in the publish form.
  - A version is never edited.
  - A change publishes `version + 1`, and pinned links to older versions keep working.
- **Unpublishing** is a soft delete (`unpublished_at`):
  - the model leaves the list;
  - its versions stay in the history and in `gallery_events`;
  - pinned URLs answer **410 `unpublished`** with the model's name, rather than silently disappearing.
  - Re-publishing is a new version.
- **Every publish and unpublish is logged** in `gallery_events` with the user id, model, version and
  time. Rommel reads the log on an operator page.
- **Seeding:** the first models still come from the repo's example networks, loaded by a deploy-time
  job as `published_by = null` (system). That stays fine.
- **Guardrails against a taken-over maintainer account:**
  - **Two providers:** the role can be granted only to an account with **two linked providers**
    (Google and GitHub). A single stolen provider session can't then remove the other link without
    step-up (below).
  - **Step-up before publish, unpublish, and unlinking a provider:** a fresh provider sign-in within
    the last 10 minutes (OIDC `max_age=600`, or `prompt=login` for GitHub), checked on the server from
    the session's `authenticated_at`.
  - **Rate:** at most 10 publishes or unpublishes per maintainer per day. Above that, the role is
    suspended until Rommel looks.
  - **Immutability limits the damage:** a hijacked account can add bad versions or unpublish, but it
    can't alter or destroy existing versions. Rommel can revert from the log.
  - **Open for #1347–#1349:** whether the role also expires (for example yearly re-grant), and an
    operator alert for publishes. Neither blocks web-1.2.0.
- **The API:** `POST /api/v1/gallery` (publish) and `POST /api/v1/gallery/{id}/unpublish` are
  additive to #1329. They're maintainer-only, bearer tokens can't use them (session plus step-up
  only), and they ship with web-1.3.0.

### 6. Personal access tokens

- **Format:** `ubb_pat_<id>_<secret>`.
  - `id` is 12 base32 characters, a non-secret indexed lookup key, which leak reports can quote.
  - `secret` is 43 base64url characters (256 bits). It's stored as SHA-256; no slow hash is needed at
    this entropy.
  - The `ubb_pat_` prefix suits secret scanners.
- **Creating and revoking** needs the **session plus CSRF**. A token can't create or list tokens. Each
  token is shown once, expires within at most 1 year, and has a name.
- **Scopes:**

| Scope | Allows |
|---|---|
| `read` | `GET` endpoints, read-only actions, `POST /query`, export, list `mine`/`shared` |
| `write` | implies `read`; create, import, edit actions, batch, rename, delete/restore of networks the user owns |
| `mcp` | `/mcp` as the user (later, rollout item 6); doesn't cover REST |

- **Credential precedence:** if `Authorization: Bearer` is present, it alone authenticates: cookies are
  ignored, and CSRF doesn't apply. An invalid bearer gets `401 unauthenticated`. It never falls back
  to the cookie.
- **`last_used_at`** is written at most once an hour per token.
- **Agents never handle users' tokens.**

**As built in #1352** (`unbbayes.web.auth.ApiTokens`, Flyway V8), where the text above leaves it open:

- The editor's own calls are `GET` and `POST /api/account/tokens` and `DELETE /api/account/tokens/{id}`; the page is
  `/account/tokens`. They are not part of the public API.
- A token is read **only on `/api/v1`**. The editor's unversioned `/api` and the WebSocket treat a request with a bearer as
  one from nobody, as before.
- A refused bearer (unknown, revoked, past its end, or not one of ours) gets `401 unauthenticated` with
  `WWW-Authenticate: Bearer`. A missing scope gets `403 forbidden_role` with `insufficient_scope` in the message.
- **No token can share, claim, join or open a share link:** the table gives these to no scope. They need the session.
- A token with only `mcp` opens nothing yet. The page offers `read` and `write`.
- An account has at most 20 tokens that work. One past its end stays in the list for 30 days, so its owner sees why a script
  stopped; a revoked one leaves the list at once. Either is deleted 30 days after it ended. "Sign out everywhere" ends sessions, not tokens.

### 7. Privacy (decisions 15/16)

- **Stored per user:** provider and subject (pseudonymous ids), a display name, and created and
  last-seen times. **No e-mail, avatar or provider token.**
- **Stored per API token** (#1352): its name, what it allows, when it was made, last used (to the hour) and ends, and the
  hash of its secret. All of that is deleted 30 days after the token ends or is revoked.
- **Stored per guest:** the hash of the guest cookie, on each of their networks. Nothing else, and nothing once those are
  purged (#1348).
- Request logs keep the client address for 30 days for abuse limits, the same as today.
- **Who sees what:**
  - display names are shown to collaborators on networks you edit, and to the owner of a network
    whose link you redeem while signed in;
  - the owner's display name and sign-in providers are shown to people who open their network by a link while signed in, and
    to its members. Somebody without an account doesn't get them (#3434);
  - authors in the op log are pseudonymous ids.
- **Where:** Neon Postgres (AWS us-east-1) and Cloud Run (us-east4). The notice names both, and
  Google and GitHub for sign-in.
- **Retention:**
  - guest networks: 7 days after the last edit, plus 7 days in soft delete;
  - legacy networks: the grace period, then guest retention;
  - private networks: until deleted;
  - sessions: 90 days at most;
  - tokens: at most 1 year;
  - deleted accounts: the name and the sign-in ids at once, the networks 7 days later, and the row that is left as
    `unbbayes.web.account.purge` says.
  - **Backups:** purged data survives in Neon's history and backups for that plan's retention window.
    The notice states it (unverified length; Rommel's plan sets it).
- **Account deletion** (self-service, #3824; the small form of Web 1.2.0):
  - the signed-in person deletes their own account, after a sign-in from the last 10 minutes. There is no other way to ask for it:
    no e-mail address is stored, so nobody could tell whose account a letter means;
  - **at once, in one transaction:** the display name, the provider ids, sessions, tokens, share links and memberships are
    deleted, and the account's networks are soft-deleted, shared ones too. If a step fails, nothing has changed. Open editors
    close after the commit: with 4410 on the account's own networks, elsewhere with 4401 and the reason `account deleted`;
  - it can't be undone. Nobody can restore the networks, and the same person can sign in again at once: they get a new, empty account;
  - it works with `unbbayes.web.allow-delete=false` too, which protects networks from people they don't belong to;
  - **a request already on its way** can still make, claim or restore a network, or finish a sign-in. The hourly clean-up takes that away;
  - **what stays** is a row with a random id and times, and edits in other people's networks under that id, without the name.
    What the person typed there stays too. `unbbayes.web.account.purge` says what happens to the row
    `unbbayes.web.account.delete.retention` (7 days) later: `off` (the default: nothing), `list` (the log says once an hour how
    many there are) or `delete`. The networks are purged as any deleted network, whatever this says;
  - **from Web 1.4.0 (#3825):** a data export (JSON plus each network as `.net`), and a shared network can go to one of its editors in the same
    transaction. Its members and share links stay, and the links are the new owner's. If one network can't be handed over (the person is no editor any more, or
    is at the limit), or has an editor and no choice came for it, nothing changes: a missing choice never means delete. The screens: [Handing shared networks over](web-sign-in-ux.md#handing-shared-networks-over-3825-web-140).
- **Recovery:** there is none beyond the provider. The account page asks users to link a second
  provider, and says why.
- **The data notice** (`/privacy`, #1341) covers all of the above. Rommel approves the text.
  Decided by Rommel, 2026-12-12 ("follow recommendation"):
  - **It names LGPD and GDPR formally, in plain language.**
  - **The operator is Rommel personally,** running an open-source project. It is **not a UnB
    service**. The contact is the project's contact address, which Rommel sets; no personal address
    goes in the repo.
  - **It covers:**
    - who runs the site;
    - what is collected and why;
    - retention;
    - where data is stored: Neon and Cloud Run in the US, Google and GitHub for sign-in, and the
      international transfers that implies;
    - the rights to access, export and deletion, and how to use them;
    - **no ads and no selling of data; visitors are not followed across sites or by identity (GoatCounter's visit counts stay aggregate, and GoatCounter sets no cookies of its own).**
  - **Two assumptions, unverified and not legal advice:**
    - LGPD's small-operator relief: a contact channel instead of a formal *encarregado* (DPO);
    - the GDPR Art. 27 exemption for occasional, low-risk processing: no EU representative.

    The notice relies on both, and this record marks them as assumptions.
  - **No lawyer now.** A legal check is **required before** any of these:
    - payments;
    - children's data;
    - sensitive data;
    - identity-linked analytics;
    - institutional (UnB) branding.
- **No analytics on identities.** GoatCounter's visit counting stays cookieless and aggregate.

### 8. Self-hosted, jar and Docker

- **`unbbayes.web.auth.mode`:**
  - **`off`** (the default): today's behaviour exactly on a server that never had accounts. All its networks are
    `legacy`, there are no guest limits beyond #1263, and no login UI. On a server where sign-in has been on, the
    networks made then stay closed (section 5, #2968).
  - **`on`:** startup **fails closed** without at least one provider configured, with a provider that has
    only half its credentials, without `base-url` (https, or http on this computer) or a database, or with
    `allowed-origins` empty on a non-local host.
- `compose.yaml` and the jar docs keep `off`. `deploy/cloudrun/service.yaml` sets `on`, with secrets
  referenced from Secret Manager.

### 9. Effect on REST v1 (#1329 §7)

- **Turning login on for the public instance is a one-time, deployment-level breaking change**: some
  reads return 404 instead of 200 for non-owners. It must happen **before the first web release that
  ships `/api/v1`**, so no v1 client ever depended on the old behaviour. Legacy networks keep
  answering 200 during the grace period. Their 200→404 at the end of grace is listed in #1329 §4 as
  the one announced exception to "no status change", with its date in the changelog and the notice.
  - The rollout below enforces the order: item 7, login on in production, comes before #1315's v1
    release.
  - #1329 states this. The "additive, no v2" claim now covers only the self-hosted `auth.mode=off`
    contract and the endpoints themselves.
- **Credentials, scopes and precedence** as in §6. **`author`** is set by the server (§2).
- **Anonymous, guest and signed-in access over REST**, the per-caller limits and the Python client's
  sign-in path are in #1329 §8. With `auth.mode=off`, REST stays fully open, as today.
- **`GET /api/v1/networks`:**
  - anonymous callers and guests get the gallery list, capped by `list-networks` (#1342);
  - signed-in callers can add `?scope=mine|shared` (the default for them is `gallery,mine,shared`);
  - `?deleted=true` adds the caller's own deleted networks that can still be restored, after the others (#3434). Guests can
    ask for theirs in the editor's own API;
  - personalised responses are `Cache-Control: private` with `Vary: Cookie, Authorization`, and their
    `ETag`s are never shared with the public gallery list;
  - the cursor is opaque and stable over the union.
- **Errors:**
  - `401 unauthenticated`, with `WWW-Authenticate: Bearer`, for invalid, expired or revoked
    credentials;
  - `401 login_required`, without it, for a guest limit and for an anonymous caller asking for
    something only a signed-in caller or token may do (create, import, edit, delete, MCP);
  - `403 forbidden_role`;
  - `404 unknown_network` for what the caller can't read.

## Alternatives considered

- **A hosted identity service:** rejected for cost, lock-in, and one more processor holding the user
  list.
- **JWT sessions in the browser:** rejected; they're hard to revoke and exposed to XSS.
- **Linking accounts by e-mail:** rejected as a takeover path, and e-mails aren't stored anyway.
- **Owner tokens in script-readable storage or URLs for guest access:** rejected; XSS could steal every
  guest network, and URLs leak. Server-set `HttpOnly` cookies replace them.
- **Cutting over without a legacy state:** rejected. It would break every shared link on day one and
  delete networks whose owner token was lost.

## Risks

- **The cut-over still ends legacy access eventually.** The 90-day grace period (confirmed), the
  banners, and claiming by owner-token holders until purge reduce the damage. The end of grace is the
  one announced status change on a released v1 (#1329 §4).
- **Soft guest limits** can be evaded by a determined user. Per-address limits cap the abuse.
- **One-instance assumptions** (the socket registry and role invalidation) must be revisited before
  scaling out.
- **Provider policy changes:** only `sub` or the numeric `id` are needed, and no e-mail is requested.
- **A taken-over gallery maintainer account** could publish bad models or unpublish good ones.
  Two linked providers, step-up re-auth, a daily cap, immutable versions and the event log limit and
  undo it (§5a).
- **The privacy notice rests on two unverified legal assumptions** (§7). The listed triggers require a
  legal check first.
- **Google app verification** for the consent screen may be required (unverified for
  `openid profile`). That's Rommel's step.

## Rollout (web-1.2.0; filed issues in brackets)

1. **The security baseline**, **M**, `gate:tl`. It may go with #1347; not filed yet.
   - Spring Security;
   - `auth.mode` with `off` as the default, plus the test that today's behaviour is unchanged,
     **including the static, gallery and ETag caching headers**;
   - `CallerFilter`, the handshake interceptor, and the reserved author prefixes;
   - sessions and CSRF;
   - the fail-closed startup checks.
2. **[#1347] Users and identities; Google and GitHub sign-in** (PKCE, `state`, fixed redirects,
   return-path checks); linking with CSRF and a same-session check; the account page. **M**,
   `gate:tl`.
3. **[#1349] Ownership and access:**
   - the `Authorizer`;
   - legacy, guest and private states;
   - members and share links (fragment, redeem, grants, Join);
   - the socket registry and 4401/4403;
   - claiming;
   - "my networks".

   **L**, `gate:tl`.
4. **[#1348] Guest limits:** the guest cookie, `LimitsPolicy`, and guest retention. **M**. **Depends on
   item 1's `Caller` seam and item 3's states.**
5. **[#1341] Privacy:**
   - `/privacy` (`gate:rommel`);
   - account deletion with export and ownership transfer;
   - the retention jobs;
   - legacy grace-period banners.

   **M**.
6. **Personal access tokens** (`read`, `write`, `mcp`). **M**. Not filed yet. It comes after #1315's
   rollout item 1.
7. **The Cloud Run config:** `auth.mode=on`, Secret Manager references and `base-url`. **S**,
   `gate:rommel`; not filed yet. Rommel creates the OAuth apps and secrets, and deploys. **It must land
   before the first release that ships `/api/v1`** (§9).

## Left for the implementation issues

Small details from the Web reviewer's second pass, settled in the issues rather than here:
- ~~**#1348:** the lifetime and renewal of `__Host-ubb_guest`~~: settled, see §2.
- **#1349:** `__Host-ubb_grant` expires with its share link, or at revocation, whichever comes first.
- **#1347:** keep the provider sign-in time (`authenticated_at`) in the session, so §5a's step-up can
  check it.
- **web-1.3.0, new issues to file (PM):** the gallery-maintainer role and Rommel's grant/revoke
  command; publishing from the editor (form with provenance, step-up, `POST /api/v1/gallery`);
  unpublishing (410 on pinned URLs); the `gallery_events` log and its operator page.
- **#1347:** display names can be edited, so member lists and presence also show the provider (for
  example "Ana (GitHub)"), and flag a name that matches another collaborator's.

## Questions for Rommel (all decided)

1. ~~The cut-over~~: **decided.** 90 days, confirmed by Rommel, 2026-12-12 (relayed by the Chief of
   Staff).
2. ~~Soft guest limits~~: **decided.** "Per browser" is accepted as a soft limit (a guest cookie plus
   the address), with the starting values in §4. Decided by Rommel, 2026-12-12 (relayed by the Chief
   of Staff).
3. ~~Gallery maintainers~~: **decided:** by account (§5a). Decided by Rommel, 2026-12-12 (relayed by
   the Chief of Staff).
4. ~~Legal~~: **decided:** follow the recommendation in §7: LGPD and GDPR named, Rommel as the
   operator, two marked assumptions, and a legal check before the listed triggers. Decided by Rommel,
   2026-12-12 (relayed by the Chief of Staff).

All four questions are decided.
