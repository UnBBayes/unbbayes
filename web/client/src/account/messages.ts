// The words of the sign-in screens (docs/design/web-sign-in-ux.md), in the editor's two languages.
import type { GuestAllowance, GuestLimit, OutcomeKind } from './account';
import type { AccessEnd, Full } from '../protocol/store';

/** An edit's plain words, by its action (#3075). */
type EditNames = Record<string, (args: Record<string, unknown>) => string>;

/** The edit as a plain line, such as "Set Rain's table". A batch reads as its steps, each once. */
export function describeEdit(op: { action: string; args: Record<string, unknown> | null }, names: EditNames): string {
  const args = op.args ?? {};
  if (op.action === 'batch' && Array.isArray(args.actions)) {
    const steps = (args.actions as { action: string; args: Record<string, unknown> | null }[]).map((step) => describeEdit(step, names));
    return [...new Set(steps)].join('; ');
  }
  return names[op.action]?.(args) ?? op.action;
}

/** The longest name of a change in a sentence or a list. */
const NAME_CHARS = 80;

/** The edit's name for a sentence: its plain line, or the batch's own name if that is too long, or null if it has none (#3670). */
export function changeName(op: { action: string; args: Record<string, unknown> | null }, names: EditNames): string | null {
  const line = describeEdit(op, names);
  if (line.length <= NAME_CHARS) {
    return line;
  }
  const own = op.action === 'batch' ? op.args?.name : null;
  return typeof own === 'string' && own !== '' && own.length <= NAME_CHARS ? own : null;
}

/** The edit's name for a list, where every edit needs one: a long line without a shorter name is cut. */
export function listName(op: { action: string; args: Record<string, unknown> | null }, names: EditNames): string {
  return changeName(op, names) ?? `${describeEdit(op, names).slice(0, NAME_CHARS - 1)}…`;
}

/** An outcome that is not a success, so the page has to explain it. */
export type Problem = Exclude<OutcomeKind, 'done' | 'linked'>;

/** A file size as people write it: 256 KB, 5 MB. */
export const fileSize = (bytes: number) => (bytes < 1024 * 1024 ? `${Math.floor(bytes / 1024)} KB` : `${Math.floor(bytes / (1024 * 1024))} MB`);

const dayOf = (at: Date, locale: string) => at.toLocaleDateString(locale, { dateStyle: 'medium' });
const timeOf = (at: Date, locale: string) => at.toLocaleTimeString(locale, { timeStyle: 'short' });
/** How many times larger an account's networks may be; at least 1. */
const times = (g: GuestAllowance) => Math.max(1, Math.floor(g.signedInLimits.compileCells / g.limits.compileCells));


