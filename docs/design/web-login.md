# Web login: Google and GitHub sign-in, guests with limits, sharing

**Status:** In review (ADR) · **Issue:** #1346 · **Updated:** 2026-12-12

Rommel's decision (relayed by the Chief of Staff): *"let's prioritize login then for the web so we do
this properly. OK to still use as guest, but with limitations. Full feature set with login only and we
should leverage login from gmail, github, etc."* This record makes design D10 ("OIDC login (GitHub,
Google) with owner, editor and viewer roles; no passwords to store", `web-platform.md`) concrete.

## Problem

- The public instance (web.unbbayes.org) has no accounts. A network is as private as its id.
  - Until #1342 deploys, the list endpoint hands every id out.
  - Deleting needs an owner token that lives only in the browser that created the network (#1283).
- Without accounts, three things can't be done properly:
  - networks kept beyond one browser;
  - sharing with roles;
  - API tokens for the Python client (REST v1, #1329).
- Rommel wants a guest mode that still works, with limits, and everything else behind a sign-in with
  an account people already have.

## Goals and non-goals

**Goals:**
- Sign in with **Google and GitHub**, designed so another provider (for example Microsoft or ORCID) is
  configuration, not code.
- **No passwords** stored, ever.
- **Guests** keep working, under precise, testable limits. **Signed-in users** get the full feature
  set.
- **Ownership and sharing:** owner, editor and viewer roles, plus share links.
- **Minimal personal data**, with retention, account deletion and a data notice (decisions 15/16).
- **Self-hosted, jar and Docker** keep today's behaviour by default: login is off.
- **API tokens** for the Python client and scripts.

**Non-goals:**
- Organisations and teams.
- SSO for institutions (SAML).
- Multi-factor auth of our own: providers do MFA.
- Billing.
- Live presence and per-author undo (web 2.0 collaboration builds on this record).
- Implementation, which comes after the Dec 14 budget reset.

## Decision summary

| Question | Decision |
|---|---|
| Library vs hosted identity | **Spring Security OAuth2 Client** in the web server; no hosted identity service |
| Providers | Google (OIDC), GitHub (OAuth 2.0 plus its user API); more through configuration |
| Session | **Server-side session**, stored in Postgres (Spring Session JDBC); `__Host-` cookie, `HttpOnly`, `Secure`, `SameSite=Lax` |
| CSRF | Spring Security's CSRF token on every cookie-authenticated state change; bearer-token requests are exempt |
| WebSocket | the handshake is authenticated by the session cookie and an `Origin` allow-list; roles are checked on every op |
| API | **personal access tokens** (`Authorization: Bearer ubb_pat_…`), stored hashed, scoped, expiring |
| Account linking | only explicitly, while signed in; **never automatically by e-mail** |
| Self-hosted | `unbbayes.web.auth.mode=off` by default: today's behaviour |
| Secrets | OAuth client secrets in **Secret Manager**, put there by Rommel; read from the environment; never in the repo or handled by an agent |

## Design

```mermaid
flowchart LR
  B[Browser] -->|"/oauth2/authorization/{google,github}"| SS[Spring Security OAuth2 client]
  SS -->|OIDC / OAuth 2.0| IdP[(Google · GitHub)]
  SS --> U[UserService: find or create user + identity]
  U --> DB[(Postgres: users, identities, sessions, members, share links, tokens)]
  B -->|session cookie + CSRF| API[REST v1]
  B -->|cookie + Origin check| WS[WebSocket ops]
  Py[Python client] -->|Bearer ubb_pat_...| API
  API --> AZ[Authorizer: role on network]
  WS --> AZ
  AZ --> NS[NetworkService]
```

### 1. Providers and library

**Options compared**

| | Spring Security OAuth2 Client (in the server) | Hosted identity (Auth0, Clerk, Firebase Auth / Google Identity Platform) | Self-hosted IdP (Keycloak) |
|---|---|---|---|
| Cost | free | free tiers with caps; costs grow with monthly active users (unverified for 2026 prices) | free, but it's another service to run |
| Data processors | Google or GitHub only, and only at sign-in | plus the vendor, which holds the user list | none extra |
| Fit with the stack | Spring Boot already; a standard starter (`spring-boot-starter-oauth2-client`, `spring-boot-starter-security`) | an SDK in the client plus JWT checks in the server | a separate container: too heavy for one Cloud Run instance on the free tier |
| Self-hosted users | they register their own OAuth app, or leave login off | they'd need their own vendor account | they'd run Keycloak |
| Account linking, MFA | we write the linking (small); providers do MFA | built in | built in |
| Lock-in | none | high: the user ids are the vendor's | low |

**Decision: Spring Security OAuth2 Client.**
- It keeps the user list in our Postgres, with no extra data processor to name in the notice.
- It costs nothing, and self-hosters can use it.
- The parts a hosted service would add (MFA, account linking) are either done by Google and GitHub
  already or small.

**Revisit if** we need institutional SSO (SAML) or more than about 5 providers.

**Provider details**
- **Google:** OIDC (`openid email profile`). We take `sub`, `email` (only if `email_verified`) and
  `name`.
- **GitHub:** OAuth 2.0 (not OIDC for user sign-in). Scope `read:user user:email`, then
  `GET /user` and `GET /user/emails` (the primary, verified address). We take the numeric `id` as the
  subject; the `login` can change, so it isn't used as an id.
- **More providers:** each is a `spring.security.oauth2.client.registration.<name>` block plus a small
  mapping from the provider's claims to (subject, email, name). There is no code path per provider
  beyond that mapping.
- **Provider tokens** (access and refresh) are **not stored**. They're used once during the callback
  and discarded.
- **Secrets:**
  - the client IDs and secrets come from environment variables (`UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_ID`,
    `…_SECRET`, and the same for GitHub);
  - on Cloud Run they're mounted from **Secret Manager by Rommel**;
  - no agent creates, reads or rotates them;
  - the redirect URIs are `https://web.unbbayes.org/login/oauth2/code/{google,github}`.

### 2. Sessions, CSRF and WebSockets

- **Server-side sessions** (Spring Session JDBC on Neon), not JWTs in the browser.
  - A session can be revoked on the server (sign out, account deletion).
  - It survives a Cloud Run restart.
  - Nothing sensitive lives in browser storage.
- **Cookie:** `__Host-ubb_session`, with `Secure`, `HttpOnly`, `SameSite=Lax` and `Path=/`.
  - Idle timeout 14 days; absolute lifetime 90 days.
  - The session id rotates at sign-in (fixation protection).
- **CSRF:** Spring Security's `CookieCsrfTokenRepository` (readable `XSRF-TOKEN` cookie, echoed in an
  `X-XSRF-TOKEN` header by the client) on every cookie-authenticated `POST`/`PATCH`/`DELETE`.
  Requests that carry `Authorization: Bearer` and no session cookie are exempt: they can't be forged
  cross-site.
- **WebSocket** (`/ws/networks/*`):
  - the upgrade request is authenticated by the session cookie;
  - the `Origin` must be in `unbbayes.web.allowed-origins` (it's already set on the registration in
    `EditingConfig`), which blocks cross-site WebSocket hijacking;
  - the principal is attached to the WebSocket session, and **every op** is authorised against the
    caller's role on that network;
  - a revoked role or a signed-out session closes the socket with code 4401 or 4403.
  - **No tokens in WebSocket URLs.** Bearer-token clients use REST, not the WebSocket.
- **MCP over HTTP (`/mcp`)** keeps its admin bearer token. Personal tokens with an `mcp` scope come
  later (rollout item 6).

### 3. Data model (Flyway V3+)

```sql
users        (id uuid pk, display_name text, email text null, created_at, last_seen_at, deleted_at null)
identities   (provider text, subject text, user_id uuid fk, email_verified bool, created_at,
              primary key (provider, subject))
network      + owner_user_id uuid null fk users, + visibility text   -- 'guest' | 'private' | 'gallery'
network_members (network_id fk, user_id fk, role text check (role in ('viewer','editor')), added_by, added_at,
                 primary key (network_id, user_id))
share_links  (id uuid pk, network_id fk, token_hash bytea unique, role text check (role in ('viewer','editor')),
              created_by fk users, created_at, expires_at null, revoked_at null)
api_tokens   (id uuid pk, user_id fk, name text, token_hash bytea unique, scopes text[], created_at,
              last_used_at, expires_at, revoked_at null)
spring_session, spring_session_attributes   -- Spring Session's own schema
```

- **The owner** is `network.owner_user_id`; members add viewer or editor. A **share link**
  (`/n/{id}?s=<token>`, 256-bit random, stored as a SHA-256 hash) grants its role to anyone who opens
  it. Opening it while signed in adds the user as a member, so access survives the link being revoked.
- **Visibility:**
  - `guest`: no owner;
  - `private`: owner, members and link holders only;
  - `gallery`: public, read-only, copy to edit.

  Every network that isn't in the gallery is **private by default**: **knowing its id no longer grants
  access** once login is on (§5).
- **Account linking:** a signed-in user can add a second provider from the account page. Sign-in with a
  new identity **never** attaches to an existing account because the e-mail matches. That attack
  (claiming someone's account through an unverified address at a weaker provider) is the classic
  takeover.
- **Today's anonymous networks:**
  - when login turns on, they all become `guest` networks;
  - a signed-in user can **claim** a guest network by presenting its **owner token** (#1283), which
    the creating browser already holds;
  - the client offers "Keep the networks you made on this browser" right after the first sign-in;
  - networks that aren't claimed follow guest retention (§4) from the day login ships, which the data
    notice announces at least 14 days ahead.

### 4. Guests and signed-in users

**Guest limits.** Each is a setting, so it can be tuned; these are the proposed starting values for
the public instance. All of them are *in addition to* today's safety limits (#1263).

| | Guest | Signed in |
|---|---|---|
| Browse and open gallery models | yes (read-only; "Open a copy" to edit) | yes |
| Networks at a time | **3** per browser (owner-token holder) | **200** per user |
| Network size | **50 nodes**, compile cap **10⁶ cells** | 500 nodes (the desktop's practical size), compile cap 10⁷ cells (today's) |
| Kept for | **7 days after the last edit**, then soft-deleted; purged 7 days later (#1283's retention) | until the user deletes it or the account |
| Import | `.net`, `.dne`, XMLBIF up to **256 KB** | up to 1 MB (today's `body-bytes`) |
| Export, print | yes | yes |
| Sharing (links, members) | **no** | yes: viewer or editor links, members |
| Who can open it | **only the creating browser** (owner token required, §5) | owner, members, link holders |
| Creation rate | **3 per minute** | 10 per minute (today's) |
| Edit rate | **5 per second**, burst 20 | 20 per second, burst 50 (today's) |
| REST API tokens, Python, MCP | **no** | yes (scoped personal tokens) |
| Assistant / LLM features | **no** (provider keys and cost) | per the assistant's own rules |

When a guest hits a limit, the answer is **401 `login_required`** with a hint naming what sign-in
unlocks. It is never a silent failure.

**Signed-in users** get the full feature set:
- networks kept until deleted;
- sharing;
- import and export;
- API tokens;
- the Python client and MCP;
- the larger caps above.

### 5. Authorization rules (one `Authorizer`, used by REST, WebSocket and MCP)

| Action | Guest network | Private network | Gallery |
|---|---|---|---|
| read (open, query, export) | owner-token holder | owner, member, link holder | anyone |
| edit (ops) | owner-token holder | owner, editor | nobody (copy first) |
| rename, delete, restore | owner-token holder | owner | maintainers only (by deploy) |
| share (links, members) | — | owner | — |

- **Owner tokens become a read requirement for guest networks** when login is on: header
  `X-Owner-Token`, or a cookie set by the client.
- **With login off (self-hosted default), nothing changes:** ids grant access as they do today.
- **Errors:**
  - `401 unauthenticated`, for no or expired credentials;
  - `401 login_required`, for a guest limit;
  - `403 forbidden_role`, when signed in without the role;
  - **`404 unknown_network`** when the caller can't even read the network, so ids aren't confirmed.

### 6. Privacy (decisions 15/16)

- **Stored per user:**
  - provider and subject;
  - display name;
  - e-mail, only if verified, used for nothing but account recovery and notices;
  - created and last-seen times.
- **Not stored:** avatars, provider tokens, IP addresses on the user record. Request logs keep the
  client address for 30 days for abuse limits, the same as today.
- **Where:** Neon Postgres (AWS us-east-1) and Cloud Run (us-east4). The notice names both, and Google
  and GitHub for sign-in.
- **Retention:**
  - guest networks: 7 days after the last edit, then 7 days in soft delete;
  - signed-in users' networks: until deleted;
  - sessions: 90 days at most;
  - API tokens: at most 1 year;
  - deleted accounts: purged 7 days later.
- **Account deletion** (self-service, on the account page):
  - it signs out everywhere and revokes tokens and links;
  - it soft-deletes the user's owned networks; networks others are members of go with them, and the
    members are told on their next open;
  - everything is purged after 7 days;
  - a data export (JSON plus each network as `.net`) is offered before deletion.
- **Data notice:** `/privacy`, linked from the sign-in dialog and the footer.
  - It covers what we store, why, where, how long, and how to delete.
  - It says that guest networks are visible to anyone holding their token, and that the gallery is
    public.
  - Rommel approves the text; LGPD and GDPR applicability is his call (unverified legal analysis, not
    done here).
- **No analytics on signed-in identities.** Site analytics (decision 1) stay cookieless and aggregate.

### 7. Self-hosted, jar and Docker

- **`unbbayes.web.auth.mode`:**
  - **`off`** (the default): today's behaviour exactly. No login UI, no guest limits beyond #1263,
    ids grant access.
  - **`on`:** needs at least one provider's client id and secret in the environment. Startup **fails
    closed** if `on` has no provider configured.
- `compose.yaml` and the jar docs keep `off`. `deploy/cloudrun/service.yaml` sets `on`, with secrets
  referenced from Secret Manager.
- **The guest limits** in §4 are separate settings with the table's values as the defaults **only when
  `auth.mode=on`**. With login off, the #1263 limits apply as they do today.

### 8. Effect on REST v1 (#1329)

These changes are additive, so they fit #1329 §4 without a v2. #1329 is updated in the same review
round:
- **Authentication:** the session cookie, or `Authorization: Bearer ubb_pat_<43 base64url chars>`
  (256-bit).
  - Tokens are created and revoked on the account page.
  - Each token is shown once and stored as SHA-256.
  - Scopes are `read`, `write` and `mcp`; expiry is ≤ 1 year.
  - A token is a credential the user holds; agents never handle users' tokens.
- **`GET /api/v1/networks`:** for a signed-in caller it lists the gallery **plus the caller's own
  networks and those shared with them** (`?scope=gallery|mine|shared`). For a guest or an anonymous
  caller it lists the gallery only, as #1329 says now.
- **Idempotency `author`:**
  - a signed-in caller uses the stable user id, `user:<uuid>`;
  - a guest uses the constant `rest`, as #1329 has now;
  - the broadcast shows signed-in authors by display name, which collaborators expect.
- **New error codes:** `unauthenticated` (401), `login_required` (401) and `forbidden_role` (403), plus
  the `WWW-Authenticate: Bearer` header on 401.
- **The Python client** takes `UNBBAYES_TOKEN`. Notebooks use the gallery without a token, which fits
  the guest limits.

## Alternatives considered

- **A hosted identity service** (see the table in §1). Rejected: cost and lock-in, and one more data
  processor holding the user list.
- **JWT sessions in the browser.** Rejected: hard to revoke, and they put a bearer credential where XSS
  can reach it.
- **Linking accounts automatically by e-mail.** Rejected as a known account-takeover path.
- **Magic-link e-mail sign-in.** Deferred: it needs a mail sender and deliverability work, and Rommel
  asked for Google and GitHub.
- **Keeping "id = access" for private networks.** Rejected once login exists: ids leak through
  history, logs and screenshots.

## Risks

- **Lock-out at cut-over:** guest networks become readable only by their creating browser. The 14-day
  notice and the claim flow cover it; the data notice says so.
- **Provider policy changes**, such as GitHub e-mail visibility or Google consent screens. Mitigation:
  only `sub`/`id` is required. The e-mail is optional, and sign-in works without it.
- **Session store load on Neon:** the session table sees writes on each request. Use Spring Session's
  flush-on-save, and a last-access update at most once a minute.
- **OAuth app verification:** Google may require app verification for the consent screen in
  production (unverified for the basic `openid email profile` scopes). It's a step only Rommel can do.

## Rollout (web-1.2.0; filed issues in brackets)

1. **The security baseline:**
   - Spring Security;
   - `auth.mode` with `off` as the default, and the test that proves today's behaviour is unchanged;
   - the session (JDBC) and CSRF.

   **M**, `gate:tl`. It is not filed yet: it may go with #1347.
2. **[#1347] Users, identities, Google and GitHub sign-in**, the account page with linking, and sign-out.
   **M**, `gate:tl`.
3. **[#1349] The `Authorizer`:** roles, owner, members, share links, and WebSocket per-op checks. **L**,
   `gate:tl`.
4. **[#1348] Guest limits and the claim flow**, plus guest retention. **M**.
5. **[#1341] Privacy:**
   - `/privacy` (text approved by Rommel, `gate:rommel`);
   - account deletion with export;
   - the retention jobs.

   **M**.
6. **Personal access tokens** (`read`, `write`, `mcp`) and the REST v1 authentication section. **M**.
   Not filed yet. It comes after #1329's rollout item 1 (#1315).
7. **The Cloud Run config** (not filed yet): `auth.mode=on`, plus Secret Manager references. **S**. Rommel creates the
   OAuth apps and secrets, and deploys (`gate:rommel`).

## Open questions for Rommel

1. **Guest limits:** accept the starting values in §4: 3 networks, 50 nodes, 7 days, no sharing, no
   API.
2. **Cut-over:** guest networks become readable only by their creating browser, after 14 days' notice.
   OK?
3. **Who are "maintainers"** for the gallery, by account? Or does the gallery stay deploy-only?
4. **Legal:** whether the data notice must address LGPD and GDPR formally. That's his call; no legal
   advice is given here.
