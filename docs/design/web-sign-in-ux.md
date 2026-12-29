# Web sign-in: the screens

**Status:** In review — **Issues:** #1347 (sign-in), #1348 (guests and limits), #1349 (my networks,
claiming), #1341 (privacy notice), #1352 (tokens page), #3592 (too many editors), #3863 (terms of use), #3892 (minimum age), #3825 (handing networks over) — **Updated:** 2026-12-29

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
menu, no cookie bar and no new footer. Today's editor and start page exactly, with today's note about what the site counts and stores.

## 1. Where sign-in lives: the top bar

```
 Guest
 ┌────────────────────────────────────────────────────────────────────────────────────────────────┐
 │ ◈ UnBBayes  File ▾  Asia · saved  ↶ ↷  [⌘K Search]  Arrange ▾  Clear evidence  Export ▾  ◐ ?   │
 │                                                                       ⤴ Share   [ Sign in ]    │
 └────────────────────────────────────────────────────────────────────────────────────────────────┘
 Signed in
 │ …                                                                     ⤴ Share   ( RC  Rommel ▾ ) │
```

**The bar keeps everything it has today; only `Share` and `Sign in` (or the account chip) are new,** at its right end. It is one line; the drawing
breaks it to fit the page. Up to 1100 px, the editor's bar has the mark, the network's
name, `View only`, `Share` as an icon and `⋯` with every other command. From 600 px on, *Undo* and *Redo* stay in it too. From 1101 to
1280 px the whole bar is there, with `Share` and the account as icons.

- **The network's name** stays the field it is: a click or F2 renames it. For someone who may not rename it (a member, a link's
  holder, a network from before accounts without its key) it is plain text.
- **Guest:** a `Sign in` button at the far right. It's a secondary button (outline, accent text),
  not the primary: the primary action on this page is the user's work.
- **Signed in:** an account chip with an initials circle (no avatar is stored, ADR §7) and the
  display name, truncated at 16 characters. A click opens the account menu (§6).
- **Share for a guest:** the button is there but opens the "Sign in to share" sheet (§4), so the
  feature is discoverable. For someone who isn't the owner, see §8.
- **Keyboard:** the chip and the button are in the top bar's tab order. `Esc` closes the menu.

## 2. The sign-in dialog

```
 ┌────────────────────────────────────────────┐
 │  Sign in to UnBBayes                    ✕  │
 │                                            │
 │  Keep your networks on any browser, share  │
 │  them, and use the API.                    │
 │  To make an account, you must be at        │
 │  least 17.                                 │
 │                                            │
 │  [ G  Continue with Google              ]  │
 │  [ ◯  Continue with GitHub              ]  │
 │                                            │
 │  We keep your name and an ID from the      │
 │  provider. No e-mail, no password.         │
 │  Privacy notice ↗                          │
 │                                            │
 │  By signing in, you accept the             │
 │  Terms of use ↗.                           │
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
- **The age** is in normal text above the buttons (§11c).
- **The line about the terms of use** is below it (§11b).
- **`Keep using as a guest`** closes the dialog and is a text button.
  - When a limit opened the dialog, it reads `Not now`.
- **Return:** after the provider, the user lands back on the same page (the same-origin return
  path, ADR §1), with a toast: `Signed in as {name}.` If the window *Keep the networks you made here?* opens, it says so below
  its title instead (§5).
  - **From a gallery model** (`/open?gallery=<id>`, and from web 1.3.0 [the model's own page](web-gallery.md)), the way back is the same address, on the licence step ([#3375](https://github.com/UnBBayes/unbbayes/issues/3375)). Until that is
    built, the text before the click says `You'll come back to the start page. Open the model again there.`
- **States:**
  - **Waiting:** after a click, the clicked button shows a spinner and both are disabled.
  - **Provider error or cancel:** back on the page, with an inline error in the reopened dialog:
    `Sign-in with {Provider} didn't finish. Try again, or use another provider.`
  - **Server error:** `We couldn't sign you in right now. Your work here is safe; try again in a
    minute.`
  - **Too many sign-ins, or the page was open too long:** `Too many sign-ins were started from here. Wait a minute, then try again.` ·
    `This page had been open for too long. Try again now.`
  - **Signing in again** is asked before linking or unlinking a method (§9): `To change how you sign in, first sign in again. This keeps
    someone else from changing it if you left a browser open.`
  - **The server can't be reached:** the dialog stays, with `We couldn't reach the server. Check your connection and try again.` The same line
    is used for every action on this page that needs the server (keep, claim, share, join, delete); nothing is changed until it answers.

## 3. Guests: the banner

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ ⓘ You're using UnBBayes as a guest. Networks you make here are kept for 7     │
 │   days after your last edit, in this browser only.   [Sign in to keep them] ✕ │
 └──────────────────────────────────────────────────────────────────────────────┘
```

- **Where:** the home page, always. The editor, on a guest-owned network, as a strip under
  the top bar. The strip is at least 32 px high and grows with its text. There it has shorter words:
  `Guest: this network is deleted 7 days after your last edit. [Sign in to keep it] ✕`.
- **Dismissing:** `✕` dismisses it for the browser session (session storage). It comes back on the
  next visit.
- **Colours:** the info style, a muted surface with the accent icon. It isn't the warning colour:
  nothing is wrong.
- **Count:** when the guest has networks, the home page adds `{n} of 3 networks used.`
- **The line about the terms of use** ends the banner: on the home page on a line of its own, in the editor as the last sentence of the strip (§11b).
- **After the 7 days** the network stays in the guest's list for 7 more, as `Deleted on {date} · [Restore]`. Then it is gone.

### One strip at a time

Several strips can apply to one network. Only the first of these shows, because the editor has room for one:

1. Too many editors are open (below). It comes first because this page isn't connected, so nothing else can be answered yet.
2. This network is from before you signed in (§5). It comes before the next one because the server refuses such a network too, and *Keep it to open it* is the way out.
3. The access has ended (§12).
4. This network was made before accounts (§7).
5. It was given to you by somebody who deleted their account (§9), or somebody shared it with you (§8). Only one of the two can be true.
6. The guest strip (above).

The page of a gallery model has a strip of its own, and none of these ([the gallery and its models](web-gallery.md)).

The **cookie bar** (§11a) is at the bottom of the window. Toasts and the editor's status line stand above it, and dialogs lie over it. On a phone, 375 px wide:

```
 ┌───────────────────────────────┐
 │ ◈  Asia · saved          ⤴  ⋯ │
 ├───────────────────────────────┤
 │ ⓘ Guest: this network is      │
 │   deleted 7 days after your   │
 │   last edit.                  │
 │   [Sign in to keep it]      ✕ │
 ├───────────────────────────────┤
 │          (the canvas)         │
 │  ┌─────────────────────────┐  │
 │  │ Link copied.            │  │
 │  └─────────────────────────┘  │
 ├───────────────────────────────┤
 │ UnBBayes uses only the cookies│
 │ it needs to work…             │
 │ [Privacy notice]       [ OK ] │
 └───────────────────────────────┘
```

On a phone the dialogs of §2, §5 and §8 are full sheets that scroll, with their buttons at the end. In §8 `Revoke` and `Remove` stand under their row.

### Too many editors ([#3592](https://github.com/UnBBayes/unbbayes/issues/3592))

The server limits how many editors one person, and one internet address, can have open. The page that is refused says so and keeps trying:

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ ⓘ You have UnBBayes open in too many tabs or windows. Close one, and this     │
 │   one connects by itself.                                                    │
 └──────────────────────────────────────────────────────────────────────────────┘
```

| When | Words |
|---|---|
| One person, a guest | `You have UnBBayes open in too many tabs or windows. Close one, and this one connects by itself.` |
| One person, signed in | `You have UnBBayes open in too many tabs or windows, here or on another device. Close one, and this one connects by itself.` |
| Too many people behind one address | `Too many people are using UnBBayes from the same internet connection, such as a school's or a company's. This page connects by itself when there is room.` |
| Added to each, when edits are waiting | `Keep this page open: your latest changes are sent then.` |

- **It shows after the second refusal,** not the first: a tab that was just closed or reloaded can still count for a moment.
- **It stays between the tries,** without flickering, and goes when the page is connected.
- **No ✕ and no button.** Nothing on this page can help except closing another tab, and the page tries by itself.
- **The status line** says `Waiting for room` in place of `Connected`.
- **If the network was never loaded,** the canvas stays empty, without the hint for a new network: it would look as if the work were gone.
- **Style:** the info style and icon of the guest strip, since nothing is wrong. It appears later, so it is `role="status"` and is read once, not at each try. On a phone it grows with its text.

## 4. When a guest hits a limit (`401 login_required`)

**One pattern for every limit that signing in lifts:** the sign-in dialog (§2), with a first line
that names the limit.

| Trigger | First line of the dialog |
|---|---|
| A 4th network | `Guests can keep 3 networks at a time. Sign in for up to 200, or delete one first.` |
| A 51st node | `Guest networks can have up to 50 nodes. Sign in to build up to 1000.` |
| A compile over 10⁶ cells | `This network is too large for a guest to compile (its tables would have over a million cells). Sign in to compile networks up to ten times larger.` |
| An import over 256 KB | `Guests can import files up to 256 KB. Sign in to import up to 5 MB.` |
| Share | `Sign in to share this network with links and roles.` |
| API tokens, MCP, the Assistant | `Sign in to use {feature}.` |

- **The numbers are the server's** (#1348): the words above show today's, and the editor fills in what
  `GET /api/account` says.
- **The work is never lost.** The action that failed is undone cleanly: the node isn't added, the
  file isn't imported. The user's network stays as it was.
- **The 4th network:** the dialog also has a secondary button, `Open my networks`, so the guest can
  delete one. It adds `If they aren't yours, sign in instead.`, because on a shared computer the 3 networks can be somebody else's.

**When signing in doesn't help,** the sentence stands where the action failed, without the sign-in dialog:

