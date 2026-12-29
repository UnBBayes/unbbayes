// The right end of the top bar (docs/design/web-sign-in-ux.md §1 and §6): "Sign in", or the account and its menu.

import * as Menu from '@radix-ui/react-dropdown-menu';

import type { Messages } from '../i18n';
import { leaveQuietly } from '../protocol/leaving';
import type { BarCommand, BarGroup } from '../shell/MoreMenu';
import { START_PAGE, signOut } from './account';
import { useAccount } from './AccountProvider';
import { TOKENS_PAGE } from './tokens';

const LONGEST_NAME = 16;

/** At most 16 characters, whole ones: an emoji is not cut in half. */
export function shortName(name: string): string {
  const letters = Array.from(name);
  return letters.length > LONGEST_NAME ? `${letters.slice(0, LONGEST_NAME - 1).join('').trimEnd()}…` : name;
}

/** The first letters of the first and the last word. */
export function initials(name: string): string {
  const words = name.trim().split(/\s+/).filter(Boolean);
  const chosen = words.length > 1 ? [words[0], words[words.length - 1]] : words;
  return chosen.map((w) => (Array.from(w ?? '')[0] ?? '').toUpperCase()).join('');
}

type Leave = (url: string) => void;
const goTo: Leave = (url) => location.assign(url);

/** What the account's menu has; null while nobody is signed in. */
function useSignedIn(messages: Messages, leave: Leave) {
  const { state, account, notify, privacyNotice } = useAccount();
  const words = messages.account;
  if (state !== 'on' || !account?.signedIn) {
    return null;
  }
  const out = () =>
    signOut(window.fetch).then(
      // the start page: the next person at this computer should not find the network on the screen
      () => {
        leaveQuietly();
        leave(START_PAGE);
      },
      () => notify({ text: words.signOutFailed, problem: true }),
    );
  const pages: BarCommand[] = [
    { label: words.myNetworks, href: `${START_PAGE}#home-networks` },
    { label: words.sharedWithMe, href: `${START_PAGE}#home-shared` },
    { label: words.accountPage, href: '/account' },
    { label: messages.tokens.title, href: TOKENS_PAGE },
  ];
  const rest: BarCommand[] = [
    { label: words.privacyNotice, href: privacyNotice ?? messages.privacyUrl, newTab: true },
    { label: words.signOut, onSelect: () => void out() },
  ];
  return {
    name: account.displayName ?? '',
    provider: account.providers.find((p) => p.id === account.provider)?.name ?? account.provider ?? '',
    pages,
    rest,
  };
}

/** "Sign in", or the account, for the "⋯" menu of a narrow window (#3645); null with sign-in off. */
export function useAccountMenu(messages: Messages, leave: Leave = goTo): BarGroup | null {
  const { state, openSignIn } = useAccount();
  const me = useSignedIn(messages, leave);
  if (state !== 'on') {
    return null;
  }
  return me
    ? { label: messages.account.menuLabel(shortName(me.name)), note: messages.account.signedInWith(me.provider), items: [...me.pages, ...me.rest] }
    : { items: [{ label: messages.account.signIn, onSelect: () => openSignIn(), opensDialog: true }] };
}

export function AccountControl({ messages, leave = goTo }: { messages: Messages; leave?: Leave }) {
  const { state, openSignIn } = useAccount();
  const me = useSignedIn(messages, leave);
  const words = messages.account;
  if (state !== 'on') {
    return null;
  }
  if (!me) {
    return (
      <button type="button" className="ub-button sign-in-open" onClick={() => openSignIn()}>
        {words.signIn}
      </button>
    );
  }
  const item = (command: BarCommand) =>
    command.href === undefined ? (
      <Menu.Item key={command.label} className="ub-menu-item" onSelect={command.onSelect}>
        {command.label}
      </Menu.Item>
    ) : (
      <Menu.Item key={command.label} className="ub-menu-item" asChild>
        <a href={command.href} {...(command.newTab ? { target: '_blank', rel: 'noreferrer' } : {})}>
          {command.label}
        </a>
      </Menu.Item>
    );
  return (
    <Menu.Root>
      <Menu.Trigger className="ub-button account-chip" aria-label={words.menuLabel(me.name)}>
        <span className="account-initials" aria-hidden="true">
          {initials(me.name)}
        </span>
        <span className="account-name">{shortName(me.name)}</span>
        <span className="ub-caret" aria-hidden="true" />
      </Menu.Trigger>
      <Menu.Portal>
        <Menu.Content className="ub-menu" align="end" sideOffset={4}>
          <Menu.Label className="account-menu-head">
            <strong>{me.name}</strong>
            <span>{words.signedInWith(me.provider)}</span>
          </Menu.Label>
          <Menu.Separator className="ub-menu-separator" />
          {me.pages.map(item)}
          <Menu.Separator className="ub-menu-separator" />
          {me.rest.map(item)}
        </Menu.Content>
      </Menu.Portal>
    </Menu.Root>
  );
}
