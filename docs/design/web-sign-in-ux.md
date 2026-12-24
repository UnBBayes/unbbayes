# Web sign-in: the screens

**Status:** In review — **Issues:** #1347 (sign-in), #1348 (guests and limits), #1349 (my networks,
claiming), #1341 (privacy notice), #1352 (tokens page) — **Updated:** 2026-12-23

A UX spec by the Org · Product designer. The web login ADR ([web-login.md](web-login.md), #1346) decides
the mechanics: providers, sessions, guest limits, roles and the privacy rules. This page decides
**what people see**: where sign-in starts, the words, and every state. It uses the web editor's
shell and tokens ([web-editor-ux.md](web-editor-ux.md), "The look"). Where this page and the ADR
differ on behaviour, the ADR wins, and this page gets fixed.

## The user and the job

- **A first-time visitor** (a student from a tutorial link): wants to try a network now, without
  an account. Sign-in must never stand in the way of the first click.
- **A returning user:** wants their networks, on any browser.
- **A teacher or a team:** wants to share a network with roles.
- **A Python user:** wants an API token.
- **Everyone:** wants to know, in one sentence, what signing in stores. The answer is a name and a
  provider id; no e-mail, no password.

**Self-hosted with `auth.mode=off`:** none of this UI renders. No button, no banner, no account
menu. Today's editor exactly.

## 1. Where sign-in lives: the top bar

```
 Guest
 ┌──────────────────────────────────────────────────────────────────────────────────┐
 │ ◈ UnBBayes  Asia ▾  · saved   [⌘K Search]   ↶ ↷   ◐  ?  ⇪ Export  ⤴ Share  [ Sign in ] │
 └──────────────────────────────────────────────────────────────────────────────────┘
 Signed in
 │ …                                     ◐  ?  ⇪ Export  ⤴ Share  ( RC  Rommel ▾ )   │
```

- **Guest:** a `Sign in` button at the far right. It's a secondary button (outline, accent text),
  not the primary: the primary action on this page is the user's work.
- **Signed in:** an account chip with an initials circle (no avatar is stored, ADR §7) and the
  display name, truncated at 16 characters. A click opens the account menu (§6).
- **Share for a guest:** the button is there but opens the "Sign in to share" sheet (§4), so the
  feature is discoverable.
- **Keyboard:** the chip and the button are in the top bar's tab order. `Esc` closes the menu.

## 2. The sign-in dialog

```
 ┌────────────────────────────────────────────┐
 │  Sign in to UnBBayes                    ✕  │
 │                                            │
 │  Keep your networks on any browser, share  │
 │  them, and use the API.                    │
 │                                            │
 │  [ G  Continue with Google              ]  │
 │  [ ◯  Continue with GitHub              ]  │
 │                                            │
 │  We keep your name and an ID from the      │
 │  provider. No e-mail, no password.         │
 │  Privacy notice ↗                          │
 │                                            │
 │  Keep using as a guest                     │
 └────────────────────────────────────────────┘
```

- **A modal dialog**, 400 px wide, opened by `Sign in` or by a limit (§4). On a phone it's a full
  sheet.
- **Provider buttons:**
  - one per configured provider: Google, GitHub, then the others by name (environment variables come in no
    order);
  - each follows its provider's brand guidelines (logo, "Continue with …", neutral button);
  - each `POST`s to `/auth/login/{provider}` with CSRF (ADR §1).
  - A provider that isn't configured isn't shown.
- **The privacy line** is always visible, never behind a link. `Privacy notice` opens `/privacy`
  in a new tab. Until that page exists (#1341), it opens the privacy section of the user guide.
- **`Keep using as a guest`** closes the dialog and is a text button.
  - When a limit opened the dialog, it reads `Not now`.
- **Return:** after the provider, the user lands back on the same page (the same-origin return
  path, ADR §1), with a toast: `Signed in as {name}.`
- **States:**
  - **Waiting:** after a click, the clicked button shows a spinner and both are disabled.
  - **Provider error or cancel:** back on the page, with an inline error in the reopened dialog:
    `Sign-in with {Provider} didn't finish. Try again, or use another provider.`
  - **Server error:** `We couldn't sign you in right now. Your work here is safe; try again in a
    minute.`

## 3. Guests: the banner

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ ⓘ You're using UnBBayes as a guest. Networks you make here are kept for 7     │
 │   days after your last edit, in this browser only.   [Sign in to keep them] ✕ │
 └──────────────────────────────────────────────────────────────────────────────┘
```

- **Where:** the home page, always. The editor, on a guest-owned network, as a 32 px strip under
  the top bar.
- **Dismissing:** `✕` dismisses it for the browser session (session storage). It comes back on the
  next visit.
- **Colours:** the info style, a muted surface with the accent icon. It isn't the warning colour:
  nothing is wrong.
- **Count:** when the guest has networks, the home page adds `{n} of 3 networks used.`

## 4. When a guest hits a limit (`401 login_required`)

**One pattern for every limit that signing in lifts:** the sign-in dialog (§2), with a first line
that names the limit.

| Trigger | First line of the dialog |
|---|---|
| A 4th network | `Guests can keep 3 networks at a time. Sign in for up to 200, or delete one first.` |
| A 51st node | `Guest networks can have up to 50 nodes. Sign in to build up to 500.` |
| A compile over 10⁶ cells | `This network is too large for a guest to compile (its tables would have over a million cells). Sign in to compile networks up to ten times larger.` |
| An import over 256 KB | `Guests can import files up to 256 KB. Sign in to import up to 1 MB.` |
| Share | `Sign in to share this network with links and roles.` |
| API tokens, MCP, the Assistant | `Sign in to use {feature}.` |

- **The numbers are the server's** (#1348): the words above show the design's, and the editor fills in what
  `GET /api/account` says, for example 1000 nodes and 5 MB for an account today.
- **The work is never lost.** The action that failed is undone cleanly: the node isn't added, the
  file isn't imported. The user's network stays as it was.
- **The 4th network:** the dialog also has a secondary button, `Open my networks`, so the guest can
  delete one.

**Rates (`429 rate_limited`):** a toast, not a dialog, for guests and users alike:
`You're going a bit fast. Try again in {n} s.` The toast counts down. Edits are queued by the
editor where the protocol allows; otherwise the op is rejected and undone.

## 5. Right after the first sign-in: keep your networks (#1349)

```
 ┌────────────────────────────────────────────────┐
 │  Keep the networks you made here?              │
 │                                                │
 │  ☑ Asia                 edited 2 h ago         │
 │  ☑ Sprinkler            edited yesterday       │
 │  ☐ Untitled 3           edited 6 days ago      │
 │                                                │
 │  They move to your account and no longer       │
 │  expire after 7 days.                          │
 │                                                │
 │            [ Not now ]  [ Keep 2 networks ]    │
 └────────────────────────────────────────────────┘
```

- **Shown once** after a sign-in when the browser holds guest networks or owner tokens (ADR §3,
  "Claiming").
  - Every row is checked by default, except unnamed networks with fewer than 2 nodes.
  - The primary button counts the checked rows.
- **`Not now`:** the networks stay as guest networks. The home page shows a strip:
  `{n} networks from before you signed in. Keep them →`.
- **Result:**
  - a toast, `Kept 2 networks. They're in My networks.`;
  - on a partial failure: `Kept 1 of 2. "Sprinkler" couldn't be moved: {reason}. Try again`.
- **As built** (#1348): after a partial failure the dialog stays open with only the networks that didn't move. "Fewer than
  2 nodes" is taken from the number of edits. Someone who signed in from inside a guest network's editor and chose
  `Not now` reads there "This network is from before you signed in. Keep it to open it with your account." instead of §12's
  "You no longer have access to this network."; once kept, it opens. Of the networks from before accounts, those this
  browser still lists are offered (its last 30); for older ones there is the banner (§7).

## 6. The account menu and the home page

**The account menu** (the chip, §1):

```
 ┌───────────────────────────┐
 │ Rommel                    │
 │ Signed in with Google     │
 ├───────────────────────────┤
 │ My networks               │
 │ Shared with me            │
 │ Account and sign-in       │
 │ API tokens                │
 ├───────────────────────────┤
 │ Privacy notice ↗          │
 │ Sign out                  │
 └───────────────────────────┘
```

**The home page** gets three tabs, by caller:

| Tab | Guest | Signed in |
|---|---|---|
| `My networks` | `This browser's networks` (up to 3), with the guest banner | owned networks, newest edit first, with search |
| `Shared with me` | hidden | networks where the user is a member, with its role as a chip (`Viewer`, `Editor`) |
| `Gallery` | the gallery, or the examples until web-1.3.0 | same |

**Empty states:**
- **My networks, signed in:** `No networks yet.` with `[New network]`, `[Open a file]` and
  `[Browse the gallery]`.
- **Shared with me:** `Nothing shared with you yet. When someone shares a network, open its link
  and choose Join.`

## 7. Networks made before accounts (`legacy`, 90-day grace)

A banner on each legacy network, under the top bar:

```
 ⓘ This network was made before accounts. Anyone with its link can open and edit it until
   {date}. [Sign in to claim it]   (signed in: [Claim it] · [Save a copy to my account])
```

- **The info style** until the last 14 days. Then it uses the warning colour (`#C2410C` /
  `#FB923C`) and reads
  `This network stops being reachable by its link on {date}. Claim it or save a copy to keep it.`
- **Claim:** shown only to a caller who can claim (the owner-token holder, ADR §5). Everyone else
  sees `Save a copy to my account`.
- **Dates:** absolute, in the user's locale (`14 March 2027`), never "in 90 days".

## 8. Sharing (signed-in owners)

```
 ┌───────────────────────────────────────────────────┐
 │  Share "Asia"                                  ✕  │
 │                                                   │
 │  Links                                            │
 │   [ + New link   ( Can view ▾ ) ]                 │
 │   ┌ Copy this link now. You won't see it again. ┐ │
 │   │ [ https://web.unbbayes.org/n/…  ]    [Copy] │ │
 │   └─────────────────────────────────────────────┘ │
 │   Can view · made 24 Dec 2026, 14:05   [Revoke]   │
 │   Can edit · made 20 Dec 2026, 09:12   [Revoke]   │
 │   Lost a link? Revoke it and make a new one.      │
 │                                                   │
 │  People                                           │
 │   Rommel (you)                 Owner              │
 │   Ana                          Editor ▾  [Remove] │
 │                                                   │
 │  Anyone with a link can open the network without  │
 │  signing in. Revoking a link closes it for them   │
 │  at once. People who chose Join stay members.     │
 └───────────────────────────────────────────────────┘
```

- **A link is shown once,** because the server keeps only a fingerprint of it ([#1349](https://github.com/UnBBayes/unbbayes/issues/1349)). The new link stands above the list, with the focus on **Copy**, until the
  dialog closes or another link is made. Older rows have no **Copy**. They have the time, because two links may be made on one day, and `no end date`, `until {date}` or `ended on {date}`.
- **Copy:** the full link goes to the clipboard, with a toast: `Link copied. Anyone with it can
  {view/edit}.`
- **Opening someone else's link, signed in:** a strip, `{Owner} shared this network with you as
  {role}. [Join] to find it in Shared with me.` Membership happens only by that click (ADR §5).
- **Revoke and Remove:** each asks first with a confirm popover.
  `Revoke this link? Everyone using it loses access now.`
- **Opening a link, not signed in** (the link-grant cookie, ADR §5): the network opens without a
  sign-in step. A strip says `{Owner} shared this network. You can {view/edit} it without signing in.
  [Sign in] to keep it in Shared with me.` The strip has no `✕`, because it explains the access.
  Guest limits don't apply to the shared network: it is the owner's.
- **Roles don't expire in 1.2.0.** A member keeps their role until the owner removes them, and a link
  works until it is revoked or its optional expiry passes. Role expiry is open in the ADR and not in
  this release.
- **Viewers:** the editor is read-only. The tool rail is disabled, with the tooltip
  `You can view this network. Ask the owner for edit access.`

## 9. Account and sign-in page (`/account`)

Sections, top to bottom:

1. **Name:** the display name, editable, 1–40 characters, with `Save`.
2. **Sign-in methods:** each linked provider, with `Unlink`.
   - The last one can't be unlinked, and its button is disabled with a reason.
   - `Link {provider}` for the others (a CSRF `POST`, ADR §1).
   - The line above: `Link a second method. If you lose access to one, the other still signs you
     in; we can't recover accounts any other way.`
3. **Sessions:** what signing out ends and what it doesn't (the words are below), then the button
   `Sign out everywhere`.
4. **Your data:** `Download my data` (JSON plus each network as `.net`).
5. **Delete account,** at the bottom, as a danger button. It leads through three steps:
   - export (pre-ticked `Download my data first`);
   - transfer ownership of each shared network (a picker per network, or `Delete it`);
   - type your display name to confirm.

   The final line: `Your account is deleted now and purged in 7 days. This can't be undone.`

**The words of Sessions** (#3335). Signing out ends no linked sign-in method and no API token, so scripts
don't stop. Someone who presses the button because another person got in must know that, and must read it
first: the button ends this session too and leaves the page.

| | English | Português |
|---|---|---|
| First paragraph | `Sign out this browser and every other one that is signed in to your account.` | `Sair deste navegador e de todos os outros em que sua conta está aberta.` |
| Second paragraph | `If you think someone else got in, first check the sign-in methods above and unlink any you don't recognise: a linked method still works after signing out.` | `Se você acha que outra pessoa entrou, confira antes as formas de entrar acima e desvincule as que não reconhece: uma forma vinculada continua funcionando depois de sair.` |
| Right after it, in the same paragraph | `API tokens still work too: check your [API tokens] and revoke any you don't recognise.` | `Os tokens de API também continuam funcionando: confira seus [tokens de API] e revogue os que não reconhece.` |

The words in brackets are a link to `/account/tokens` (§10), in the same tab, without the brackets. The
sentence always shows, also for an account without tokens.

## 10. API tokens (`/account/tokens`, #1352)

- **The list:** name, scopes as chips, created date, last used (`never` or a date), expiry, and
  `Revoke`.
- **New token:** a name, scope checkboxes (`read`, `write`, `mcp` later), and an expiry: `30 days`,
  `90 days` or `1 year` (the default is 90 days).
- **Shown once:**

  ```
  Copy your token now. You won't see it again.
  [ ubb_pat_…  ] [Copy]
  In Python, set it as the environment variable UNBBAYES_TOKEN. Never paste it into a notebook file.
  ```

  In Portuguese, the last line is `No Python, defina-o como a variável de ambiente UNBBAYES_TOKEN. Nunca
  o cole em um arquivo de notebook.` The Python client reads that variable; it has no
  `unbbayes.login()` yet (#3335).

- **Empty state:** `No tokens. Create one to use UnBBayes from Python or scripts.`

## 11. Where the privacy notice is linked (#1341)

The notice is `/privacy`, and Rommel approves its text. It is linked from:

- **The sign-in dialog:** the always-visible line (§2). This is the main place, the moment before
  any data is stored.
- **The site footer,** on every page: `Privacy`, next to the licence and source links.
- **The account menu** (§6), and the top of `/account`.
- **The guest banner's** "kept for 7 days" sentence: a `Learn more` link to the notice's section on
  guests.

## 11a. The cookie banner (Rommel, 2026-12-14: keep one; Google Analytics may come later)

It is shown on the first visit, on every page, and comes back only when the choices change (a new
category is added). It is a bar fixed to the bottom of the page, not a modal: the page works behind
it.

**Today** (necessary cookies only: the session, guest, CSRF and link-grant cookies, and the host's
`GAESA` cookie, which Google's front end sets):

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ UnBBayes uses only the cookies it needs to work: to keep you signed in, keep │
 │ guest networks, and protect forms. No ads, no tracking.                      │
 │                                             [Privacy notice]   [ OK ]        │
 └──────────────────────────────────────────────────────────────────────────────┘
```

**When optional analytics are added** (a future release), the same bar becomes a consent choice:

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ UnBBayes uses cookies it needs to work. With your OK, it also uses analytics │
 │ cookies to see which pages people use. No ads.                               │
 │                     [Cookie settings]   [ Reject optional ]   [ Accept all ] │
 └──────────────────────────────────────────────────────────────────────────────┘
```

- **Equal weight.** `Reject optional` and `Accept all` are the same size and style. Closing the bar
  without a choice means rejected.
- **Nothing optional loads before consent.** The analytics script isn't requested until the user
  accepts. Rejecting sets no analytics cookie.
- **`Cookie settings`:** a dialog with one switch per category. `Necessary` is always on and
  disabled, with its cookies listed. `Analytics` is off by default.
- **Changing your mind:** a `Cookies` link in the footer, next to `Privacy`, reopens the settings
  at any time.
- **The choice is stored** in a necessary cookie, `__Host-ubb_consent` (the category list and a
  version), for 12 months, then the bar asks again. It has the `__Host-` prefix like the other
  cookies (`Secure`, `Path=/`, no `Domain`). It isn't `HttpOnly`, because the page's script reads it
  to decide whether to load analytics.
- **The notice** (§11) gains a cookie table: name, who sets it (UnBBayes or Google's front end), its
  purpose, its lifetime, and whether it's necessary.

**Before analytics ship:** the ADR (§7, "No analytics on identities. Site analytics stay cookieless
and aggregate") must change, and adding Google Analytics needs the legal check the ADR requires
before identity-linked analytics. GAESA's exact purpose and lifetime are unverified here. The
notice doesn't list it until the implementer has confirmed both from the host's documentation; until
then, the bar's wording ("the cookies it needs to work") covers it, and the notice names no cookie
it can't describe.

## 12. Session ends while editing (WebSocket 4401, 4403)

- **4401 for a user whose session ended** (signed out elsewhere, or expired):
  - a blocking strip, `You've been signed out. Sign in again to keep editing.`, with `[Sign in]`;
  - the canvas becomes read-only, and unsent edits are kept locally.
- **4401 for a guest without access** (the guest cookie was cleared, or it's another guest's
  network, ADR §2):
  - the strip reads `This network isn't available to this browser. Sign in, or open your networks.`,
    with `[Sign in]` and `[Open my networks]`;
  - the canvas is read-only. There are no unsent edits to keep: the browser never had access.
- **Unsent edits after signing back in.** The editor reloads the network and replays the kept edits
  with their client op ids (idempotent, ADR §2):
  - if the caller can still edit and the network moved on, an op is made only if every node it touches still looks as it
    did before the op. If somebody changed one of them since, the op is dropped, so that it never replaces their work
    (#3376). Ops the server already has are neither made nor listed;
  - if the role is now viewer, or the network is gone, every kept edit is dropped.

  When any edit is dropped, a toast reads
  `{n} changes made while you were signed out couldn't be applied.`, with `[Show]`, which lists them
  as plain lines ("Set Rain's table"). The list is cleared when the user closes it.
- **As built** (#3075): the first 4401 is followed by one more try, because a network anyone with the link
  may edit opens again without the account; a second 4401 in a row is final. Someone who
  was not signed in reads the guest's strip, also when a network open to anyone was claimed. Kept edits are stored per
  account (`GET /api/account` gives its `id`), so the next person on a shared computer neither sees nor
  makes them. Each is deleted 30 days after it was kept, when the web app next starts in that browser, whoever is signed
  in. The node panel is read-only too, and keeps what was typed in it. If the second try opens the network through a
  link that only lets people look, edits still waiting are kept for the account and the editor ends as signed out.
  Each kept edit is stored with how what it touches looked before and after it, and a row of edits to one node is
  compared step by step. A page left open without the account takes up none of them.
  When the access ends (4403) or the network is deleted, edits without an answer are listed as well:
  `{n} changes may not have been saved.`
- **4403** (role removed or link revoked):
  - the strip reads `You no longer have access to this network.`, with `[Go to My networks]`;
  - the canvas is read-only.

## Light and dark

- Every element uses the editor's tokens (`web-editor-ux.md`).
- **Provider buttons:** follow their brand rules in each theme. Google's dark button, and GitHub's
  mark in white on dark.
- **Banners:** info uses the card surface with the accent icon; warning uses the warning token;
  never the evidence green.

## Accessibility

- The dialogs are real modal dialogs: focus is trapped, `Esc` closes them, and focus returns to the
  opener.
- Provider buttons have text, not just logos.
- Banners are `role="status"`. The 4401 and 4403 strips are `role="alert"`.
- The countdown toast is announced once, not every second.
- The text on banners, chips and the warning colour has 4.5:1 contrast or more in both themes.

## Decisions (Rommel, 2026-12-14, verbatim on #1766)

1. **There is a cookie banner,** with room for consent to optional analytics (§11a): "do not add the
   no cookie then. We might even go to Google Analytics later if we can."
2. **The guest banner shows in the editor too,** not only on the home page, dismissible per session
   (§3): "ok to go with proposals".
3. **No display-name step at first sign-in:** the name is prefilled from the provider, editable on
   `/account` (§9): "ok to go with proposals".

## Done when

- Playwright runs cover:
  - a guest makes a network, hits the 4th-network limit and sees the §4 dialog;
  - signs in with a test provider, keeps 2 networks (§5), and finds them in My networks;
  - shares a link; the link opens for an anonymous browser; the owner revokes it, and the open
    socket gets the 4403 strip.
- `auth.mode=off` renders no sign-in UI. A test checks the top bar.
- Screenshots of §1–§10 in light and dark, in the release kit.
- The privacy link is reachable from each place in §11. A test checks the dialog's link.
- The cookie bar shows on a first visit, `OK` hides it, and it stays hidden on reload. The footer's
  `Cookies` link reopens it. A test checks that no request goes to an analytics host.
- Frontend evidence before going live (Rommel, 2026-12-14): the flows above run in a real browser,
  with a screenshot of each step, not only backend tests.
