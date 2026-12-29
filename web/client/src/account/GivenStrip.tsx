// The strip on a network that a deleted account gave to this one (issue #3825, docs/design/web-sign-in-ux.md §9). Nobody
// was asked first, so it stays until it is closed, and the close takes it off on every device.
import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';

export interface GivenStripProps {
  messages: Messages;
  onShare: () => void;
  onClose: () => void;
}

export function GivenStrip({ messages, onShare, onClose }: GivenStripProps) {
  const words = messages.account;
  return (
    <aside className="guest-banner shared-strip" aria-label={words.givenToYou}>
      <Icon name="info" />
      <p>
        {words.givenStrip}{' '}
        <button type="button" className="ub-button" onClick={onShare}>
          {words.share}
        </button>
      </p>
      <button type="button" className="ub-icon-button" aria-label={words.close} onClick={onClose}>
        <span aria-hidden="true">✕</span>
      </button>
    </aside>
  );
}
