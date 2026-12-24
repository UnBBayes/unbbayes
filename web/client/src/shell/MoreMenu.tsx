// The top bar's "⋯" on a narrow window (issue #3645, docs/design/web-sign-in-ux.md §3): every command that has no room in
// the bar, each with its word.
import * as Menu from '@radix-ui/react-dropdown-menu';
import { Fragment, useState, useSyncExternalStore } from 'react';

import { VIEW_ONLY_WHY, type Explain } from '../account/ViewOnly';
import type { Messages } from '../i18n';
import { useAfterClose } from './afterClose';
import { Icon } from './Icon';
import { Tip } from './Tip';

/** Windows up to this width get the short bar: in Portuguese and signed in, the whole bar leaves no room for the network's name below it. */
export const NARROW = '(max-width: 1100px)';

/** One command of the bar: it does something, or it is a link. */
export interface BarCommand {
  label: string;
  onSelect?: () => void;
  href?: string;
  /** The link opens in a new tab. */
  newTab?: boolean;
  /** The link is a file to save. */
  download?: boolean;
  disabled?: boolean;
  /** Opens a dialog, which takes the focus. */
  opensDialog?: boolean;
  /** Set for a command the person may not use: choosing it says why (#1349). */
  explain?: Explain;
}

/** Commands that belong together. With a label they are folded under it, so the menu starts short. */
export interface BarGroup {
  label?: string;
  /** Under the label once it is open, for example with what somebody signed in. */
  note?: string;
  items: BarCommand[];
}

/** Whether the window is narrow; follows it when it is resized or turned. */
export function useNarrow(): boolean {
  return useSyncExternalStore(
    (changed) => {
      const query = typeof window.matchMedia === 'function' ? window.matchMedia(NARROW) : null;
      query?.addEventListener?.('change', changed);
      return () => query?.removeEventListener?.('change', changed);
    },
    () => typeof window.matchMedia === 'function' && window.matchMedia(NARROW).matches,
    () => false,
  );
}

/** The menu; the lists in `sections` are separated by a rule. */
export function MoreMenu({ messages, sections }: { messages: Messages; sections: BarGroup[][] }) {
  const menu = useAfterClose();
  const [open, setOpen] = useState<string | null>(null);

  const command = (item: BarCommand, inside: boolean) => {
    const className = `ub-menu-item${inside ? ' inside' : ''}`;
    if (item.href !== undefined) {
      return (
        <Menu.Item key={item.label} className={className} asChild>
          <a href={item.href} {...(item.newTab ? { target: '_blank', rel: 'noreferrer' } : {})} {...(item.download ? { download: true } : {})}>
            {item.label}
          </a>
        </Menu.Item>
      );
    }
    const { explain } = item;
    if (explain) {
      return (
        <Menu.Item
          key={item.label}
          className={`${className} off`}
          aria-disabled
          aria-describedby={VIEW_ONLY_WHY}
          onSelect={menu.later(() => menu.button.current && explain(menu.button.current))}
        >
          {item.label}
        </Menu.Item>
      );
    }
    const run = item.onSelect ?? (() => {});
    return (
      <Menu.Item key={item.label} className={className} disabled={item.disabled} onSelect={item.opensDialog ? menu.later(run) : run}>
        {item.label}
      </Menu.Item>
    );
  };

  const group = ({ label, note, items }: BarGroup) => {
    if (label === undefined) {
      return items.map((item) => command(item, false));
    }
    const shown = open === label;
    return (
      <Fragment key={label}>
        <Menu.Item
          className="ub-menu-item ub-menu-fold"
          aria-expanded={shown}
          onSelect={(event) => {
            event.preventDefault(); // the menu stays open
            setOpen(shown ? null : label);
          }}
        >
          {label}
          <span className="ub-caret" aria-hidden="true" />
        </Menu.Item>
        {shown && (
          <Menu.Group aria-label={label}>
            {note && <Menu.Label className="ub-menu-note">{note}</Menu.Label>}
            {items.map((item) => command(item, true))}
          </Menu.Group>
        )}
      </Fragment>
    );
  };

  return (
    <Menu.Root onOpenChange={() => setOpen(null)}>
      <Tip label={messages.moreMenu}>
        <Menu.Trigger ref={menu.button} className="ub-icon-button more-open" aria-label={messages.moreMenu}>
          <Icon name="bn-more" size={20} />
        </Menu.Trigger>
      </Tip>
      <Menu.Portal>
        <Menu.Content className="ub-menu more-menu" align="end" sideOffset={4} collisionPadding={8} onCloseAutoFocus={menu.onCloseAutoFocus}>
          {sections
            .filter((groups) => groups.length > 0)
            .map((groups, i) => (
              <Fragment key={i}>
                {i > 0 && <Menu.Separator className="ub-menu-separator" />}
                {groups.map((g, j) => (
                  <Fragment key={g.label ?? j}>{group(g)}</Fragment>
                ))}
              </Fragment>
            ))}
        </Menu.Content>
      </Menu.Portal>
    </Menu.Root>
  );
}