| Trigger | Words |
|---|---|
| No room left for guests' networks | `There is no room for more guest networks right now. Sign in, or try again later.` (this one has `[Sign in]`) |
| The server is full, signed in | `This server has no room for more networks right now. Try again later.` |
| A 201st network | `You have 200 networks, the most an account can have. Delete one first.` |
| Too many nodes, signed in | `A network can have up to 1000 nodes here. UnBBayes for the desktop has no such limit.` |
| Too large to compile, signed in | `This network is too large to calculate here: its tables would have over {n} cells. UnBBayes for the desktop may manage it.` |
| A file over 5 MB | `Files can have up to 5 MB here.` |

A deleted network that can still be restored doesn't count. Nobody is told to delete networks that they can't delete.

**Rates (`429 rate_limited`):** a toast, not a dialog, for guests and users alike:
`You're going a bit fast. Try again in {n} s.` The toast counts down. Edits are queued by the
editor where the protocol allows; otherwise the op is rejected and undone. While edits wait for longer than 2 seconds ([#3339](https://github.com/UnBBayes/unbbayes/issues/3339)), *saved* in the top bar reads
`Saving…`. No toast: nothing is asked of the user.

## 5. Right after the first sign-in: keep your networks (#1349)

```
 ┌──────────────────────────────────────────────────────────┐
 │  Keep the networks you made here?                        │
 │                                                          │
 │  ☑ Asia                 open now                         │
 │  ☑ Sprinkler            edited yesterday                 │
 │  ☐ Untitled 3           edited 6 days ago                │
 │  ☐ Class example        open by link · edited 2 Dec 2026 │
 │                                                          │
 │  They move to your account, open wherever you sign in,   │
 │  and no longer expire.                                   │
 │                                                          │
 │  "Open by link" networks become private: their present   │
 │  link stops working for everyone else at once. You can   │
 │  share them again with a new link.                       │
 │                                                          │
 │  Guest networks you don't keep are deleted 7 days after  │
 │  their last edit. You can't open them while signed in.   │
 │                                                          │
 │  Only your account can open the networks you keep. On a  │
 │  shared computer, untick any that aren't yours.          │
 │                                                          │
 │                    [ Not now ]  [ Keep 2 networks ]      │
 └──────────────────────────────────────────────────────────┘
```

- **Shown once** after a sign-in when the browser holds guest networks or owner tokens (ADR §3,
  "Claiming").
  - Every guest network is checked by default, except unnamed networks with fewer than 2 nodes. The one that was open when the user signed in comes first, as `open now`.
  - **A network from before accounts** (§7) is marked `open by link` and is **not** checked, because keeping it closes the link that a class or a colleague may be using. The
    sentence about links shows only when there is such a row, and the one about 7 days only when there is a guest network.
  - **On a shared computer** another person's networks can be among them, and keeping them takes them away from that person. The last sentence says so, always, since the page can't know whether a computer is
    shared. All sentences belong to the dialog's description, so a screen reader reads them when it opens.
  - The primary button counts the checked rows. With none checked it says `Keep` and is off.
- **`Not now`:** the networks stay as guest networks. The home page shows a strip until none is left:
  `{n} networks from before you signed in. [Keep…]`. When there is a guest network among them, it adds `Guest networks are deleted 7 days after their last edit.` In the editor, such a network shows
  `This network is from before you signed in. Keep it to open it with your account.` with `[Keep…]`. If that fails, the strip stays, with the reason and `[Try again]`.
  Copies for homework have dates of their own, and other words in the dialog and the strip ([homework, section 3](web-homework.md#3-start-and-work-in-the-copy)).
- **Signing in from `Share`:** after `Keep`, the Share dialog of the open network opens.
- **Result:**
  - a toast, `Kept 2 networks. They're in My networks.`;
  - on a partial failure: `Kept 1 of 2. "Sprinkler" couldn't be moved: {reason}. Try again`.
- **As built** (#1348): after a partial failure the dialog stays open with only the networks that didn't move. "Fewer than
  2 nodes" is taken from the number of edits. Someone who signed in from inside a guest network's editor and chose
  `Not now` reads there "This network is from before you signed in. Keep it to open it with your account." instead of §12's
  "You no longer have access to this network."; once kept, it opens. Of the networks from before accounts, those this
  browser still lists are offered (its last 30); for older ones there is the banner (§7). Their rows have no date, since the
  server says only that they can be claimed. The way back to `Share` comes with the Share dialog itself (§8, #1349).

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

**The home page** keeps its two cards and the area for a dropped file above the tabs, for everybody and on every tab. What goes wrong with a file is said there too, as today.

```
 [ + New network ]   [ Open a file… ▾ ]      or drop a file anywhere on this page
 ─────────────────────────────────────────────────────────────────────────────────
  My networks (3)    Shared with me (1)    Gallery              [ Search my networks ]

  Asia                     edited 2 h ago                        [Share]  [Delete]
  Sprinkler                edited yesterday                      [Share]  [Delete]
  Lab model                made before accounts                    [Claim it]
  Untitled 3               deleted 2 h ago, gone on 31 Dec 2026           [Restore]

  Opened in this browser                                              [Clear list…]
  Class example            opened 3 Dec 2026, by link
 ─────────────────────────────────────────────────────────────────────────────────
  Privacy · Cookies · Terms of use · Licence · Source · User guide   UnBBayes web 1.2.0
```

| Tab | Guest | Signed in |
|---|---|---|
| `My networks` | `This browser's networks`: up to 3 guest networks, with the guest banner, and the person's own from before accounts | owned networks, newest edit first, and those from before accounts that can still be claimed. The search covers all of them, not only the rows shown; `Show more` adds 50 |
| `Shared with me` | hidden | networks where the user is a member, with the role as a chip (`Can view`, `Can edit`) and the owner's name. No `Delete` |
| `Gallery` | the examples until web-1.3.0, then [the gallery](web-gallery.md) | same |

- **Delete** asks first: `Delete "Asia"? You can restore it for 7 days.` For a shared network it adds `The people you shared it with can't open it any more.` The row then shows `Restore` until the date. The
  public copy has deleting turned off today, because without sign-in anybody could delete anything. It has to be on when sign-in goes live ([#1353](https://github.com/UnBBayes/unbbayes/issues/1353)): §4 tells guests to delete a network.
- **Loading:** three grey rows. **Failed:** `We couldn't load your networks.` with `[Try again]`; the cards above keep working.
- **Leaving a shared network** isn't in 1.2.0, because the server has no such call. `Shared with me` has room for it at the end of the row.

**The person's own networks from before accounts** are those whose key this browser holds. They stand under *My networks*, for guests too, marked `made before accounts`, with `[Claim it]`, or `[Sign in to claim it]` for a guest (§7). They don't count towards the 3. Only this
browser knows the key, so neither `Clear list…` nor the limit of 30 may remove them: without the entry, `Keep` no longer offers them, and they are deleted after the end date.

**Copies for homework** made without an account have a part of their own under *This browser's networks* ([homework, section 3](web-homework.md#find-the-copy-again-on-the-sites-start-page)). They don't count towards the 3.

**Opened in this browser** (under *My networks*, for guests and for signed-in people). It keeps today's list: the last 30 networks opened by a link that are neither the person's own, from before accounts or not, nor in *Shared with me*, newest first.

- **It is kept in this browser only,** and hidden when it is empty. A line says so in the tooltip of its heading: `Only this browser knows this list.`
- **`Clear list…`** asks `Clear this list? The networks stay. To open one again, you need its link.` with `[Clear]` and `[Cancel]`.
- **On a shared computer:** a private network that was opened while signed in belongs to that sign-in. It is taken off the list, with its name, when the sign-in ends: with `Sign out`, with
  `Sign out everywhere`, when the sign-in runs out, and when another account signs in. The page does this before it draws the list, so the next person never sees the name. Nothing is lost: signing out ends the access that the link gave, so the link has to be opened again anyway.
- **The person's own networks and those in *Shared with me*** come from the server while they are signed in. Today's list in the browser stores the name of every network that is opened, so these must not be
  written to it while signed in, or must go by the same rule.
- **A network that the person keeps, claims or joins** leaves the browser's list at once. Its entry was written earlier, as a guest or before accounts, so without this its name would be there after signing out.
- **What stays for the next person:** networks from before accounts that nobody has claimed, which anyone with the link can open, and private networks that a *guest* opened by link, whose access also stays in the browser. That is what `Clear list…` is for.
- **A network that no longer opens** leaves the list when it is tried, after its message (§12).

**Which tab is open:** `My networks`, or the one that the address names (`/#home-networks`, `/#home-shared`, `/#home-gallery`). A guest who has no networks yet finds `Gallery` open, so that the examples are the first thing a new visitor sees, as today.

**Empty states:**
- **My networks, signed in:** `No networks yet.` and `[Browse the gallery]`, under the two cards.
- **Shared with me:** `Nothing shared with you yet. When someone shares a network, open its link
  and choose Join.`

## 7. Networks made before accounts (`legacy`, 90-day grace)

A banner on each network from before accounts, under the top bar. What it says depends on who looks:

| Who | Words |
|---|---|
| Has its key in this browser, as a guest | `This network was made before accounts. Anyone with its link can open and edit it until {date}. [Sign in to claim it]` |
| Has its key, signed in | The same, with `[Claim it]` |
| Has only the link, as a guest | The same, with `[Sign in to save a copy]` |
| Has only the link, signed in | The same, with `[Save a copy to my account]` |
| The server has set no end date | Without *until {date}* |
| After the end date, with its key | `This network's link stopped working on {date}. Claim it by {date} to keep it.` with `[Claim it]` or `[Sign in to claim it]` |
| After the claim-by date, with its key | Only `This network's link stopped working on {date}.`, with the same button: until it is removed for good a claim can still work, but no date is sure |
| After the end date, without its key | The network doesn't open (§12) |

- **The info style** until the last 14 days. Then it uses the warning colour (`#C2410C` /
  `#FB923C`) and reads
  `This network stops being reachable by its link on {date}. Claim it or save a copy to keep it.`
- **`Claim it` asks first:** `Claim "Asia"? It becomes private, and its present link stops working for everyone else now. You can share it again with a new link.` with
  `[Claim it]` and `[Cancel]`. Afterwards a toast: `"Asia" is yours now. Only you can open it.` with `[Share]`.
- **`Save a copy to my account`** makes a new private network, opens it, and says `This is your copy, without the evidence. The original hasn't changed.`
- **A network made over the API or in another browser** is claimed over the API with its key. The guide says how; there is no screen for it.
- **Dates:** absolute, in the user's locale (`14 March 2027`), never "in 90 days".

## 8. Sharing

**The owner's dialog:**

```
 ┌──────────────────────────────────────────────────────────────┐
 │  Share "Asia"                                             ✕  │
 │                                                              │
 │  Anyone with a link can view or edit the network, as the     │
 │  link says, without signing in. They can also copy the       │
 │  network and pass the link on. Copies stay, even after you   │
 │  revoke the link or delete the network. People who can edit  │
 │  can also read its earlier versions.                         │
 │                                                              │
 │  Links                                                       │
 │   [ + New link ]  ( Can view ▾ )  ends ( Never ▾ )           │
 │   ┌ Copy this link now. You won't see it again. ───────────┐ │
 │   │ [ https://web.unbbayes.org/n/…              ]   [Copy] │ │
 │   └────────────────────────────────────────────────────────┘ │
 │   Can view · made 24 Dec 2026, 14:05 · no end date  [Revoke] │
 │   Can edit · made 20 Dec 2026, 09:12 · until 20 Jan 2027     │
 │                                                     [Revoke] │
 │   Lost a link? Revoke it and make a new one.                 │
 │                                                              │
 │  People                                                      │
 │   Rommel (you)                    Owner                      │
 │   Ana (GitHub) · joined 20 Dec 2026   Can edit ▾    [Remove] │
 └──────────────────────────────────────────────────────────────┘
```

**What a link allows, and copies** ([#3863](https://github.com/UnBBayes/unbbayes/issues/3863)): the paragraph stands above *Links*, so that it is read before a link is made. It is true for both roles:
someone with `Can view` can export the network and open a copy too. Its last sentence is about links and people alike ([#3885](https://github.com/UnBBayes/unbbayes/issues/3885)), so it stands here and not beside the choice of a link's role.
The paragraph shows on every server with sharing, also without terms of use (§11b), because it says how sharing works.

**Links**

- **A link is shown once,** because the server keeps only a fingerprint of it ([#1349](https://github.com/UnBBayes/unbbayes/issues/1349)). The new link stands above the list, with the focus on **Copy**, until the
  dialog closes or another link is made. Older rows have no **Copy**. They have the time, because two links may be made on one day.
- **Ends:** `Never`, `7 days`, `30 days`, `90 days` or `Pick a date…`. The row says `no end date` or `until {date}`, with the year. A link that has ended leaves the list.
- **`Lost a link?`** shows only when there is an older link.
- **Copy:** a toast, `Link copied. Anyone with it can {view/edit} the network.` If the browser refuses: `The browser didn't allow copying. Select the link and copy it yourself.`
- **The most a network can have:** `This network has 20 links, the most it can have. Revoke one first.`
- **Revoke** asks first: `Revoke this link? It stops working now, for everyone who opened it. People who joined stay under People: remove them there.`

**People**

- **A name can be changed by its owner,** so the sign-in provider stands beside it, and for two alike `Another person here has the same name.` A long name is cut, with the whole of it as its tooltip and its name for screen readers.
- **The role** is `Can view` or `Can edit`, the same words as on a link. Changing it counts at once.
- **Remove,** when a link of this network still works: `Remove Ana? Ana can come back with a link that still works. To keep Ana out, revoke the links Ana may have first.` with `[Remove]` and `[Cancel]`.
  When none works: `Remove Ana? Ana can't open this network any more.` When someone is changed to `Can view` and an edit link still works, a line stands under the row: `Ana can edit again with an edit link that still works. Revoke it first.`
- **Somebody who was removed and opens a link that works** can join again, and is listed with the new date. The login ADR has no list of blocked people, so revoking the links is the only way to keep somebody out, and the words say so.
- **The most a network can have** is 200 people. The person who joins reads `This network has 200 members, the most it can have. The link still opens it.`

**Who can't share**

| Who | What `Share` does |
|---|---|
| A guest, on their own network | The sign-in dialog (§4) |
| A member or a link's holder | The button is there, and opens one line: `Only the owner can share this network. Ask {Owner}.` The name is left out when the person isn't signed in |
| The holder of the key of a network from before accounts | `Claim this network first to share it.` with `[Claim it]` or `[Sign in to claim it]` |
| Anyone else on such a network | `Anyone with the address can open this network until {date}.` with `[Copy the address]`. Without *until {date}* when the server has set no end date |

**Opening a link that works**

- **Signed in:** a strip, `{Owner} ({Provider}) shared this network. You can {view/edit} it. [Join] to find it in Shared with me. {Owner} will see your name and that you sign in with {Provider}.` Someone who signs in with several providers reads all of them, `with Google and GitHub`, because the owner's list has them all. Membership happens only by
  that click (ADR §5). Then a toast: `Added to Shared with me.` The strip doesn't show to the owner or to a member.
- **Not signed in** (the link-grant cookie, ADR §5): the network opens without a sign-in step. `Someone shared this network with you. You can {view/edit} it without signing in. [Sign in] to add it to your account.` After signing in, the strip with `[Join]`
  shows. Nobody is told the owner's name without signing in.
- These strips have no `✕`, because they explain the access. Guest limits don't apply to a shared network: it is the owner's.
- **How long it lasts:** a browser keeps the access for 90 days; opening the link again renews it. A member keeps the role until the owner removes them. Roles with an end date are open in the ADR and not in this release.

**Opening a link that doesn't work:** a page of its own, without a canvas.

```
                     This link doesn't work

   It may have been revoked, or its end date has passed. Ask the
   person who sent it for a new one.

                    [ Go to the start page ]
```

- The words are the same for a wrong, a revoked and an ended link, because the server doesn't say which. There is no `Sign in` here: it wouldn't help.
- **Too many people at once** (the server allows 1,000 browsers for one link): `Too many people have this link open. Try again later, or ask for a new link.` with `[Try again]`.

**What someone with `Can view` can do**

| Works | Doesn't work |
|---|---|
| See the network, its beliefs with the owner's evidence, tables and descriptions | Change anything, evidence included, because evidence is part of the network that everybody sees |
| Search, zoom, *Beliefs* or *Compact*, the panels | Rename, add, move, arrange, paste, delete, undo |
| Analyses that change nothing, export and print | Share |

- **A chip `View only`** stands beside the network's name, in the tab order. Its text, also for screen readers: `You can view this network, not change it. To try evidence, open a copy.` with **`[Open a copy]`**. The tools stay
  visible with `aria-disabled` and the same reason, so the keyboard and a phone can reach it.
- **A click on a state** of a belief bar is the first thing a student tries. It opens the chip's text beside the node instead of doing nothing.
- **`Open a copy`** makes a network of the person's own, a guest network for a guest, and opens it: `This is your copy, without the evidence. The original hasn't changed.` An export leaves the evidence out, so the copy's numbers can differ from those on the screen before. The limits of §4 apply. It needs no new server call: it is today's export and import in one step.
- **Later:** letting viewers set evidence that only they see would need its own work on the server. It isn't in 1.2.0.

**When the role changes** while the network is open: a toast, `You can now edit this network.` or `You can now only view this network.` Edits that were not yet accepted are listed as in §12.

**Class mode** ([#3888](https://github.com/UnBBayes/unbbayes/issues/3888), web 1.3.0; the words are in the issue). A switch at the top of this dialog, `Everybody else only watches`, lets nobody but the owner edit. It only
takes away, and stays on until the owner switches it off.

- **The owner** has a chip `Others only watch` beside the network's name while it is on, with `[Switch off]`. *Find* has both commands. In the dialog, a screen reader says what the switch did; it is shown only where the text above it doesn't say the same. Up to 1760 px wide, the bar leaves out *UnBBayes*, the account's name and Find's shortcut while the chip is there, so that the network's name keeps its room. Below 1400 px the chip is only an eye, with its words as a tooltip.
- **Whoever could edit** gets the chip `View only` with a text of its own, a strip that says `You can only watch for now.`, and a toast each time it changes. Whoever may only view notices nothing.
- **Edits:** one that the server refused is listed (`1 change wasn't saved.`). Kept ones (§12) wait until editing is back.
- **With a window open,** the message that editing is off shows at once in the window, above its buttons, and `You can edit this network again.` waits until the window is closed. A window for soft evidence stays open with what was typed. *Apply* is off meanwhile.

## 9. Account and sign-in page (`/account`)

**Signed out, or when the sign-in ends here:** `Sign in to see your account.` or `You've been signed out. Sign in again to go on.`, with `[Sign in]`. The same on `/account/tokens`.

Sections, top to bottom:

1. **Name:** the display name, editable, 1–40 characters, with `Save`.
2. **Sign-in methods:** each linked provider, with `Unlink`.
   - The last one can't be unlinked, and its button is disabled with a reason.
   - `Link {provider}` for the others (a CSRF `POST`, ADR §1). Its outcomes: `You can now sign in with {Provider} too.` · `Linking {Provider} didn't finish. Nothing changed; you can try again.` ·
     `That {Provider} account already opens another UnBBayes account, so it wasn't linked.` · `Another {Provider} account is already linked. Unlink it first to use this one.`
   - The line above: `Link a second method. If you lose access to one, the other still signs you
     in; we can't recover accounts any other way.`
3. **Sessions:** what signing out ends and what it doesn't (the words are below), then the button
   `Sign out everywhere`.
4. **Your data:** `Download my data` (JSON plus each network as `.net`).
5. **Delete account,** at the bottom, as a danger button that opens a dialog. Its words are below.

**Web 1.4.0** adds `Download my data`, and *Delete account* hands shared networks over to somebody who can edit them (#3825): the changes to the words below, and the steps, are under
[Handing shared networks over](#handing-shared-networks-over-3825-web-140).

**The words of Delete account up to Web 1.3.0** (#3824, [approved on #1341](https://github.com/UnBBayes/unbbayes/issues/1341#issuecomment-8046371448)).
From top to bottom:

| When | English | Português |
|---|---|---|
| Heading on the page and title of the dialog | `Delete account` | `Excluir conta` |
| Button on the page, which opens the dialog | `Delete account…` | `Excluir conta…` |
| No networks | `This deletes your account.` | `Isto exclui sua conta.` |
| 1 network | `This deletes your account and 1 network.` | `Isto exclui sua conta e 1 rede.` |
| {n} networks | `This deletes your account and {n} networks.` | `Isto exclui sua conta e {n} redes.` |
| Always | `Share links and API tokens stop working now. This can't be undone.` | `Os links de compartilhamento e os tokens de API deixam de funcionar agora. Não é possível desfazer.` |
| Networks deleted before that could still be restored | `Networks you deleted before can't be restored any more.` | `As redes que você excluiu antes não podem mais ser restauradas.` |
| 1 is shared | `The people you shared this one with can't open it any more: {name}.` | `As pessoas com quem você compartilhou esta rede não conseguem mais abri-la: {nome}.` |
| More are shared | `The people you shared these with can't open them any more: {names}.` | `As pessoas com quem você compartilhou estas redes não conseguem mais abri-las: {nomes}.` |
| Any is shared | `If someone still needs one, ask them to export it first.` | `Se alguém ainda precisar de uma delas, peça que a exporte antes.` |
| Any network | `To keep a network, export it first.` `[Go to My networks]` | `Para guardar uma rede, exporte-a antes.` `[Ir para Minhas redes]` |
| Above the field | `To confirm, type your display name: {name}` | `Para confirmar, digite seu nome de exibição: {nome}` |
| Below the field, with networks | `Your name and the IDs from your sign-in providers are deleted now, and your networks after {d} days.` | `Seu nome e os IDs dos provedores com que você entra são excluídos agora, e suas redes, depois de {d} dias.` |
| Below the field, without | `Your name and the IDs from your sign-in providers are deleted now.` | `Seu nome e os IDs dos provedores com que você entra são excluídos agora.` |
| Buttons | `Delete account`, `Cancel` | `Excluir conta`, `Cancelar` |
| Afterwards, at the top of the start page until it is closed | `Your account was deleted. Your share links and API tokens no longer work.` | `Sua conta foi excluída. Seus links de compartilhamento e tokens de API não funcionam mais.` |

- **Shared** is a network that somebody has joined, or one with a share link that still works.
- **The shared networks are named,** because without a step to hand them over this is the only place where the person sees whose work goes too. `"Chest clinic", "Fire alarm"`: the first 5, then `and {m} more` / `e mais {m}`. The server gives the list, since asking for each network would be too many requests.
- **{d}** is `deleteRetentionDays`, which the page has already. With 1 it is `1 day` / `1 dia`; with 0 it is the sentence without networks, with `Your name, your networks and the IDs…` / `Seu nome, suas redes e os IDs…`.
- **{n}** leaves out networks that are deleted already. If there are any, they have the sentence of their own.

**How it behaves**

- **The danger button** is off until the name fits. Upper and lower case and spaces around it don't matter. The focus starts in the field, Esc cancels, and Enter does nothing while the name doesn't fit.
- **When the sign-in isn't recent,** the dialog that asks to sign in again talks about changing how you sign in. It needs this text here: `To delete your account, first sign in again. This keeps someone else from deleting it if you left a browser open.` / `Para excluir sua conta, entre de novo primeiro. Isso impede que outra pessoa a exclua se você deixou um navegador aberto.`
- **If it fails,** nothing is deleted, the dialog stays open, and it says `That didn't work. Try again in a minute.`, as elsewhere on the page.
- **This browser forgets** what it keeps for the account: the list of opened networks, as after *Sign out*, and the edits that weren't sent (`unbbayes.unsent.*`).
- **Another tab with one of these networks** says `This network was deleted.`, without *Restore*.
- **Another tab or browser with somebody else's network** must not say that signing in with the same account saves the edits, because that account is gone. The server says why it ends the connection, the edits aren't kept, and the strip has these words, with `[Sign in]`:

| When | English | Português |
|---|---|---|
| Always | `Your account was deleted, so you can't edit this network any more.` | `Sua conta foi excluída, então você não pode mais editar esta rede.` |
| Added, 1 edit not sent | `1 change wasn't saved.` | `1 alteração não foi salva.` |
| Added, {n} edits not sent | `{n} changes weren't saved.` | `{n} alterações não foram salvas.` |

If the network opens without an account as well, it does so, as after any sign-in that ends, and the edits are sent then.

**A tab that was offline while the account was deleted** (#3848) doesn't hear why the server ended its connection.

- **In the browser that deleted the account,** the tab says so all the same. Once the server has said that the account is deleted, the page
  notes the account's random id in the browser's storage (`unbbayes.deleted-account.*`), and then clears the account's kept edits. It stores
  nothing else about the account. If the server's answer is lost, nothing is noted: a wrong note would throw away a living account's edits.
    - **When a tab's sign-in turns out to have ended,** it looks for the note first. If its account is noted, it behaves as if the server had
      said that the account was deleted, with the words above, and keeps no edits.
    - **If the network had opened again without the account,** edits made since then aren't the account's. They are kept for the browser, as
      after any sign-in that ends (§12). If only such edits wait when the network closes too, the tab has the words of a sign-in that ended.
      If edits from the account wait as well, it says that the account was deleted, and counts only those as not saved.
    - **When a tab of a noted account is left or hidden,** it keeps nothing, and the browser asks before leaving.
    - **Each start of the page** also clears what is kept for a noted account. The note is deleted after 30 days, as kept edits are.
    - **Signed in again with a new account,** the tab connects with that one. If it has no access, the tab says
      `You no longer have access to this network.`, lists the edits and keeps none.
- **In another browser,** or with the browser's storage off, the words of a sign-in that ended stay (§12):
  `You've been signed out. {n} changes are kept in this browser for 30 days. Sign in with the same account to save them.` Nearly everybody who
  reads them has only been signed out. The server doesn't tell somebody who isn't signed in that an account was deleted. The edits stay in that browser until
  their 30 days are over, and nobody can make them; the user guide says so, under *Delete your account*.

### Handing shared networks over ([#3825](https://github.com/UnBBayes/unbbayes/issues/3825), Web 1.4.0)

Somebody who deletes the account decides what happens to each network that others can open: one of the people who can edit it becomes
its owner, or it is deleted for everybody. It all happens in the dialog of *Delete account*, in one step.

![The dialog Delete account: a list for each of two shared networks, one still without a choice](../assets/design/web-handover/light/01-choose.png#only-light)
![The dialog Delete account: a list for each of two shared networks, one still without a choice](../assets/design/web-handover/dark/01-choose.png#only-dark)

*While something is still to be chosen. With every choice made, the dialog says what will happen:*

![The same dialog with every choice made and the name typed](../assets/design/web-handover/light/02-ready.png#only-light)
![The same dialog with every choice made and the name typed](../assets/design/web-handover/dark/02-ready.png#only-dark)

**The dialog, from top to bottom.** Everything not in this table keeps the words and the place it has above.

| When | English | Português |
|---|---|---|
| **A. A shared network has somebody who can edit it:** heading | `The networks you shared` | `As redes que você compartilhou` |
| Below it | `Give each one to somebody who can edit it, or delete it for everybody. The person you choose isn't asked first.` | `Passe cada uma para alguém que possa editá-la ou exclua-a para todos. A pessoa escolhida não é consultada antes.` |
| One row for each: the name, and a list that starts with | `Choose…` | `Escolha…` |
| In the list, one entry for each person who can edit it | `Give to {name} ({Provider})` | `Passar para {nome} ({Provedor})` |
| Two entries would read the same | `Give to {name} ({Provider}), joined {date}` | `Passar para {nome} ({Provedor}), participa desde {data}` |
| Last in the list | `Delete for everybody` | `Excluir para todos` |
| Below the rows, while more than 5 have no choice | `[Delete the other {n} for everybody]` | `[Excluir as outras {n} para todos]` |
| **B. A shared network has nobody who can edit it:** a row like the others, after them, with the name first and, where the list would be | `Will be deleted for everybody` | `Será excluída para todos` |
| Once below the rows, 1 such network | `Nobody who joined {name} can edit it, so you can't give it to anybody. To change that, first give somebody "Can edit" under Share.` `[Go to My networks]` | `Ninguém que participa de {nome} pode editá-la, então você não pode passá-la para ninguém. Para mudar isso, dê antes "Pode editar" a alguém em Compartilhar.` `[Ir para Minhas redes]` |
| More | `Nobody who joined the last {n} networks can edit them, so you can't give them to anybody. To change that, first give somebody "Can edit" under Share.` `[Go to My networks]` | `Ninguém que participa das últimas {n} redes pode editá-las, então você não pode passá-las para ninguém. Para mudar isso, dê antes "Pode editar" a alguém em Compartilhar.` `[Ir para Minhas redes]` |
| **C. What will happen,** while something is to be chosen: 1 | `1 network still needs a choice.` | `Falta escolher o que fazer com 1 rede.` |
| {k} | `{k} networks still need a choice.` | `Falta escolher o que fazer com {k} redes.` |
| Then, as today | `This deletes your account and {n} networks.` | `Isto exclui sua conta e {n} redes.` |
| Added, 1 goes to somebody | `1 network goes to the person you chose.` | `1 rede passa para a pessoa que você escolheu.` |
| Added, {m} go to somebody | `{m} networks go to the people you chose.` | `{m} redes passam para as pessoas que você escolheu.` |
| Nothing goes to somebody | `Share links and API tokens stop working now. This can't be undone.` (as today) | `Os links de compartilhamento e os tokens de API deixam de funcionar agora. Não é possível desfazer.` |
| Something goes, something is deleted | `Your API tokens and the share links of the deleted networks stop working now. This can't be undone.` | `Seus tokens de API e os links de compartilhamento das redes excluídas deixam de funcionar agora. Não é possível desfazer.` |
| Everything goes to somebody | `Your API tokens stop working now. This can't be undone.` | `Seus tokens de API deixam de funcionar agora. Não é possível desfazer.` |
| **D. Any network,** shared or not | `To keep a copy of your networks, download your data first.` `[Download my data]` | `Para guardar uma cópia das suas redes, baixe seus dados antes.` `[Baixar meus dados]` |
| Below the field, when part A is there | `Your name and the IDs from your sign-in providers are deleted now, and the deleted networks after {d} days.` | `Seu nome e os IDs dos provedores com que você entra são excluídos agora, e as redes excluídas, depois de {d} dias.` |
| **Afterwards,** on the start page, 1 went to somebody | `Your account was deleted. 1 network went to the person you chose. Your API tokens and your other share links no longer work.` | `Sua conta foi excluída. 1 rede passou para a pessoa que você escolheu. Seus tokens de API e seus outros links de compartilhamento não funcionam mais.` |
| {m} went to somebody | `Your account was deleted. {m} networks went to the people you chose. Your API tokens and your other share links no longer work.` | `Sua conta foi excluída. {m} redes passaram para as pessoas que você escolheu. Seus tokens de API e seus outros links de compartilhamento não funcionam mais.` |

- **Four sentences go:** `The people you shared this one with can't open it any more…`, `The people you shared these with…`, `If someone still needs one, ask
  them to export it first.` and `To keep a network, export it first.` Parts A, B and D say it instead.
- **{n}** counts what is deleted: the networks that nobody shares, those of part B and those with `Delete for everybody`. With 0 the sentence is `This deletes your account.`
- **Below the field,** when every network goes to somebody, stands the sentence without networks. So it does with {d} = 0, and part C has said how many are deleted.
- **Every shared network has a row,** first those of part A, then those of part B, each group in the order of *My networks*. None is left out as *and {m} more*: the dialog scrolls. So nobody loses
  a network that the dialog didn't name. A network without a name is `Untitled` / `Sem título`. With part B alone the heading is the same, without the sentence below it.
- **Who is in a list:** everybody whose role is *Can edit*, also while *Everybody else only watches* (§8) is on. The role counts, not whether somebody can edit just now.
- **With several providers** an entry has all of them, `Ana (Google and GitHub)`, as in *Share*.
- **Running homework** is named between parts B and C, with the words of the homework design (#3892).
- **`Delete the other {n} for everybody`** sets the lists that still say `Choose…` and nothing else. Each can still be changed. It is there for a teacher with 30 networks, who would otherwise open 30 lists.

**How it behaves**

- **Nothing is chosen beforehand.** Giving a network away and deleting it for others can't be undone, so neither is a default. The danger button is off until every list has a
  choice and the name fits, and also while the file of `Download my data` is being made: deleting leaves the page, and the file would be lost.
- **Part C is one `role="status"` region.** It changes with each choice, and a screen reader reads the new sentence.
- **The lists are plain `select` elements,** each with the network's name as its label, so that the keyboard, a phone and a screen reader have what they know. The rows are a `fieldset` with the heading as its `legend`.
- **Where the focus starts:** in the first list; without part A in the field, as today. Enter in a list never deletes the account.
- **`Download my data`** does the same as the button on the page and leaves the dialog and its choices as they are. While the file is being made it is off, like the danger button.
- **`Go to My networks`** closes the dialog and leaves the page, as today.
- **The sign-in must be recent before the dialog opens,** not only when the account is deleted, so that nobody chooses everything and is then sent away to sign in. `Delete account…` shows the dialog that asks to
  sign in again. If the 10 minutes end while the dialog is open, it asks again. The choices are kept in this tab over the sign-in (`sessionStorage`),
  and the dialog opens with them; one that no longer fits is `Choose…` again. The name has to be typed again. They are forgotten when the dialog is closed.
- **At 480 px or less** each list stands below its network's name, over the full width.

![On a phone, in Portuguese, each list below its network's name](../assets/design/web-handover/light/03-phone.png#only-light){ width="320" }
![On a phone, in Portuguese, each list below its network's name](../assets/design/web-handover/dark/03-phone.png#only-dark){ width="320" }

**A missing choice never means delete.** The request has a choice only for a network with a list: the person, or *delete for everybody*. A row that says
*Will be deleted for everybody* is not a choice, and the request leaves it out. If a network has somebody who can edit it and the request has no choice for it, the server
changes nothing and answers `choice_missing`. That happens when somebody got *Can edit* while the dialog was open (in another tab, on another device, or with a link opened before), when a network was shared for the first time, and
with a page from before Web 1.4.0, which sends no choices. A page that old shows its sentence for a failure, and after a reload the new dialog.

**If the server refuses,** because a choice is missing or a network can't go to the person chosen, nothing at all happens: no network changes hands and the account stays. The dialog stays open with the name typed and the other choices. It
loads the people again, the list of that network says `Choose…` and has the focus, and the reason stands below it (`role="alert"`) until something else is chosen there:

| The server's answer | English | Português |
|---|---|---|
| `recipient_full`: the person has as many networks as an account can have | `{name} has no room for another network. Choose somebody else, or delete it.` | `{nome} não tem espaço para mais uma rede. Escolha outra pessoa ou exclua a rede.` |
| `choice_missing`: the network has somebody who can edit it, and nothing was chosen | `Somebody can edit this network now. Choose what happens to it.` | `Agora há alguém que pode editar esta rede. Escolha o que fazer com ela.` |
| `not_an_editor`: the person can't edit it any more, or their account is gone | `The person you chose can't edit this network any more. Choose again.` | `A pessoa que você escolheu não pode mais editar esta rede. Escolha de novo.` |

- **Several networks at once:** each has its reason, and the first has the focus.
- **Nobody can edit it now:** the row moves to part B, and its sentence below the rows is read out. The focus goes to the first list without a choice, else to the field for the name.
- **The dialog doesn't say beforehand who is full,** because how many networks somebody has is nobody else's business. It comes out only for the person chosen.
- **The limit is never passed.** Several networks given to one person at once count together.

![The reason below the list, after the server refused](../assets/design/web-handover/light/04-refused.png#only-light)
![The reason below the list, after the server refused](../assets/design/web-handover/dark/04-refused.png#only-dark)

**What stays with a network that is handed over**

| What | Then |
|---|---|
| Everybody who joined, with their roles | Stay. The new owner is no longer in the list of people but its owner |
| Share links | Go on working and belong to the new owner, who sees them in *Share* and can revoke them. Whoever opens one while signed in reads the new owner's name |
| *Everybody else only watches* (§8) | Stays as it was. The switch is the new owner's, so the new owner can edit |
| Its history, and what the person who left wrote in it | Stay, without the name |
| Homework given from it (#3892) | Ends, as with a deleted account. The copies stay with their owners |
| It is a student's homework copy | Its tie ends ([homework design, section 9](web-homework.md)): it leaves the teacher's list at once, with the name that the student typed. The new owner has an ordinary network, without the homework's strip |
| Networks deleted before | Can't be handed over or restored |

**What the new owner sees.** Nobody asks them first: they aren't there when the account goes, and until they answered the network would have no owner. They were let into this network and joined it themselves, and an owner can always delete it.

- **The network is in *My networks*,** no longer in *Shared with me*. Until its strip (below) is closed, it stands at the top and its line begins with the words of the table.
- **In the network, a strip** above the canvas with `[Share]` and `✕`. It is there the next time the network is opened, and at once for somebody who has it open. It replaces the toast about a changed role.
  Edits go on without a break. The `✕` ends both, on every device, so the server keeps that the network was given away until then.
- **The name of the person who left isn't said.** It is deleted together with the account.

| Where | English | Português |
|---|---|---|
| The strip | `This network is yours now. Its owner deleted their account and chose you. Everybody who could open it still can, and those who are signed in see your name.` `[Share]` | `Esta rede agora é sua. O dono dela excluiu a conta e escolheu você. Quem podia abri-la ainda pode, e quem entrou em uma conta vê seu nome.` `[Compartilhar]` |
| In *My networks*, before *edited…* | `Given to you` | `Passada para você` |

![The new owner's strip in the editor](../assets/design/web-handover/light/05-new-owner.png#only-light)
![The new owner's strip in the editor](../assets/design/web-handover/dark/05-new-owner.png#only-dark)

![My networks, with the network that was given at the top](../assets/design/web-handover/light/06-my-networks.png#only-light)
![My networks, with the network that was given at the top](../assets/design/web-handover/dark/06-my-networks.png#only-dark)

**What everybody else sees:** nothing changes in a network that was handed over. The editor may connect again without a word, and *Shared with me* names the new owner. A network that was deleted says `This network was deleted.`, as today.

**What the server has to bring besides the choices:** the date somebody joined, for two entries that read the same; the request for a recent sign-in before the dialog opens; and the mark that a network was given away, which the new owner's `✕` takes off.

**Not in this version:** giving a network away without deleting the account, and choosing one person for several networks in one go.

**Texts of the privacy notice that change with it.** They need Rommel's yes before they go live (`gate:rommel`):

| Where | English | Português |
|---|---|---|
| *Take away* | `Download my data, under Account and sign-in, saves everything in one file. You can also export each network from its Export menu.` | `Baixar meus dados, em Conta e formas de entrar, salva tudo em um arquivo. Você também pode exportar cada rede pelo menu Exportar.` |
| *Delete your account,* instead of `Your networks go too, also for the people you shared them with, and are removed for good after 7 days.` | `You can give a network you shared to somebody who can edit it. That person is then its owner, and everybody who has it can still open it, also with its share links. Your other networks go too, also for the people you shared them with, and are removed for good after 7 days.` | `Você pode passar uma rede que compartilhou para alguém que possa editá-la. Essa pessoa passa a ser a dona, e todos que têm a rede ainda podem abri-la, também pelos links de compartilhamento. As suas outras redes também são excluídas, inclusive para as pessoas com quem você as compartilhou, e são removidas de vez depois de 7 dias.` |
| *What stays,* its first sentence | `your edits in other people's networks, and in those you gave away, stay there, under a random number and without your name.` | `as suas edições em redes de outras pessoas, e nas que você passou adiante, ficam lá, com um número aleatório e sem o seu nome.` |

### The words of Sessions (#3335)

Signing out ends no linked sign-in method and no API token, so scripts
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

- **Revoke** asks first: `Revoke "Laptop"? Scripts that use it stop working now.` It is built without a question today.
- **Built with these words too:** at most 20 tokens that work, `Choose what the token can do.`, an ended token in the list as `Expired {date}: it no longer works`, and `The browser didn't allow copying. Select the token and copy it yourself.`
- **Empty state:** `No tokens. Create one to use UnBBayes from Python or scripts.`

## 11. Where the privacy notice is linked (#1341)

The notice is `/privacy`, and Rommel approves its text. It is linked from:

- **The sign-in dialog:** the always-visible line (§2). This is the main place, the moment before
  any data is stored.
- **The site footer,** on every page except the editor: `Privacy` and `Cookies`, next to the licence and source links and the version. The editor has no room for a footer; there the
  same links are in its Help menu (`?`), and the version stays in the status line. Choosing the language ([#2056](https://github.com/UnBBayes/unbbayes/issues/2056)) gets its place in both.
- **The account menu** (§6), and the top of `/account`.
- **The guest banner on the home page:** a `Learn more` link to the notice's section on
  guests, after its text. The short strip in the editor has none.

**What the notice says about a person:** the name, the provider's ID, and when the account was made and last used. The line in the sign-in dialog stays short.

**On a server run by someone else** with sign-in on, the operator sets the address of their own notice, because this one names who runs the public copy.

**As built ([#3558](https://github.com/UnBBayes/unbbayes/issues/3558)):** the address is `unbbayes.web.auth.privacy-notice`. The footer, its links in the Help menu and the cookie bar
show only with sign-in on and that address set. Without it the start page keeps today's note. The public copy sets it to `/privacy`, the page in the program ([#3830](https://github.com/UnBBayes/unbbayes/issues/3830)). The banner's `Learn more` opens the section on guests only there: another operator's notice opens at its start.

## 11a. The cookie banner (Rommel, 2026-12-14: keep one; Google Analytics may come later)

It is shown on the first visit, on every page, and comes back only when the choices change (a new
category is added). It is a bar fixed to the bottom of the page, not a modal: the page works behind
it.

**Today** (necessary cookies only: the session, guest, CSRF and link-grant cookies, and the host's
`GAESA` cookie, which Google's front end sets):

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ UnBBayes uses only the cookies it needs to work, for example to keep you     │
 │ signed in, to keep the networks you made or opened as a guest, and to        │
 │ protect forms. No ads. Page views are counted without cookies.               │
 │                                             [Privacy notice]   [ OK ]        │
 └──────────────────────────────────────────────────────────────────────────────┘
```

The start page's present note goes away. What it says is in the bar, and in the notice: GoatCounter's count, the host's cookie, and what this browser keeps. *Page views are counted…* is left out on a server that doesn't count them.

- **`OK`** closes the bar. It has no other way to close, and asks for nothing. This browser remembers it in its own storage (`unbbayes.cookie-bar`), not in a cookie.
- **For keyboards and screen readers:** a region named `Cookies`, first in the tab order. It doesn't take the focus by itself and never covers the element that has it: the page scrolls above it. After `OK` the focus goes to the top of the page, or back to the footer or the Help menu if the bar was opened from there. It isn't printed.

**When optional analytics are added** (a future release), the same bar becomes a consent choice:

```
 ┌──────────────────────────────────────────────────────────────────────────────┐
 │ UnBBayes uses cookies it needs to work. With your OK, it also uses analytics │
 │ cookies to see which pages people use. No ads.                               │
 │                     [Cookie settings]   [ Reject optional ]   [ Accept all ] │
 └──────────────────────────────────────────────────────────────────────────────┘
```

- **Equal weight.** `Reject optional` and `Accept all` are the same size and style. Until one of
  them is chosen, everything optional counts as rejected.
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

## 11b. Where the terms of use are linked ([#3863](https://github.com/UnBBayes/unbbayes/issues/3863))

The *Terms of use* are a short page of their own, apart from the privacy notice, and Rommel approves the text. The name is the same everywhere, also as the page's title. A short *Terms* could be
taken for the program's licence, which stands beside it. They are linked from:

- **The site footer,** after `Cookies`, and at the same place in the editor's Help menu (`?`). Guests need it there too: not all of them see the banner's line (below).
- **The sign-in dialog:** a line of its own below the privacy line, in the same muted style, whenever the dialog opens: `By signing in, you accept the Terms of use.` The name is the link.
  - There is no checkbox: signing in is the action, and the line stands beside its buttons.
  - It is apart from the privacy line, because people accept the terms, but the privacy notice only informs them.
- **The guest banner (§3):** `By using this site, you accept the Terms of use.` The name is the link. `✕` hides it with the banner, and nothing about it is stored on the server.
  Some guests don't see the line, and that is intended: a strip that takes the banner's place says something more urgent, and the link is one step away.

  | Case | Where the link is |
  |---|---|
  | A shared network, a network from before accounts, no room for another editor, or the access has ended: another strip is there | the Help menu |
  | The account's data can't be loaded, so the page doesn't know that this is a guest | the Help menu |
  | The account and tokens pages while signed out, and a share link that doesn't work: no guest banner | the footer |
  | The banner was closed in this tab | they have seen the line |

- **The start page of a homework,** which has no guest banner: a line above *Start*, only for somebody who isn't signed in ([homework, section 3](web-homework.md#3-start-and-work-in-the-copy)).

The link opens a new tab, in the editor's language. **It is there only if the server has terms with approved words.** Without them there is no link, no sentence and no empty space. On a server run by
someone else, the operator can give the address of their own terms, as with the notice. There is no link in the account menu, at the top of `/account` or in the cookie bar: the
footer is on those pages already.

## 11c. The minimum age ([#3892](https://github.com/UnBBayes/unbbayes/issues/3892))

**An account is for people of 17 and older** ([Rommel, 2026-12-28](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8169071346)). It was 16 before. Today only the privacy notice says an age, and nobody has to read that before signing in. So the age stands in three places:

| Where | English | Português |
|---|---|---|
| The sign-in dialog, above the buttons | To make an account, you must be at least 17. | Para criar uma conta, é preciso ter pelo menos 17 anos. |
| The terms of use, a new part *Your age* · *A sua idade* after *The site* | You must be at least 17 to make an account. If you are under 18, read these terms with a parent or guardian first. | Você precisa ter pelo menos 17 anos para criar uma conta. Se você tem menos de 18 anos, leia estes termos primeiro com a sua mãe, o seu pai ou outro responsável. |
| The privacy notice, *Age* · *Idade*, the whole part | You must be at least 17 to make an account. | Você precisa ter pelo menos 17 anos para criar uma conta. |

[Rommel approved these words](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8169283148) on 2026-12-28. The day from which they apply goes to him before they go live.

- **Everybody who isn't signed in sees it,** also somebody who has an account and is signed out, because the page can't tell the two apart. The sentence fits both: it says *To make an account*. When a signed-in person signs in again, links another way in or deletes the account, it isn't there.
- **It is a rule of web.unbbayes.org.** The dialog shows the line only with the site's own terms (`/terms`). Whoever runs their own server decides about ages in their own terms.
- **No box to tick, and no date of birth.** The server couldn't check either, and we would keep one more thing about everybody.
- **The user guide says it too,** in *Guests and accounts* · *Visitantes e contas*, with the same version of the site: *On web.unbbayes.org, you must be at least 17 to make an account.* · *Em web.unbbayes.org, é preciso ter pelo menos 17 anos para criar uma conta.*
- **Accounts that exist already stay** ([decided with the words](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8169283148)). We can't tell how old their owners are: an account has a name, an ID from Google or GitHub, and two times. The new words are about *making* an account, so they ask nothing of somebody who has one.
- **The notice's sentence about guests goes:** *Younger people can use the editor as guests.* · *Quem é mais novo pode usar o editor como visitante.* It reads like an invitation to people under the minimum age ([Rommel, 2026-12-28](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8169148245)). Who can use the editor stays the same.
- **Why 17, and what we think about Brazil's law on children online:** [our own assessment](../developer/web-young-people.md).
- **With homework (Web 1.4.0)** the sentences in the terms and the notice become *to make an account, and to give or do homework* · *para criar uma conta e para dar ou fazer tarefas*.

## 12. Session ends while editing (WebSocket 4401, 4403)

- **4401 for a user whose session ended** (signed out elsewhere, or expired):
  - a blocking strip, `You've been signed out. Sign in again to keep editing.`, with `[Sign in]`. With edits that weren't sent:
    `You've been signed out. {n} changes are kept in this browser for 30 days. Sign in with the same account to save them.`;
  - the canvas becomes read-only, and unsent edits are kept locally.
- **4401 for a guest without access** (the guest cookie was cleared, or it's another guest's
  network, ADR §2):
  - the strip reads `This network isn't available to this browser. Sign in, or open your networks.`,
    with `[Sign in]` and `[Open my networks]`;
  - the canvas is read-only. There are no unsent edits to keep: the browser never had access.
- **Unsent edits after signing back in.** The editor reloads the network and replays the kept edits
  with their client op ids (idempotent, ADR §2):
  - **an edit is made only if what it touches still looks as it did before the edit** ([#3376](https://github.com/UnBBayes/unbbayes/issues/3376)). If somebody changed it since, the edit isn't made. Edits whose node or
    state is gone aren't made either. Several kept edits to one node still go through, each compared with the one before.
    An edit the server already has is neither made again nor listed: the editor asks the server for them first, by their ids
    ([#3809](https://github.com/UnBBayes/unbbayes/issues/3809));
  - if the role is now viewer, or the network is gone, every kept edit is dropped.

  When any edit is dropped, a toast reads
  `{n} changes kept in this browser couldn't be made.`, with `[Show]`, which lists them
  as plain lines, with the reason: `Set Rain's table (someone changed it since)` · `Set Rain's table (Rain was deleted)`. The list is cleared when the user closes it.
- **Kept edits aren't made through a link:** while the network is open without the account, they wait.
- **Edits are also kept when the page is left** (#3809), and also without an account. Then they are kept for the browser, and made
  when it opens the network again and may edit it, also after signing in.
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
- **An address the person never had access to,** or that doesn't exist: a page without a canvas, `You don't have access to this network, or it doesn't exist.` with `[Go to My networks]`, and for a guest `[Sign in]`.
- **The network was deleted,** while it is open or before: `This network was deleted.` Its owner gets `[Restore]` for 7 days; everybody else gets `[Go to My networks]`, also when the owner deleted the account.

## 13. The words in Portuguese

For everything on this page that isn't built yet. What is built has its words in `messages.ts` and `tokenMessages.ts` (`web/client/src/account/`), which this page follows. Counts use plural forms (*1 rede, 2 redes*).

| English | Português |
|---|---|
| **Top bar and limits (§1, §4)** |  |
| Share | Compartilhar |
| Sign in to share this network with links and roles. | Entre para compartilhar esta rede com links e papéis. |
| Sign in to use {feature}. | Entre para usar {recurso}. |
| Saving… | Salvando… |
| If they aren't yours, sign in instead. | Se elas não são suas, prefira entrar na sua conta. |
| You have UnBBayes open in too many tabs or windows. Close one, and this one connects by itself. | Você está com o UnBBayes aberto em abas ou janelas demais. Feche uma, e esta se conecta sozinha. |
| You have UnBBayes open in too many tabs or windows, here or on another device. Close one, and this one connects by itself. | Você está com o UnBBayes aberto em abas ou janelas demais, aqui ou em outro aparelho. Feche uma, e esta se conecta sozinha. |
| Too many people are using UnBBayes from the same internet connection, such as a school's or a company's. This page connects by itself when there is room. | Há pessoas demais usando o UnBBayes pela mesma conexão de internet, como a de uma escola ou empresa. Esta página se conecta sozinha quando houver lugar. |
| Keep this page open: your latest changes are sent then. | Deixe esta página aberta: suas últimas alterações serão enviadas nesse momento. |
| Waiting for room | Aguardando lugar |
| There is no room for more guest networks right now. Sign in, or try again later. | Não há espaço para mais redes de visitantes agora. Entre ou tente de novo mais tarde. |
| This server has no room for more networks right now. Try again later. | Este servidor não tem espaço para mais redes agora. Tente de novo mais tarde. |
| You have 200 networks, the most an account can have. Delete one first. | Você tem 200 redes, o máximo de uma conta. Exclua uma antes. |
| A network can have up to 1000 nodes here. UnBBayes for the desktop has no such limit. | Aqui uma rede pode ter até 1000 nós. O UnBBayes para desktop não tem esse limite. |
| This network is too large to calculate here: its tables would have over {n} cells. UnBBayes for the desktop may manage it. | Esta rede é grande demais para calcular aqui: suas tabelas teriam mais de {n} células. O UnBBayes para desktop talvez consiga. |
| Files can have up to 5 MB here. | Aqui os arquivos podem ter até 5 MB. |
| We couldn't reach the server. Check your connection and try again. | Não foi possível falar com o servidor. Verifique sua conexão e tente de novo. |
| You'll come back to the start page. Open the model again there. | Você vai voltar à página inicial. Abra o modelo de novo por lá. |
| **Guests and keeping networks (§3, §5)** |  |
| Guest: this network is deleted 7 days after your last edit. · Sign in to keep it | Visitante: esta rede é excluída 7 dias depois da sua última edição. · Entrar para mantê-la |
| Deleted on {date} · Restore | Excluída em {data} · Restaurar |
| open now · edited {when} · open by link | aberta agora · editada {quando} · aberta por link |
| "Open by link" networks become private: their present link stops working for everyone else at once. You can share them again with a new link. | As redes "abertas por link" passam a ser privadas: o link atual deixa de funcionar para todos os outros na hora. Você pode compartilhá-las de novo com um link novo. |
| Guest networks you don't keep are deleted 7 days after their last edit. You can't open them while signed in. | As redes de visitante que você não mantiver são excluídas 7 dias depois da última edição. Você não consegue abri-las com a conta aberta. |
| Only your account can open the networks you keep. On a shared computer, untick any that aren't yours. | Só a sua conta poderá abrir as redes que você mantiver. Em um computador compartilhado, desmarque as que não são suas. |
| Guest networks are deleted 7 days after their last edit. (after *{n} networks from before you signed in.*) | As redes de visitante são excluídas 7 dias depois da última edição. |
| **Home page (§6)** |  |
| My networks · Shared with me · Gallery | Minhas redes · Compartilhadas comigo · Galeria |
| made before accounts | de antes das contas |
| Search my networks · Show more | Buscar nas minhas redes · Mostrar mais |
| Delete "{name}"? You can restore it for 7 days. · The people you shared it with can't open it any more. | Excluir "{nome}"? Você pode restaurá-la por 7 dias. · As pessoas com quem você a compartilhou não conseguem mais abri-la. |
| deleted {when}, gone on {date} | excluída {quando}, some em {data} |
| We couldn't load your networks. | Não foi possível carregar suas redes. |
| Opened in this browser · opened {date}, by link · Only this browser knows this list. | Abertas neste navegador · aberta em {data}, por link · Só este navegador conhece esta lista. |
| Clear list… · Clear this list? The networks stay. To open one again, you need its link. · Clear | Limpar lista… · Limpar esta lista? As redes continuam existindo. Para abrir uma de novo, você precisa do link dela. · Limpar |
| No networks yet. · Browse the gallery | Nenhuma rede ainda. · Ver a galeria |
| Nothing shared with you yet. When someone shares a network, open its link and choose Join. | Nada foi compartilhado com você ainda. Quando alguém compartilhar uma rede, abra o link e escolha Participar. |
| Privacy · Cookies · Terms of use · Licence · Source | Privacidade · Cookies · Termos de uso · Licença · Código-fonte |
| **Networks from before accounts (§7)** |  |
| This network was made before accounts. Anyone with its link can open and edit it until {date}. | Esta rede é de antes das contas. Quem tiver o link pode abri-la e editá-la até {data}. |
| This network stops being reachable by its link on {date}. Claim it or save a copy to keep it. | O link desta rede deixa de funcionar em {data}. Reivindique-a ou salve uma cópia para não perdê-la. |
| Sign in to claim it · Claim it · Sign in to save a copy · Save a copy to my account | Entrar para reivindicá-la · Reivindicar · Entrar para salvar uma cópia · Salvar uma cópia na minha conta |
| This network's link stopped working on {date}. Claim it by {date} to keep it. | O link desta rede deixou de funcionar em {data}. Reivindique-a até {data} para não perdê-la. |
| Claim "{name}"? It becomes private, and its present link stops working for everyone else now. You can share it again with a new link. | Reivindicar "{nome}"? Ela passa a ser privada, e o link atual deixa de funcionar agora para todos os outros. Você pode compartilhá-la de novo com um link novo. |
| "{name}" is yours now. Only you can open it. | "{nome}" agora é sua. Só você pode abri-la. |
| This is your copy, without the evidence. The original hasn't changed. | Esta é a sua cópia, sem as evidências. A original não mudou. |
| **Sharing (§8)** |  |
| Share "{name}" · Links · People | Compartilhar "{nome}" · Links · Pessoas |
| New link · Can view · Can edit | Novo link · Pode ver · Pode editar |
| ends: Never · 7 days · 30 days · 90 days · Pick a date… | termina: Nunca · 7 dias · 30 dias · 90 dias · Escolher uma data… |
| Copy this link now. You won't see it again. | Copie este link agora. Você não o verá de novo. |
| made {date}, {time} · no end date · until {date} | criado em {data}, {hora} · sem data de fim · até {data} |
| Lost a link? Revoke it and make a new one. | Perdeu um link? Revogue-o e crie outro. |
| Link copied. Anyone with it can view/edit the network. | Link copiado. Quem o tiver pode ver/editar a rede. |
| The browser didn't allow copying. Select the link and copy it yourself. | O navegador não permitiu copiar. Selecione o link e copie você mesmo. |
| This network has 20 links, the most it can have. Revoke one first. | Esta rede tem 20 links, o máximo possível. Revogue um antes. |
| Revoke this link? It stops working now, for everyone who opened it. People who joined stay under People: remove them there. | Revogar este link? Ele deixa de funcionar agora, para todos que o abriram. Quem escolheu Participar continua em Pessoas: remova por lá. |
| Owner · joined {date} · Remove | Dono da rede · participa desde {data} · Remover |
| Another person here has the same name. | Outra pessoa aqui tem o mesmo nome. |
| Remove {name}? {name} can come back with a link that still works. To keep {name} out, revoke the links {name} may have first. | Remover {nome}? {nome} pode voltar com um link que ainda funciona. Para impedir isso, revogue antes os links que {nome} possa ter. |
| {name} can edit again with an edit link that still works. Revoke it first. | {nome} pode voltar a editar com um link de edição que ainda funciona. Revogue-o antes. |
| Remove {name}? {name} can't open this network any more. | Remover {nome}? {nome} não vai mais conseguir abrir esta rede. |
| This network has 200 members, the most it can have. The link still opens it. | Esta rede tem 200 participantes, o máximo possível. O link continua abrindo a rede. |
| Anyone with a link can view or edit the network, as the link says, without signing in. They can also copy the network and pass the link on. Copies stay, even after you revoke the link or delete the network. People who can edit can also read its earlier versions. | Quem tiver um link pode ver ou editar a rede, conforme o link, sem entrar em uma conta. Também pode copiar a rede e repassar o link. As cópias continuam existindo, mesmo depois que você revoga o link ou exclui a rede. Quem pode editar também pode ler as versões anteriores. |
| Only the owner can share this network. Ask {Owner}. | Só o dono da rede pode compartilhá-la. Fale com {Dono}. |
| Claim this network first to share it. | Reivindique esta rede antes de compartilhá-la. |
| Anyone with the address can open this network until {date}. · Copy the address | Quem tiver o endereço pode abrir esta rede até {data}. · Copiar o endereço |
| {Owner} ({Provider}) shared this network. You can view/edit it. · Join · to find it in Shared with me. {Owner} will see your name and that you sign in with {Provider}. | {Dono} ({Provedor}) compartilhou esta rede. Você pode vê-la/editá-la. · Participar · para encontrá-la em Compartilhadas comigo. {Dono} vai ver seu nome e que você entra com {Provedor}. |
| Added to Shared with me. | Adicionada a Compartilhadas comigo. |
| Someone shared this network with you. You can view/edit it without signing in. · Sign in · to add it to your account. | Alguém compartilhou esta rede com você. Você pode vê-la/editá-la sem entrar em uma conta. · Entrar · para adicioná-la à sua conta. |
| This link doesn't work · It may have been revoked, or its end date has passed. Ask the person who sent it for a new one. · Go to the start page | Este link não funciona · Ele pode ter sido revogado, ou a data de fim já passou. Peça um novo a quem o enviou. · Ir para a página inicial |
| Too many people have this link open. Try again later, or ask for a new link. | Há pessoas demais com este link aberto. Tente de novo mais tarde ou peça um link novo. |
| View only · You can view this network, not change it. To try evidence, open a copy. · Open a copy | Só leitura · Você pode ver esta rede, mas não mudá-la. Para testar evidências, abra uma cópia. · Abrir uma cópia |
| You can now edit this network. · You can now only view this network. | Agora você pode editar esta rede. · Agora você só pode ver esta rede. |
| Everybody else only watches · Others only watch · You can only watch for now. (#3888) | Os outros só assistem · Os outros só assistem · Por enquanto você só pode assistir. |
| **Account and tokens (§9, §10)** |  |
| Your data · Download my data · Delete account | Seus dados · Baixar meus dados · Excluir conta |
| Revoke "{name}"? Scripts that use it stop working now. | Revogar "{nome}"? Os scripts que o usam param de funcionar agora. |
| **Terms of use (§11b)** |  |
| By signing in, you accept the Terms of use. | Ao entrar, você aceita os Termos de uso. |
| By using this site, you accept the Terms of use. | Ao usar este site, você aceita os Termos de uso. |
| **The minimum age (§11c)** |  |
| To make an account, you must be at least 17. | Para criar uma conta, é preciso ter pelo menos 17 anos. |
| **Cookies (§11a)** |  |
| UnBBayes uses only the cookies it needs to work, for example to keep you signed in, to keep the networks you made or opened as a guest, and to protect forms. No ads. Page views are counted without cookies. | O UnBBayes usa só os cookies de que precisa para funcionar, por exemplo para manter sua conta aberta, guardar as redes que você criou ou abriu como visitante e proteger formulários. Sem anúncios. As visitas às páginas são contadas sem cookies. |
| Learn more | Saiba mais |
| **When a session or the access ends (§12)** |  |
| You've been signed out. {n} changes are kept in this browser for 30 days. Sign in with the same account to save them. | Sua sessão terminou. {n} alterações ficam guardadas neste navegador por 30 dias. Entre com a mesma conta para salvá-las. |
| (someone changed it since) · ({node} was deleted) | (alguém a mudou depois) · ({nó} foi excluído) |
| You don't have access to this network, or it doesn't exist. | Você não tem acesso a esta rede, ou ela não existe. |
| This network was deleted. · Restore | Esta rede foi excluída. · Restaurar |

## 14. Where the planned functions go

The [design review](https://github.com/UnBBayes/unbbayes/issues/1353#issuecomment-8027415123) of 24 December 2026 compared this page with 82 functions of today and of the plan. Those that aren't in web 1.2.0:

| Function | Release | Place |
|---|---|---|
| Open a gallery model read-only, then a copy ([#1339](https://github.com/UnBBayes/unbbayes/issues/1339), [#1303](https://github.com/UnBBayes/unbbayes/issues/1303)) | web-1.3.0 | Tab *Gallery*, and a page for each model: [the gallery and its models](web-gallery.md) |
| Publish to the gallery and take back ([#1363](https://github.com/UnBBayes/unbbayes/issues/1363), [#1364](https://github.com/UnBBayes/unbbayes/issues/1364)) | web-1.3.0 | An entry in `File`, only for maintainers, with a form of its own and a fresh sign-in (§2) |
| Roles of maintainers, and the log ([#1361](https://github.com/UnBBayes/unbbayes/issues/1361), [#1362](https://github.com/UnBBayes/unbbayes/issues/1362)) | web-1.3.0 | A page for the operator; not on these screens |
| A fixed link for every example ([#1492](https://github.com/UnBBayes/unbbayes/issues/1492)) | web-1.3.0 | [The same page](web-gallery.md): the base-rate example is one of the ten models. Until then `/open?gallery=<id>`, as for Asia |
| Edits refused because they were made on an old version ([#634](https://github.com/UnBBayes/unbbayes/issues/634), [#1246](https://github.com/UnBBayes/unbbayes/issues/1246)) | web-1.4.0 | The list of §12, with the reason `(someone changed it since)` |
| The Assistant in the browser ([#1076](https://github.com/UnBBayes/unbbayes/issues/1076)) | Later | Its panel in the editor; guests get the dialog of §4 |
| Choose the language ([#2056](https://github.com/UnBBayes/unbbayes/issues/2056)) | None yet | The footer, and Help in the editor (§11) |
| Leave a shared network | None yet | At the end of its row in *Shared with me*. The server needs a call for it |
| Evidence that only a viewer sees | None yet | On the belief bars, in place of the text of §8. New work on the server |
| Roles that end by themselves | None yet | Under *People*, the same choice as *ends* on a link |

**Needs work outside these screens, before sign-in goes live** ([#1353](https://github.com/UnBBayes/unbbayes/issues/1353))

All four are built in [#3434](https://github.com/UnBBayes/unbbayes/issues/3434); *today* below is before it. The deleted networks come with
`GET /api/networks?deleted=true`, the owner's providers as `shared.byProviders` in `ready`, and deleting follows sign-in with
`UNBBAYES_WEB_ALLOW_DELETE=with-sign-in`.

| What | Why |
|---|---|
| Deleting is on in the public copy | §4 tells guests to delete a network; `UNBBAYES_WEB_ALLOW_DELETE` is `false` today |
| The lists of networks include deleted ones, with the date | The rows with `Restore` (§3, §6). Today the lists leave them out, so `Restore` is there only until the page is loaded again. Until this is built, that is what the page does, without the date |
| The owner's name isn't sent to someone without an account | §8. Today everyone who opens a link gets it |
| The owner's providers are sent to someone who is signed in | §8, the strip with `[Join]`. Today nobody gets them |

## 14a. Where the short messages show ([#4039](https://github.com/UnBBayes/unbbayes/issues/4039#issuecomment-8165085784))

**Nothing lies over a window.** A window is one that blocks the page behind it (`aria-modal="true"`). Without one, a message shows at the
bottom for 6 seconds, and a problem until it is closed. While one is open:

| The message | Where it shows |
|---|---|
| The window's own action worked or failed | In the window, below what was pressed, until the next action there |
| Something went wrong, a wait after going too fast, or something was taken away from the person | At once, inside the window above its buttons (`WindowNotices`). If the window closes first, it goes on at the bottom |
| Anything else | It waits until the window is closed, and then has its full time |
| It was there before the window opened | It steps aside, and comes back with the time it had left. A wait goes on counting |

- **One message at a time.** A newer one replaces the older one, wherever that is.
- **A deleted account** is confirmed at the top of the start page instead (§9). The line for guests comes after it is closed.
- **The region is in the page before its text,** so that a screen reader reads it, also for a message that the page before has left.
- The notices over the canvas don't follow this rule: they stand behind every window and stay until they are closed.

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
- A strip that is there from the start is a labelled region (`aside`), as built. One that appears later is `role="status"`. The 4401 and 4403 strips are `role="alert"`.
- Roles, `View only` and `open by link` are words, never only a colour or an icon.
- The countdown toast is announced once, not every second.
- The text on banners, chips and the warning colour has 4.5:1 contrast or more in both themes.

## Decisions (Rommel, 2026-12-14, verbatim on #1766)

1. **There is a cookie banner,** with room for consent to optional analytics (§11a): "do not add the
   no cookie then. We might even go to Google Analytics later if we can."
2. **The guest banner shows in the editor too,** not only on the home page, dismissible per session
   (§3): "ok to go with proposals".
3. **No display-name step at first sign-in:** the name is prefilled from the provider, editable on
   `/account` (§9): "ok to go with proposals".

4. **Networks opened by somebody else's link stay on the start page** (§6), with a way to clear the list. The Chief of Staff's call on 24 December 2026, from Rommel's rule that a new design keeps today's functions
   ([#1353](https://github.com/UnBBayes/unbbayes/issues/1353#issuecomment-8027422440)). Rommel can change it before web 1.2.0 is published.

## Done when

- Playwright runs cover:
  - a guest makes a network, hits the 4th-network limit and sees the §4 dialog;
  - signs in with a test provider, keeps 2 networks (§5), and finds them in My networks;
  - shares a link; the link opens for an anonymous browser; the owner revokes it, and the open
    socket gets the 4403 strip.
  - a network from before accounts is unticked in §5, and claiming it asks first;
  - an account with two shared networks is deleted: one goes to somebody who can edit it, stays open there and has the strip of §9, the other is deleted;
    with the person chosen at the limit, nothing changes and the reason stands below the list (#3825);
  - a network that said *Will be deleted for everybody* gets its first editor while the dialog is open, and a request without any choice is sent as from an older page: both times nothing is deleted (#3825);
  - a revoked link shows the page of §8, and someone with `Can view` finds the way to a copy;
  - someone opens a private network by link while signed in and signs out: its name is no longer on the start page, for a guest or for another account;
  - a guest signs in, keeps a network and signs out: its name is no longer on the start page. The same after claiming and after joining;
  - `Clear list…` and 30 newer entries leave a network from before accounts whose key the browser holds;
  - a member who was removed is told so, and the owner was told about the links that still work.
- `auth.mode=off` renders no sign-in UI. A test checks the top bar.
- One editor more than the limit shows the strip of *Too many editors* after the second refusal. When another tab is closed, the page connects by itself and sends the waiting edits.
- At 375 px no strip, toast or cookie bar covers a button, in English and in Portuguese.
- Screenshots of §1–§10 in light and dark, in the release kit.
- The privacy link is reachable from each place in §11. A test checks the dialog's link.
- The terms of use are reachable from each place in §11b, and nothing of them shows on a server without them. A test checks both, and the guest banner's line for a guest with networks and one without any.
- The cookie bar shows on a first visit, `OK` hides it, and it stays hidden on reload. The footer's
  `Cookies` link reopens it. A test checks that no request goes to an analytics host.
- Frontend evidence before going live (Rommel, 2026-12-14): the flows above run in a real browser,
  with a screenshot of each step, not only backend tests.