export interface AccountMessages {
  signIn: string;
  dialogTitle: string;
  dialogLead: string;
  signInAgainLead: string;
  continueWith: (provider: string) => string;
  whatWeKeep: string;
  privacyNotice: string;
  opensInNewTab: string;
  keepAsGuest: string;
  notNow: string;
  close: string;
  tryAgain: string;
  signedInAs: (name: string) => string;
  linked: (provider: string) => string;
  /** Names the provider, or says "the provider" when the address named none this server has. */
  problem: Record<Problem, (provider: string | null) => string>;
  menuLabel: (name: string) => string;
  signedInWith: (provider: string) => string;
  accountPage: string;
  signOut: string;
  signOutFailed: string;
  signInToSee: string;
  nameTitle: string;
  nameLabel: string;
  nameHint: string;
  save: string;
  saved: string;
  nameInvalid: string;
  methodsTitle: string;
  methodsLead: string;
  linkedOn: (when: string) => string;
  notHere: string;
  link: (provider: string) => string;
  unlink: string;
  unlinkLabel: (provider: string) => string;
  unlinked: (provider: string) => string;
  lastMethod: string;
  sessionsTitle: string;
  yourData: string;
  downloadData: string;
  sessionsLead: string;
  sessionsCheck: string;
  /** After sessionsCheck: signing out ends no API token (#3335). `link` goes to the tokens page. */
  sessionsTokens: { before: string; link: string; after: string };
  signOutEverywhere: string;
  /** Deleting the account (#3824); the words of docs/design/web-sign-in-ux.md §9. */
  signInToDelete: string;
  deleteAccount: string;
  /** The button that opens the dialog. */
  deleteAccountOpen: string;
  deletes: (networks: number) => string;
  deletesNow: string;
  deletedBefore: string;
  /** Handing shared networks over (#3825), docs/design/web-sign-in-ux.md §9. */
  sharedTitle: string;
  sharedLead: string;
  choose: string;
  giveTo: (name: string, providers: string) => string;
  sinceWhen: (entry: string, date: string) => string;
  deleteForAll: string;
  deleteOthers: (n: number) => string;
  deletedForAll: string;
  /** `name` of the only network nobody can edit, or how many there are. */
  nobodyCanEdit: (which: string | number) => string;
  stillToChoose: (n: number) => string;
  goesTo: (n: number) => string;
  stopSome: string;
  stopTokens: string;
  keepCopy: string;
  /** Why the server refused what was chosen for a network. */
  roomless: (name: string) => string;
  choiceMissing: string;
  notAnEditor: string;
  accountGave: (n: number) => string;
  /** The new owner's strip and the line in My networks. */
  givenStrip: string;
  givenToYou: string;
  confirmName: (name: string) => string;
  /** `days` until the networks are deleted for good; null if the account has none. */
  deletedWhen: (days: number | null) => string;
  /** The same, where shared networks are given away or deleted: `days` is null to leave the networks out. */
  deletedWhenShared: (days: number | null) => string;
  accountDeleted: string;
  accountDeletedMore: string;
  notSaved: (n: number) => string;
  signedOutElsewhere: string;
  failed: string;
  guestBannerLabel: string;
  guestBanner: (days: number) => string;
  /** Links the privacy notice's section on guests. */
  guestLearnMore: string;
  networksUsed: (used: number, most: number) => string;
  signInToKeep: string;
  /** The limit a guest met and what signing in changes, with this server's own numbers. */
  limit: Record<GuestLimit, (guest: GuestAllowance) => string>;
  openMyNetworks: string;
  /** Why the editor stopped (#3075). */
  ended: Record<AccessEnd, string>;
  /** Why there is no room for the editor yet, and the status line meanwhile (#3592). */
  full: Record<Full, string>;
  fullAccount: string;
  fullEdits: string;
  statusFull: string;
  goToMyNetworks: string;
  /** Keeping what the browser made before the sign-in (#1348). */
  keepTitle: string;
  keepLead: string;
  openNow: string;
  openByLink: string;
  linksStop: string;
  notKept: string;
  onlyYours: string;
  keepThem: (n: number) => string;
  kept: (n: number) => string;
  keptSome: (kept: number, of: number, names: string[], why: 'gone' | 'failed') => string;
  keepLabel: string;
  guestsExpire: string;
  fromBefore: (n: number) => string;
  thisFromBefore: string;
  keep: string;
  /** A network from before accounts (#1349); the dates are written out already. */
  legacyLabel: string;
  legacyOpen: (until: string | null) => string;
  legacyEndsSoon: (on: string) => string;
  /** `claimBy` is null once that day has passed: it may still be there to claim, but no date is sure. */
  legacyEnded: (on: string, claimBy: string | null) => string;
  signInToClaim: string;
  claim: string;
  signInToCopy: string;
  saveCopy: string;
  claimAsk: (name: string) => string;
  cancel: string;
  claimedNow: (name: string) => string;
  copyMade: string;
  /** Networks shared by a link (#1349). `may` says what one may do there now; the button stands between the two parts. */
  sharedLabel: string;
  sharedBy: (owner: string, ownersProviders: string, may: May, myProviders: string) => { before: string; after: string };
  sharedWithYou: (may: May) => { before: string; after: string };
  join: string;
  joined: string;
  /** Sharing one's own network. The dates are given as they are, and written in the page's language. */
  share: string;
  shareSignIn: string;
  shareTitle: (name: string) => string;
  shareAbout: string;
  links: string;
  people: string;
  newLink: string;
  linkAllows: string;
  roles: Record<'viewer' | 'editor', string>;
  ends: string;
  never: string;
  days: (n: number) => string;
  pickDate: string;
  copyNow: string;
  copy: string;
  linkCopied: (edits: boolean) => string;
  /** For an edit link while only the owner may edit (#3888). */
  linkCopiedForLater: string;
  copyRefused: string;
  madeOn: (at: Date) => string;
  noEnd: string;
  until: (at: Date) => string;
  lostLink: string;
  linksFull: string;
  revoke: string;
  revokeAsk: string;
  you: (name: string) => string;
  owner: string;
  joinedOn: (at: Date) => string;
  sameName: string;
  remove: string;
  /** `links` says whether a link of the network still works. */
  removeAsk: (name: string, links: boolean) => string;
  canEditAgain: (name: string) => string;
  onlyOwnerShares: (owner: string | null) => string;
  claimToShare: string;
  addressOpens: (until: string | null) => string;
  copyAddress: string;
  /** The start page's lists. The dates are given as they are, and `when` as words such as "2 hours ago". */
  networksLabel: string;
  myNetworks: string;
  sharedWithMe: string;
  galleryTab: string;
  beforeAccounts: string;
  searchNetworks: string;
  noneFound: string;
  showMore: string;
  edited: (when: string) => string;
  /** `shared`: somebody joined it, or a link of it works. */
  deleteAsk: (name: string, days: number, shared: boolean) => string;
  deletedRow: (when: string, gone: Date) => string;
  deletedOn: (at: Date) => string;
  networksFailed: string;
  openedHere: string;
  openedOn: (at: Date) => string;
  onlyThisBrowser: string;
  clearList: string;
  clearAsk: string;
  clear: string;
  noNetworks: string;
  browseGallery: string;
  nothingShared: string;
  /** For somebody who may only view the network. */
  viewOnly: string;
  viewOnlyWhy: string;
  /** Why the teacher of a homework may only look at a student's copy (#3892). */
  teacherWhy: string;
  openCopy: string;
  nowEditor: string;
  nowViewer: string;
  /** Class mode (#3888). For the owner: the switch, what it means while it is off and on, and what it did. */
  onlyWatch: string;
  onlyWatchOff: string;
  onlyWatchOn: string;
  onlyWatchChip: string;
  onlyWatchWhy: string;
  switchOff: string;
  nowOnlyWatch: string;
  nowEditAgain: string;
  nowNobodyEdits: string;
  letOnlyWatch: string;
  letEditAgain: string;
  onlyWatchRow: string;
  /** For everybody who could edit otherwise. */
  watchOnlyWhy: string;
  nowWatching: string;
  editsAgain: string;
  membersFull: string;
  linkBroken: string;
  linkBrokenWhy: string;
  linkFull: string;
  goToStart: string;
  unreachable: string;
  droppedEdits: (n: number) => string;
  /** The edits kept from an earlier visit are made (#3809). */
  keptMade: string;
  lostEdits: (n: number) => string;
  signedOutKept: (n: number) => string;
  /** Why a kept edit was not made (#3376, #3670). */
  whyNot: Record<'changed' | 'too-large' | 'needed', string>;
  wasDeleted: (node: string) => string;
  show: string;
  hide: string;
  edits: EditNames;
  tooFast: (seconds: number) => string;
  guestNetworksHeading: string;
}

/** What somebody may do in a shared network: `watch` if they could edit, but the owner has switched that off (#3888). */
export type May = 'edit' | 'view' | 'watch';

