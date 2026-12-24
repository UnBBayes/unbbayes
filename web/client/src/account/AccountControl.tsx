// The right end of the top bar (docs/design/web-sign-in-ux.md §1 and §6): "Sign in", or the account and its menu.

import * as Menu from '@radix-ui/react-dropdown-menu';

import type { Messages } from '../i18n';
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

export function AccountControl({ messages, leave = (url) => location.assign(url) }: { messages: Messages; leave?: (url: string) => void }) {
  const { state, account, openSignIn, notify, privacyNotice } = useAccount();
  const words = messages.account;
  if (state !== 'on') {
    return null;
  }
  if (!account?.signedIn) {
    return (
      <button type="button" className="ub-button sign-in-open" onClick={() => openSignIn()}>
        {words.signIn}
      </button>
    );
  }
  const name = account.displayName ?? '';
  const provider = account.providers.find((p) => p.id === account.provider)?.name ?? account.provider ?? '';
  const out = () =>
    signOut(window.fetch).then(
      // the start page: the next person at this computer should not find the network on the screen
      () => leave(START_PAGE),
      () => notify({ text: words.signOutFailed, problem: true }),
    );
  return (
    <Menu.Root>
      <Menu.Trigger className="ub-button account-chip" aria-label={words.menuLabel(name)}>
        <span className="account-initials" aria-hidden="true">
          {initials(name)}
        </span>
        <span className="account-name">{shortName(name)}</span>
        <span className="ub-caret" aria-hidden="true" />
      </Menu.Trigger>
      <Menu.Portal>
        <Menu.Content className="ub-menu" align="end" sideOffset={4}>
          <Menu.Label className="account-menu-head">
            <strong>{name}</strong>
            <span>{words.signedInWith(provider)}</span>
          </Menu.Label>
          <Menu.Separator className="ub-menu-separator" />
          <Menu.Item className="ub-menu-item" asChild>
            <a href={`${START_PAGE}#home-networks`}>{words.myNetworks}</a>
          </Menu.Item>
          <Menu.Item className="ub-menu-item" asChild>
            <a href={`${START_PAGE}#home-shared`}>{words.sharedWithMe}</a>
          </Menu.Item>
          <Menu.Item className="ub-menu-item" asChild>
            <a href="/account">{words.accountPage}</a>
          </Menu.Item>
          <Menu.Item className="ub-menu-item" asChild>
            <a href={TOKENS_PAGE}>{messages.tokens.title}</a>
          </Menu.Item>
          <Menu.Separator className="ub-menu-separator" />
          <Menu.Item className="ub-menu-item" asChild>
            <a href={privacyNotice ?? messages.privacyUrl} target="_blank" rel="noreferrer">
              {words.privacyNotice}
            </a>
          </Menu.Item>
          <Menu.Item className="ub-menu-item" onSelect={() => void out()}>
            {words.signOut}
          </Menu.Item>
        </Menu.Content>
      </Menu.Portal>
    </Menu.Root>
  );
}
