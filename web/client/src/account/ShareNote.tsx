// What `Share` says to somebody who can't share the network (issue #1349, docs/design/web-sign-in-ux.md §8, "Who can't share").
import { ownerToken } from '../api';
import type { Messages } from '../i18n';
import { useAccount } from './AccountProvider';
import { NoteBeside } from './NoteBeside';
import { copyText, longDay, type Shared } from './sharing';

export interface ShareNoteProps {
  messages: Messages;
  networkId: string;
  /** Set for somebody else's network; else it is one from before accounts. */
  shared: Shared | null;
  /** When a network from before accounts stops opening by its link; null for no date. */
  linkEnds: string | null;
  beside: HTMLElement;
  /** Asks whether to claim it. */
  onClaim: () => void;
  onClose: () => void;
}

export function ShareNote({ messages, networkId, shared, linkEnds, beside, onClaim, onClose }: ShareNoteProps) {
  const { account, openSignIn, notify } = useAccount();
  const words = messages.account;
  const note = { label: words.share, beside, onClose };
  if (shared) {
    return <NoteBeside {...note} text={words.onlyOwnerShares(shared.by ?? null)} />;
  }
  if (ownerToken(networkId) !== null) {
    const claim = () => {
      onClose();
      if (account?.signedIn) {
        onClaim();
      } else {
        openSignIn();
      }
    };
    return <NoteBeside {...note} text={words.claimToShare} button={{ label: account?.signedIn ? words.claim : words.signInToClaim, run: claim }} />;
  }
  const copy = async () => {
    const copied = await copyText(location.href);
    notify(copied ? { text: words.linkCopied(true) } : { text: words.copyRefused, problem: true });
    onClose();
  };
  return <NoteBeside {...note} text={words.addressOpens(linkEnds && longDay(linkEnds))} button={{ label: words.copyAddress, run: () => void copy() }} />;
}