const en: AccountMessages = {
  signIn: 'Sign in',
  dialogTitle: 'Sign in to UnBBayes',
  dialogLead: 'Keep your networks on any browser, share them, and use the API.',
  signInAgainLead: 'To change how you sign in, first sign in again. This keeps someone else from changing it if you left a browser open.',
  continueWith: (provider) => `Continue with ${provider}`,
  whatWeKeep: 'We keep your name and an ID from the provider. No e‑mail, no password.',
  privacyNotice: 'Privacy notice',
  opensInNewTab: 'opens in a new tab',
  keepAsGuest: 'Keep using as a guest',
  notNow: 'Not now',
  close: 'Close',
  tryAgain: 'Try again',
  signedInAs: (name) => `Signed in as ${name}.`,
  linked: (provider) => `You can now sign in with ${provider} too.`,
  problem: {
    failed: (p) => `Sign-in with ${p ?? 'the provider'} didn't finish. Try again, or use another provider.`,
    error: () => "We couldn't sign you in right now. Your work here is safe; try again in a minute.",
    busy: () => 'Too many sign-ins were started from here. Wait a minute, then try again.',
    expired: () => 'This page had been open for too long. Try again now.',
    'link-failed': (p) => `Linking ${p ?? 'the provider'} didn't finish. Nothing changed; you can try again.`,
    'link-error': (p) => `We couldn't link ${p ?? 'the provider'} right now. Nothing changed; try again in a minute.`,
    'link-taken': (p) => `That ${p ?? 'provider'} account already opens another UnBBayes account, so it wasn't linked.`,
    'link-exists': (p) => `Another ${p ?? 'provider'} account is already linked. Unlink it first to use this one.`,
    'sign-in-again': () => 'Sign in again first.',
  },
  menuLabel: (name) => `Account: ${name}`,
  signedInWith: (provider) => `Signed in with ${provider}`,
  accountPage: 'Account and sign-in',
  signOut: 'Sign out',
  signOutFailed: "We couldn't sign you out. You're still signed in; try again.",
  signInToSee: 'Sign in to see your account.',
  nameTitle: 'Name',
  nameLabel: 'Display name',
  nameHint: '1 to 40 characters.',
  save: 'Save',
  saved: 'Name saved.',
  nameInvalid: 'Use 1 to 40 characters, without line breaks or invisible characters.',
  methodsTitle: 'Sign-in methods',
  methodsLead: "Link a second method. If you lose access to one, the other still signs you in; we can't recover accounts any other way.",
  linkedOn: (when) => `Linked on ${when}`,
  notHere: 'This server no longer offers it, so it can’t sign you in.',
  link: (provider) => `Link ${provider}`,
  unlink: 'Unlink',
  unlinkLabel: (provider) => `Unlink ${provider}`,
  unlinked: (provider) => `${provider} no longer signs you in.`,
  lastMethod: "This is your only way in, so it can't be unlinked. Link another first.",
  sessionsTitle: 'Sessions',
  yourData: 'Your data',
  downloadData: 'Download my data',
  sessionsLead: 'Sign out this browser and every other one that is signed in to your account.',
  sessionsCheck: "If you think someone else got in, first check the sign-in methods above and unlink any you don't recognise: a linked method still works after signing out.",
  sessionsTokens: { before: 'API tokens still work too: check your ', link: 'API tokens', after: " and revoke any you don't recognise." },
  signOutEverywhere: 'Sign out everywhere',
  signInToDelete: 'To delete your account, first sign in again. This keeps someone else from deleting it if you left a browser open.',
  deleteAccount: 'Delete account',
  deleteAccountOpen: 'Delete account…',
  deletes: (n) => (n === 0 ? 'This deletes your account.' : `This deletes your account and ${n === 1 ? '1 network' : `${n} networks`}.`),
  deletesNow: "Share links and API tokens stop working now. This can't be undone.",
  deletedBefore: "Networks you deleted before can't be restored any more.",
  sharedTitle: 'The networks you shared',
  sharedLead: "Give each one to somebody who can edit it, or delete it for everybody. The person you choose isn't asked first.",
  choose: 'Choose…',
  giveTo: (name, providers) => `Give to ${name} (${providers})`,
  sinceWhen: (entry, date) => `${entry}, joined ${date}`,
  deleteForAll: 'Delete for everybody',
  deleteOthers: (n) => `Delete the other ${n} for everybody`,
  deletedForAll: 'Will be deleted for everybody',
  nobodyCanEdit: (which) =>
    typeof which === 'string'
      ? `Nobody who joined ${which} can edit it, so you can't give it to anybody. To change that, first give somebody "Can edit" under Share.`
      : `Nobody who joined the last ${which} networks can edit them, so you can't give them to anybody. To change that, first give somebody "Can edit" under Share.`,
  stillToChoose: (n) => (n === 1 ? '1 network still needs a choice.' : `${n} networks still need a choice.`),
  goesTo: (n) => (n === 1 ? '1 network goes to the person you chose.' : `${n} networks go to the people you chose.`),
  stopSome: "Your API tokens and the share links of the deleted networks stop working now. This can't be undone.",
  stopTokens: "Your API tokens stop working now. This can't be undone.",
  keepCopy: 'To keep a copy of your networks, download your data first.',
  roomless: (name) => `${name} has no room for another network. Choose somebody else, or delete it.`,
  choiceMissing: 'Somebody can edit this network now. Choose what happens to it.',
  notAnEditor: "The person you chose can't edit this network any more. Choose again.",
  accountGave: (n) =>
    `${n === 1 ? '1 network went to the person you chose.' : `${n} networks went to the people you chose.`} Your API tokens and your other share links no longer work.`,
  givenStrip: 'This network is yours now. Its owner deleted their account and chose you. Everybody who could open it still can, and those who are signed in see your name.',
  givenToYou: 'Given to you',
  confirmName: (name) => `To confirm, type your display name: ${name}`,
  deletedWhen: (days) =>
    days === null
      ? 'Your name and the IDs from your sign-in providers are deleted now.'
      : days === 0
        ? 'Your name, your networks and the IDs from your sign-in providers are deleted now.'
        : `Your name and the IDs from your sign-in providers are deleted now, and your networks after ${days === 1 ? '1 day' : `${days} days`}.`,
  deletedWhenShared: (days) =>
    days === null
      ? 'Your name and the IDs from your sign-in providers are deleted now.'
      : `Your name and the IDs from your sign-in providers are deleted now, and the deleted networks after ${days === 1 ? '1 day' : `${days} days`}.`,
  accountDeleted: 'Your account was deleted.',
  accountDeletedMore: 'Your share links and API tokens no longer work.',
  notSaved: (n) => (n === 1 ? "1 change wasn't saved." : `${n} changes weren't saved.`),
  signedOutElsewhere: "You've been signed out. Sign in again to go on.",
  failed: "That didn't work. Try again in a minute.",
  guestBannerLabel: 'Guest',
  guestBanner: (days) =>
    `You're using UnBBayes as a guest. Networks you make here are kept for ${days} ${days === 1 ? 'day' : 'days'} after your last edit, in this browser only.`,
  networksUsed: (used, most) => `${used} of ${most} networks used.`,
  guestLearnMore: 'Learn more',
  signInToKeep: 'Sign in to keep them',
  limit: {
    networks: (g) =>
      `Guests can keep ${g.limits.networks} networks at a time. Sign in for up to ${g.signedInLimits.networks}, or delete one first.`,
    nodes: (g) => `Guest networks can have up to ${g.limits.nodes} nodes. Sign in to build up to ${g.signedInLimits.nodes}.`,
    compile: (g) =>
      `This network is too large for a guest to compile (its tables would have over ${g.limits.compileCells.toLocaleString('en')} cells). Sign in to compile networks up to ${times(g)} times larger.`,
    import: (g) => `Guests can import files up to ${fileSize(g.limits.importBytes)}. Sign in to import up to ${fileSize(g.signedInLimits.importBytes)}.`,
  },
  openMyNetworks: 'Open my networks',
  ended: {
    'signed-out': "You've been signed out. Sign in again to keep editing.",
    unavailable: "This network isn't available to this browser. Sign in, or open your networks.",
    'no-access': 'You no longer have access to this network.',
    'account-deleted': "Your account was deleted, so you can't edit this network any more.",
  },
  full: {
    person: 'You have UnBBayes open in too many tabs or windows. Close one, and this one connects by itself.',
    address: "Too many people are using UnBBayes from the same internet connection, such as a school's or a company's. This page connects by itself when there is room.",
    server: 'Too many people are using UnBBayes right now. This page connects by itself when there is room.',
  },
  fullAccount: 'You have UnBBayes open in too many tabs or windows, here or on another device. Close one, and this one connects by itself.',
  fullEdits: 'Keep this page open: your latest changes are sent then.',
  statusFull: 'Waiting for room',
  goToMyNetworks: 'Go to My networks',
  keepTitle: 'Keep the networks you made here?',
  keepLead: 'They move to your account, open wherever you sign in, and no longer expire.',
  openNow: 'open now',
  openByLink: 'open by link',
  linksStop: '"Open by link" networks become private: their present link stops working for everyone else at once. You can share them again with a new link.',
  notKept: "Guest networks you don't keep are deleted 7 days after their last edit. You can't open them while signed in.",
  onlyYours: "Only your account can open the networks you keep. On a shared computer, untick any that aren't yours.",
  keepThem: (n) => (n === 0 ? 'Keep' : n === 1 ? 'Keep 1 network' : `Keep ${n} networks`),
  kept: (n) => (n === 1 ? "Kept 1 network. It's in My networks." : `Kept ${n} networks. They're in My networks.`),
  keptSome: (kept, of, names, why) =>
    `Kept ${kept} of ${of}. ${names.map((n) => `"${n}"`).join(', ')} couldn't be moved: ${why === 'gone' ? 'deleted, or kept by someone else.' : 'the server had a problem. Try again.'}`,
  keepLabel: 'Networks from before you signed in',
  guestsExpire: 'Guest networks are deleted 7 days after their last edit.',
  fromBefore: (n) => (n === 1 ? '1 network from before you signed in.' : `${n} networks from before you signed in.`),
  thisFromBefore: 'This network is from before you signed in. Keep it to open it with your account.',
  keep: 'Keep…',
  legacyLabel: 'Made before accounts',
  legacyOpen: (until) => `This network was made before accounts. Anyone with its link can open and edit it${until ? ` until ${until}` : ''}.`,
  legacyEndsSoon: (on) => `This network stops being reachable by its link on ${on}. Claim it or save a copy to keep it.`,
  legacyEnded: (on, claimBy) => `This network's link stopped working on ${on}.${claimBy ? ` Claim it by ${claimBy} to keep it.` : ''}`,
  signInToClaim: 'Sign in to claim it',
  claim: 'Claim it',
  signInToCopy: 'Sign in to save a copy',
  saveCopy: 'Save a copy to my account',
  claimAsk: (name) =>
    `Claim "${name}"? It becomes private, and its present link stops working for everyone else now. You can share it again with a new link.`,
  cancel: 'Cancel',
  claimedNow: (name) => `"${name}" is yours now. Only you can open it.`,
  copyMade: "This is your copy, without the evidence. The original hasn't changed.",
  sharedLabel: 'Shared with you',
  sharedBy: (owner, theirs, may, mine) => ({
    before: `${owner}${theirs && ` (${theirs})`} shared this network. You can ${{ edit: 'edit it', view: 'view it', watch: 'only watch for now' }[may]}.`,
    after: `to find it in Shared with me. ${owner} will see your name${mine && ` and that you sign in with ${mine}`}.`,
  }),
  sharedWithYou: (may) => ({
    before: `Someone shared this network with you. You can ${{ edit: 'edit it without signing in', view: 'view it without signing in', watch: 'only watch for now' }[may]}.`,
    after: 'to add it to your account.',
  }),
  join: 'Join',
  joined: 'Added to Shared with me.',
  share: 'Share',
  shareSignIn: 'Sign in to share this network with links and roles.',
  shareTitle: (name) => `Share "${name}"`,
  shareAbout: 'Anyone with a link can view or edit the network, as the link says, without signing in. They can also copy the network and pass the link on. Copies stay, even after you revoke the link or delete the network. People who can edit can also read its earlier versions.',
  links: 'Links',
  people: 'People',
  newLink: 'New link',
  linkAllows: 'What the link allows',
  roles: { viewer: 'Can view', editor: 'Can edit' },
  ends: 'ends',
  never: 'Never',
  days: (n) => `${n} days`,
  pickDate: 'Pick a date…',
  copyNow: "Copy this link now. You won't see it again.",
  copy: 'Copy',
  linkCopied: (edits) => `Link copied. Anyone with it can ${edits ? 'edit' : 'view'} the network.`,
  linkCopiedForLater: 'Link copied. Anyone with it can edit the network once you switch editing back on.',
  copyRefused: "The browser didn't allow copying. Select the link and copy it yourself.",
  madeOn: (at) => `made ${dayOf(at, 'en')}, ${timeOf(at, 'en')}`,
  noEnd: 'no end date',
  until: (at) => `until ${dayOf(at, 'en')}`,
  lostLink: 'Lost a link? Revoke it and make a new one.',
  linksFull: 'This network has 20 links, the most it can have. Revoke one first.',
  revoke: 'Revoke',
  revokeAsk: 'Revoke this link? It stops working now, for everyone who opened it. People who joined stay under People: remove them there.',
  you: (name) => `${name} (you)`,
  owner: 'Owner',
  joinedOn: (at) => `joined ${dayOf(at, 'en')}`,
  sameName: 'Another person here has the same name.',
  remove: 'Remove',
  removeAsk: (name, links) =>
    links
      ? `Remove ${name}? ${name} can come back with a link that still works. To keep ${name} out, revoke the links ${name} may have first.`
      : `Remove ${name}? ${name} can't open this network any more.`,
  canEditAgain: (name) => `${name} can edit again with an edit link that still works. Revoke it first.`,
  onlyOwnerShares: (owner) => `Only the owner can share this network.${owner ? ` Ask ${owner}.` : ''}`,
  claimToShare: 'Claim this network first to share it.',
  addressOpens: (until) => `Anyone with the address can open this network${until ? ` until ${until}` : ''}.`,
  copyAddress: 'Copy the address',
  networksLabel: 'Networks',
  myNetworks: 'My networks',
  sharedWithMe: 'Shared with me',
  galleryTab: 'Gallery',
  beforeAccounts: 'made before accounts',
  searchNetworks: 'Search my networks',
  noneFound: 'No network has that in its name.',
  showMore: 'Show more',
  edited: (when) => `edited ${when}`,
  deleteAsk: (name, days, shared) =>
    [
      `Delete "${name}"?`,
      days > 0 ? `You can restore it for ${days} ${days === 1 ? 'day' : 'days'}.` : "It can't be undone.",
      shared && "The people you shared it with can't open it any more.",
    ]
      .filter(Boolean)
      .join(' '),
  deletedRow: (when, gone) => `deleted ${when}, gone on ${dayOf(gone, 'en')}`,
  deletedOn: (at) => `Deleted on ${dayOf(at, 'en')}`,
  networksFailed: "We couldn't load your networks.",
  openedHere: 'Opened in this browser',
  openedOn: (at) => `opened ${dayOf(at, 'en')}, by link`,
  onlyThisBrowser: 'Only this browser knows this list.',
  clearList: 'Clear list…',
  clearAsk: 'Clear this list? The networks stay. To open one again, you need its link.',
  clear: 'Clear',
  noNetworks: 'No networks yet.',
  browseGallery: 'Browse the gallery',
  nothingShared: 'Nothing shared with you yet. When someone shares a network, open its link and choose Join.',
  viewOnly: 'View only',
  viewOnlyWhy: 'You can view this network, not change it. To try evidence, open a copy.',
  teacherWhy: "This is a student's copy of your homework. You can look at it; only the student can change it.",
  openCopy: 'Open a copy',
  nowEditor: 'You can now edit this network.',
  nowViewer: 'You can now only view this network.',
  onlyWatch: 'Everybody else only watches',
  onlyWatchOff: 'People can view or edit, as their link or role says.',
  onlyWatchOn: 'Nobody but you can change this network now, not even with a link or a role that says Can edit. When you switch this off, everybody can do again what they could before.',
  onlyWatchChip: 'Others only watch',
  onlyWatchWhy: 'Nobody else can change this network now.',
  switchOff: 'Switch off',
  nowOnlyWatch: 'Everybody else only watches now.',
  nowEditAgain: 'People can edit again, as their link or role says.',
  nowNobodyEdits: 'Switched off. Nobody else can edit yet: your links and people only have Can view.',
  letOnlyWatch: 'Let everybody else only watch',
  letEditAgain: 'Let people edit again',
  onlyWatchRow: 'others only watch',
  watchOnlyWhy: 'You can only watch for now. You can edit when the owner switches editing on. To try evidence, open a copy.',
  nowWatching: 'You can only watch for now. The owner switched editing off for everybody.',
  editsAgain: 'You can edit this network again.',
  membersFull: 'This network has 200 members, the most it can have. The link still opens it.',
  linkBroken: "This link doesn't work",
  linkBrokenWhy: 'It may have been revoked, or its end date has passed. Ask the person who sent it for a new one.',
  linkFull: 'Too many people have this link open. Try again later, or ask for a new link.',
  goToStart: 'Go to the start page',
  unreachable: "We couldn't reach the server. Check your connection and try again.",
  droppedEdits: (n) =>
    n === 1 ? "1 change kept in this browser couldn't be made." : `${n} changes kept in this browser couldn't be made.`,
  keptMade: "Your last changes here hadn't been saved. They are now.",
  signedOutKept: (n) =>
    `You've been signed out. ${n === 1 ? '1 change is' : `${n} changes are`} kept in this browser for 30 days. Sign in with the same account to save ${n === 1 ? 'it' : 'them'}.`,
  whyNot: { changed: 'someone changed it since', 'too-large': 'too large to make here in one step', needed: "it needed a change that wasn't made" },
  wasDeleted: (node) => `${node} was deleted`,
  lostEdits: (n) => (n === 1 ? '1 change may not have been saved.' : `${n} changes may not have been saved.`),
  show: 'Show',
  hide: 'Hide',
  edits: {
    add_node: (a) => `Add ${a.name}`,
    remove_node: (a) => `Delete ${a.name}`,
    rename_node: (a) => `Rename ${a.name} to ${a.new_name}`,
    add_edge: (a) => `Add the arc from ${a.from} to ${a.to}`,
    remove_edge: (a) => `Delete the arc from ${a.from} to ${a.to}`,
    set_states: (a) => `Set ${a.name}'s states`,
    set_cpt: (a) => `Set ${a.node}'s table`,
    move_node: (a) => `Move ${a.name}`,
    set_explanation: (a) => `Set ${a.name}'s explanation`,
    set_hierarchy: () => 'Change the folders',
    rename_network: (a) => `Rename the network to ${a.name}`,
    set_node_color: (a) => `Set ${a.name}'s color`,
    set_evidence: () => 'Set evidence',
    clear_evidence: () => 'Clear evidence',
  },
  tooFast: (seconds) => `You're going a bit fast. Try again in ${seconds} s.`,
  guestNetworksHeading: "This browser's networks",
};

const pt: AccountMessages = {
  signIn: 'Entrar',
  dialogTitle: 'Entrar no UnBBayes',
  dialogLead: 'Mantenha suas redes em qualquer navegador, compartilhe-as e use a API.',
  signInAgainLead: 'Para mudar como você entra, entre de novo primeiro. Isso impede que outra pessoa mude algo se você deixou um navegador aberto.',
  continueWith: (provider) => `Continuar com ${provider}`,
  whatWeKeep: 'Guardamos seu nome e um identificador do provedor. Nem e‑mail, nem senha.',
  privacyNotice: 'Aviso de privacidade',
  opensInNewTab: 'abre em uma nova aba',
  keepAsGuest: 'Continuar como visitante',
  notNow: 'Agora não',
  close: 'Fechar',
  tryAgain: 'Tentar de novo',
  signedInAs: (name) => `Você entrou como ${name}.`,
  linked: (provider) => `Agora você também pode entrar com ${provider}.`,
  problem: {
    failed: (p) => `A entrada com ${p ?? 'o provedor'} não foi concluída. Tente de novo ou use outro provedor.`,
    error: () => 'Não foi possível entrar agora. Seu trabalho aqui está seguro; tente de novo em um minuto.',
    busy: () => 'Muitas entradas foram iniciadas daqui. Espere um minuto e tente de novo.',
    expired: () => 'Esta página ficou aberta por tempo demais. Tente de novo agora.',
    'link-failed': (p) => `A vinculação com ${p ?? 'o provedor'} não foi concluída. Nada mudou; você pode tentar de novo.`,
    'link-error': (p) => `Não foi possível vincular ${p ?? 'o provedor'} agora. Nada mudou; tente de novo em um minuto.`,
    'link-taken': (p) => `Essa conta ${p ? `do ${p}` : 'do provedor'} já abre outra conta do UnBBayes, por isso não foi vinculada.`,
    'link-exists': (p) => `Outra conta ${p ? `do ${p}` : 'do provedor'} já está vinculada. Desvincule-a antes de usar esta.`,
    'sign-in-again': () => 'Entre de novo primeiro.',
  },
  menuLabel: (name) => `Conta: ${name}`,
  signedInWith: (provider) => `Você entrou com ${provider}`,
  accountPage: 'Conta e formas de entrar',
  signOut: 'Sair',
  signOutFailed: 'Não foi possível sair. Você continua conectado; tente de novo.',
  signInToSee: 'Entre para ver sua conta.',
  nameTitle: 'Nome',
  nameLabel: 'Nome de exibição',
  nameHint: 'De 1 a 40 caracteres.',
  save: 'Salvar',
  saved: 'Nome salvo.',
  nameInvalid: 'Use de 1 a 40 caracteres, sem quebras de linha nem caracteres invisíveis.',
  methodsTitle: 'Formas de entrar',
  methodsLead: 'Vincule uma segunda forma. Se você perder o acesso a uma, a outra ainda funciona; não temos outro jeito de recuperar contas.',
  linkedOn: (when) => `Vinculada em ${when}`,
  notHere: 'Este servidor não a oferece mais, então ela não serve para entrar.',
  link: (provider) => `Vincular ${provider}`,
  unlink: 'Desvincular',
  unlinkLabel: (provider) => `Desvincular ${provider}`,
  unlinked: (provider) => `Você não entra mais com ${provider}.`,
  lastMethod: 'É sua única forma de entrar, então não pode ser desvinculada. Vincule outra antes.',
  sessionsTitle: 'Sessões',
  yourData: 'Seus dados',
  downloadData: 'Baixar meus dados',
  sessionsLead: 'Sair deste navegador e de todos os outros em que sua conta está aberta.',
  sessionsCheck: 'Se você acha que outra pessoa entrou, confira antes as formas de entrar acima e desvincule as que não reconhece: uma forma vinculada continua funcionando depois de sair.',
  sessionsTokens: { before: 'Os tokens de API também continuam funcionando: confira seus ', link: 'tokens de API', after: ' e revogue os que não reconhece.' },
  signOutEverywhere: 'Sair de todos os lugares',
  signInToDelete: 'Para excluir sua conta, entre de novo primeiro. Isso impede que outra pessoa a exclua se você deixou um navegador aberto.',
  deleteAccount: 'Excluir conta',
  deleteAccountOpen: 'Excluir conta…',
  deletes: (n) => (n === 0 ? 'Isto exclui sua conta.' : `Isto exclui sua conta e ${n === 1 ? '1 rede' : `${n} redes`}.`),
  deletesNow: 'Os links de compartilhamento e os tokens de API deixam de funcionar agora. Não é possível desfazer.',
  deletedBefore: 'As redes que você excluiu antes não podem mais ser restauradas.',
  sharedTitle: 'As redes que você compartilhou',
  sharedLead: 'Passe cada uma para alguém que possa editá-la ou exclua-a para todos. A pessoa escolhida não é consultada antes.',
  choose: 'Escolha…',
  giveTo: (name, providers) => `Passar para ${name} (${providers})`,
  sinceWhen: (entry, date) => `${entry}, participa desde ${date}`,
  deleteForAll: 'Excluir para todos',
  deleteOthers: (n) => `Excluir as outras ${n} para todos`,
  deletedForAll: 'Será excluída para todos',
  nobodyCanEdit: (which) =>
    typeof which === 'string'
      ? `Ninguém que participa de ${which} pode editá-la, então você não pode passá-la para ninguém. Para mudar isso, dê antes "Pode editar" a alguém em Compartilhar.`
      : `Ninguém que participa das últimas ${which} redes pode editá-las, então você não pode passá-las para ninguém. Para mudar isso, dê antes "Pode editar" a alguém em Compartilhar.`,
  stillToChoose: (n) => (n === 1 ? 'Falta escolher o que fazer com 1 rede.' : `Falta escolher o que fazer com ${n} redes.`),
  goesTo: (n) => (n === 1 ? '1 rede passa para a pessoa que você escolheu.' : `${n} redes passam para as pessoas que você escolheu.`),
  stopSome: 'Seus tokens de API e os links de compartilhamento das redes excluídas deixam de funcionar agora. Não é possível desfazer.',
  stopTokens: 'Seus tokens de API deixam de funcionar agora. Não é possível desfazer.',
  keepCopy: 'Para guardar uma cópia das suas redes, baixe seus dados antes.',
  roomless: (name) => `${name} não tem espaço para mais uma rede. Escolha outra pessoa ou exclua a rede.`,
  choiceMissing: 'Agora há alguém que pode editar esta rede. Escolha o que fazer com ela.',
  notAnEditor: 'A pessoa que você escolheu não pode mais editar esta rede. Escolha de novo.',
  accountGave: (n) =>
    `${n === 1 ? '1 rede passou para a pessoa que você escolheu.' : `${n} redes passaram para as pessoas que você escolheu.`} Seus tokens de API e seus outros links de compartilhamento não funcionam mais.`,
  givenStrip: 'Esta rede agora é sua. O dono dela excluiu a conta e escolheu você. Quem podia abri-la ainda pode, e quem entrou em uma conta vê seu nome.',
  givenToYou: 'Passada para você',
  confirmName: (name) => `Para confirmar, digite seu nome de exibição: ${name}`,
  deletedWhen: (days) =>
    days === null
      ? 'Seu nome e os IDs dos provedores com que você entra são excluídos agora.'
      : days === 0
        ? 'Seu nome, suas redes e os IDs dos provedores com que você entra são excluídos agora.'
        : `Seu nome e os IDs dos provedores com que você entra são excluídos agora, e suas redes, depois de ${days === 1 ? '1 dia' : `${days} dias`}.`,
  deletedWhenShared: (days) =>
    days === null
      ? 'Seu nome e os IDs dos provedores com que você entra são excluídos agora.'
      : `Seu nome e os IDs dos provedores com que você entra são excluídos agora, e as redes excluídas, depois de ${days === 1 ? '1 dia' : `${days} dias`}.`,
  accountDeleted: 'Sua conta foi excluída.',
  accountDeletedMore: 'Seus links de compartilhamento e tokens de API não funcionam mais.',
  notSaved: (n) => (n === 1 ? '1 alteração não foi salva.' : `${n} alterações não foram salvas.`),
  signedOutElsewhere: 'Sua sessão terminou. Entre de novo para continuar.',
  failed: 'Não funcionou. Tente de novo em um minuto.',
  guestBannerLabel: 'Visitante',
  guestBanner: (days) =>
    `Você está usando o UnBBayes como visitante. As redes que você cria aqui ficam guardadas por ${days} ${days === 1 ? 'dia' : 'dias'} depois da última edição, só neste navegador.`,
  networksUsed: (used, most) => `${used} de ${most} redes usadas.`,
  guestLearnMore: 'Saiba mais',
  signInToKeep: 'Entrar para mantê-las',
  limit: {
    networks: (g) =>
      `Visitantes podem ter ${g.limits.networks} redes por vez. Entre para ter até ${g.signedInLimits.networks} ou exclua uma antes.`,
    nodes: (g) => `Redes de visitantes podem ter até ${g.limits.nodes} nós. Entre para criar redes de até ${g.signedInLimits.nodes}.`,
    compile: (g) =>
      `Esta rede é grande demais para um visitante compilar (suas tabelas teriam mais de ${g.limits.compileCells.toLocaleString('pt-BR')} células). Entre para compilar redes até ${times(g)} vezes maiores.`,
    import: (g) => `Visitantes podem importar arquivos de até ${fileSize(g.limits.importBytes)}. Entre para importar até ${fileSize(g.signedInLimits.importBytes)}.`,
  },
  openMyNetworks: 'Abrir minhas redes',
  ended: {
    'signed-out': 'Sua sessão terminou. Entre de novo para continuar editando.',
    unavailable: 'Esta rede não está disponível neste navegador. Entre ou abra suas redes.',
    'no-access': 'Você não tem mais acesso a esta rede.',
    'account-deleted': 'Sua conta foi excluída, então você não pode mais editar esta rede.',
  },
  full: {
    person: 'Você está com o UnBBayes aberto em abas ou janelas demais. Feche uma, e esta se conecta sozinha.',
    address: 'Há pessoas demais usando o UnBBayes pela mesma conexão de internet, como a de uma escola ou empresa. Esta página se conecta sozinha quando houver lugar.',
    server: 'Há pessoas demais usando o UnBBayes neste momento. Esta página se conecta sozinha quando houver lugar.',
  },
  fullAccount: 'Você está com o UnBBayes aberto em abas ou janelas demais, aqui ou em outro aparelho. Feche uma, e esta se conecta sozinha.',
  fullEdits: 'Deixe esta página aberta: suas últimas alterações serão enviadas nesse momento.',
  statusFull: 'Aguardando lugar',
  goToMyNetworks: 'Ir para Minhas redes',
  keepTitle: 'Manter as redes que você criou aqui?',
  keepLead: 'Elas passam para sua conta, abrem onde você entrar e não expiram mais.',
  openNow: 'aberta agora',
  openByLink: 'aberta por link',
  linksStop:
    'As redes "abertas por link" passam a ser privadas: o link atual deixa de funcionar para todos os outros na hora. Você pode compartilhá-las de novo com um link novo.',
  notKept: 'As redes de visitante que você não mantiver são excluídas 7 dias depois da última edição. Você não consegue abri-las com a conta aberta.',
  onlyYours: 'Só a sua conta poderá abrir as redes que você mantiver. Em um computador compartilhado, desmarque as que não são suas.',
  keepThem: (n) => (n === 0 ? 'Manter' : n === 1 ? 'Manter 1 rede' : `Manter ${n} redes`),
  kept: (n) => (n === 1 ? '1 rede mantida. Ela está em Minhas redes.' : `${n} redes mantidas. Elas estão em Minhas redes.`),
  keptSome: (kept, of, names, why) =>
    `${kept} de ${of} ${of === 1 ? 'mantida' : 'mantidas'}. Não foi possível mover ${names.map((n) => `"${n}"`).join(', ')}: ${why === 'gone' ? 'excluída ou mantida por outra pessoa.' : 'houve um problema no servidor. Tente de novo.'}`,
  keepLabel: 'Redes de antes de você entrar',
  guestsExpire: 'As redes de visitante são excluídas 7 dias depois da última edição.',
  fromBefore: (n) => (n === 1 ? '1 rede de antes de você entrar.' : `${n} redes de antes de você entrar.`),
  thisFromBefore: 'Esta rede é de antes de você entrar. Mantenha-a para abri-la com sua conta.',
  keep: 'Manter…',
  legacyLabel: 'De antes das contas',
  legacyOpen: (until) => `Esta rede é de antes das contas. Quem tiver o link pode abri-la e editá-la${until ? ` até ${until}` : ''}.`,
  legacyEndsSoon: (on) => `O link desta rede deixa de funcionar em ${on}. Reivindique-a ou salve uma cópia para não perdê-la.`,
  legacyEnded: (on, claimBy) => `O link desta rede deixou de funcionar em ${on}.${claimBy ? ` Reivindique-a até ${claimBy} para não perdê-la.` : ''}`,
  signInToClaim: 'Entrar para reivindicá-la',
  claim: 'Reivindicar',
  signInToCopy: 'Entrar para salvar uma cópia',
  saveCopy: 'Salvar uma cópia na minha conta',
  claimAsk: (name) =>
    `Reivindicar "${name}"? Ela passa a ser privada, e o link atual deixa de funcionar agora para todos os outros. Você pode compartilhá-la de novo com um link novo.`,
  cancel: 'Cancelar',
  claimedNow: (name) => `"${name}" agora é sua. Só você pode abri-la.`,
  copyMade: 'Esta é a sua cópia, sem as evidências. A original não mudou.',
  sharedLabel: 'Compartilhada com você',
  sharedBy: (owner, theirs, may, mine) => ({
    before: `${owner}${theirs && ` (${theirs})`} compartilhou esta rede. ${{ edit: 'Você pode editá-la', view: 'Você pode vê-la', watch: 'Por enquanto você só pode assistir' }[may]}.`,
    after: `para encontrá-la em Compartilhadas comigo. ${owner} vai ver seu nome${mine && ` e que você entra com ${mine}`}.`,
  }),
  sharedWithYou: (may) => ({
    before: `Alguém compartilhou esta rede com você. ${{ edit: 'Você pode editá-la sem entrar em uma conta', view: 'Você pode vê-la sem entrar em uma conta', watch: 'Por enquanto você só pode assistir' }[may]}.`,
    after: 'para adicioná-la à sua conta.',
  }),
  join: 'Participar',
  joined: 'Adicionada a Compartilhadas comigo.',
  share: 'Compartilhar',
  shareSignIn: 'Entre para compartilhar esta rede com links e papéis.',
  shareTitle: (name) => `Compartilhar "${name}"`,
  shareAbout: 'Quem tiver um link pode ver ou editar a rede, conforme o link, sem entrar em uma conta. Também pode copiar a rede e repassar o link. As cópias continuam existindo, mesmo depois que você revoga o link ou exclui a rede. Quem pode editar também pode ler as versões anteriores.',
  links: 'Links',
  people: 'Pessoas',
  newLink: 'Novo link',
  linkAllows: 'O que o link permite',
  roles: { viewer: 'Pode ver', editor: 'Pode editar' },
  ends: 'termina',
  never: 'Nunca',
  days: (n) => `${n} dias`,
  pickDate: 'Escolher uma data…',
  copyNow: 'Copie este link agora. Você não o verá de novo.',
  copy: 'Copiar',
  linkCopied: (edits) => `Link copiado. Quem o tiver pode ${edits ? 'editar' : 'ver'} a rede.`,
  linkCopiedForLater: 'Link copiado. Quem o tiver poderá editar a rede quando você liberar a edição.',
  copyRefused: 'O navegador não permitiu copiar. Selecione o link e copie você mesmo.',
  madeOn: (at) => `criado em ${dayOf(at, 'pt-BR')}, ${timeOf(at, 'pt-BR')}`,
  noEnd: 'sem data de fim',
  until: (at) => `até ${dayOf(at, 'pt-BR')}`,
  lostLink: 'Perdeu um link? Revogue-o e crie outro.',
  linksFull: 'Esta rede tem 20 links, o máximo possível. Revogue um antes.',
  revoke: 'Revogar',
  revokeAsk: 'Revogar este link? Ele deixa de funcionar agora, para todos que o abriram. Quem escolheu Participar continua em Pessoas: remova por lá.',
  you: (name) => `${name} (você)`,
  owner: 'Dono da rede',
  joinedOn: (at) => `participa desde ${dayOf(at, 'pt-BR')}`,
  sameName: 'Outra pessoa aqui tem o mesmo nome.',
  remove: 'Remover',
  removeAsk: (name, links) =>
    links
      ? `Remover ${name}? ${name} pode voltar com um link que ainda funciona. Para impedir isso, revogue antes os links que ${name} possa ter.`
      : `Remover ${name}? ${name} não vai mais conseguir abrir esta rede.`,
  canEditAgain: (name) => `${name} pode voltar a editar com um link de edição que ainda funciona. Revogue-o antes.`,
  onlyOwnerShares: (owner) => `Só o dono da rede pode compartilhá-la.${owner ? ` Fale com ${owner}.` : ''}`,
  claimToShare: 'Reivindique esta rede antes de compartilhá-la.',
  addressOpens: (until) => `Quem tiver o endereço pode abrir esta rede${until ? ` até ${until}` : ''}.`,
  copyAddress: 'Copiar o endereço',
  networksLabel: 'Redes',
  myNetworks: 'Minhas redes',
  sharedWithMe: 'Compartilhadas comigo',
  galleryTab: 'Galeria',
  beforeAccounts: 'de antes das contas',
  searchNetworks: 'Buscar nas minhas redes',
  noneFound: 'Nenhuma rede tem isso no nome.',
  showMore: 'Mostrar mais',
  edited: (when) => `editada ${when}`,
  deleteAsk: (name, days, shared) =>
    [
      `Excluir "${name}"?`,
      days > 0 ? `Você pode restaurá-la por ${days} ${days === 1 ? 'dia' : 'dias'}.` : 'Não é possível desfazer.',
      shared && 'As pessoas com quem você a compartilhou não conseguem mais abri-la.',
    ]
      .filter(Boolean)
      .join(' '),
  deletedRow: (when, gone) => `excluída ${when}, some em ${dayOf(gone, 'pt-BR')}`,
  deletedOn: (at) => `Excluída em ${dayOf(at, 'pt-BR')}`,
  networksFailed: 'Não foi possível carregar suas redes.',
  openedHere: 'Abertas neste navegador',
  openedOn: (at) => `aberta em ${dayOf(at, 'pt-BR')}, por link`,
  onlyThisBrowser: 'Só este navegador conhece esta lista.',
  clearList: 'Limpar lista…',
  clearAsk: 'Limpar esta lista? As redes continuam existindo. Para abrir uma de novo, você precisa do link dela.',
  clear: 'Limpar',
  noNetworks: 'Nenhuma rede ainda.',
  browseGallery: 'Ver a galeria',
  nothingShared: 'Nada foi compartilhado com você ainda. Quando alguém compartilhar uma rede, abra o link e escolha Participar.',
  viewOnly: 'Só leitura',
  viewOnlyWhy: 'Você pode ver esta rede, mas não mudá-la. Para testar evidências, abra uma cópia.',
  teacherWhy: 'Esta é a cópia que um aluno fez do seu dever de casa. Você pode olhá-la; só o aluno pode mudá-la.',
  openCopy: 'Abrir uma cópia',
  nowEditor: 'Agora você pode editar esta rede.',
  nowViewer: 'Agora você só pode ver esta rede.',
  onlyWatch: 'Os outros só assistem',
  onlyWatchOff: 'Cada pessoa pode ver ou editar, conforme o link ou o papel dela.',
  onlyWatchOn: 'Agora só você pode mudar esta rede, mesmo que o link ou o papel de alguém diga Pode editar. Quando você desligar, cada pessoa volta a poder o que podia antes.',
  onlyWatchChip: 'Os outros só assistem',
  onlyWatchWhy: 'Ninguém mais pode mudar esta rede agora.',
  switchOff: 'Desligar',
  nowOnlyWatch: 'Agora os outros só assistem.',
  nowEditAgain: 'As pessoas podem editar de novo, conforme o link ou o papel delas.',
  nowNobodyEdits: 'Desligado. Ninguém mais pode editar ainda: seus links e pessoas só têm Pode ver.',
  letOnlyWatch: 'Deixar os outros só assistirem',
  letEditAgain: 'Liberar a edição',
  onlyWatchRow: 'os outros só assistem',
  watchOnlyWhy: 'Por enquanto você só pode assistir. Você poderá editar quando o dono da rede liberar a edição. Para testar evidências, abra uma cópia.',
  nowWatching: 'Por enquanto você só pode assistir. O dono da rede desligou a edição para todos.',
  editsAgain: 'Você pode editar esta rede de novo.',
  membersFull: 'Esta rede tem 200 participantes, o máximo possível. O link continua abrindo a rede.',
  linkBroken: 'Este link não funciona',
  linkBrokenWhy: 'Ele pode ter sido revogado, ou a data de fim já passou. Peça um novo a quem o enviou.',
  linkFull: 'Há pessoas demais com este link aberto. Tente de novo mais tarde ou peça um link novo.',
  goToStart: 'Ir para a página inicial',
  unreachable: 'Não foi possível falar com o servidor. Verifique sua conexão e tente de novo.',
  droppedEdits: (n) =>
    n === 1 ? '1 alteração guardada neste navegador não pôde ser feita.' : `${n} alterações guardadas neste navegador não puderam ser feitas.`,
  keptMade: 'Suas últimas alterações aqui não tinham sido salvas. Agora estão.',
  signedOutKept: (n) =>
    n === 1
      ? 'Sua sessão terminou. 1 alteração fica guardada neste navegador por 30 dias. Entre com a mesma conta para salvá-la.'
      : `Sua sessão terminou. ${n} alterações ficam guardadas neste navegador por 30 dias. Entre com a mesma conta para salvá-las.`,
  whyNot: { changed: 'alguém a mudou depois', 'too-large': 'grande demais para ser feita aqui de uma vez', needed: 'dependia de uma alteração que não foi feita' },
  wasDeleted: (node) => `${node} foi excluído`,
  lostEdits: (n) => (n === 1 ? '1 alteração pode não ter sido salva.' : `${n} alterações podem não ter sido salvas.`),
  show: 'Mostrar',
  hide: 'Ocultar',
  edits: {
    add_node: (a) => `Criar ${a.name}`,
    remove_node: (a) => `Remover ${a.name}`,
    rename_node: (a) => `Renomear ${a.name} para ${a.new_name}`,
    add_edge: (a) => `Criar o arco de ${a.from} para ${a.to}`,
    remove_edge: (a) => `Remover o arco de ${a.from} para ${a.to}`,
    set_states: (a) => `Definir os estados de ${a.name}`,
    set_cpt: (a) => `Definir a tabela de ${a.node}`,
    move_node: (a) => `Mover ${a.name}`,
    set_explanation: (a) => `Definir a explicação de ${a.name}`,
    set_hierarchy: () => 'Alterar as pastas',
    rename_network: (a) => `Renomear a rede para ${a.name}`,
    set_node_color: (a) => `Definir a cor de ${a.name}`,
    set_evidence: () => 'Informar evidências',
    clear_evidence: () => 'Limpar evidências',
  },
  tooFast: (seconds) => `Você está indo rápido demais. Tente de novo em ${seconds} s.`,
  guestNetworksHeading: 'As redes deste navegador',
};

export const accountMessages = { en, pt };
