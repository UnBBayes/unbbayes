// The editor's app shell (issue #898, design docs/design/web-editor-ux.md): a top bar, a tool rail
// and a status bar around the canvas, in the desktop's colours and icons.

import * as Menu from '@radix-ui/react-dropdown-menu';
import { useEffect, useRef, useState, type ReactElement, type ReactNode } from 'react';

import { AccountControl, useAccountMenu } from '../account/AccountControl';
import { onlyExplains, type Explain } from '../account/ViewOnly';
import type { Messages } from '../i18n';
import { usePrivacy } from '../privacy/PrivacyProvider';
import { LICENCE_URL, SOURCE_URL } from '../privacy/SiteFooter';
import { ThemeToggle, useThemeSwitch } from '../theme/ThemeToggle';
import { useAfterClose } from './afterClose';
import { BrandMark } from './BrandMark';
import { Icon } from './Icon';
import { MoreMenu, NARROW, ROOMY, useWindow, type BarCommand, type BarGroup } from './MoreMenu';
import { Tip } from './Tip';

export interface TopBarProps {
  messages: Messages;
  /** The network's name, or the app's while it loads. Empty on a page that has its heading in its text. */
  title: string;
  /** Beside the title. */
  badge?: ReactNode;
  /** Buttons for the network shown, before the export menu. */
  actions?: ReactNode;
  /**
   * The same commands as `actions`, as lists for the "⋯" menu. With them, a narrow window gets the short bar (#3645); a
   * page without any has room for its few buttons.
   */
  commands?: BarGroup[][];
  /** The buttons of `actions` that the short bar keeps where it has room (Undo and Redo). */
  quick?: ReactNode;
  /** Export links; no menu while there is nothing to export. */
  exports?: ({ label: string; href: string } | { label: string; onSelect: () => void })[];
  exportHint?: string;
  /** Shares the network (#1349); it is given the button, to say beside it why somebody can't. */
  onShare?: (button: HTMLElement) => void;
  /** The words of that button, where it does something else than share (a gallery model's Copy link, #1339). */
  shareLabel?: string;
  /** Opens the keyboard shortcuts (#905); with it, Help is a menu with the user guide and them. */
  onShortcuts?: () => void;
  /** Where the logo and name lead (the start page, #1256); without it they are not a link. */
  homeHref?: string;
  /** The File menu's items (New network, Open a file…, #1256); no menu without any. */
  fileItems?: { label: string; onSelect: () => void; /** The item opens a dialog, which takes the focus. */ opensDialog?: boolean }[];
  /**
   * Makes the title editable in place (#1262): it is called with the trimmed new name when that
   * changed and is not empty. Without it the title is plain text (a closed network, the start page).
   */
  onRename?: (name: string) => void;
  /** True while the title is being edited; the parent holds it so F2 and the palette can start an edit. */
  renaming?: boolean;
  /** Starts or ends the edit. */
  onRenaming?: (renaming: boolean) => void;
}

/** Longest network name; the service's rename_network refuses longer ones. */
const MAX_NAME = 100;

/**
 * The network's name in the top bar, editable in place (#1262). Shown as a button; while renaming,
 * a field that starts with the whole name selected. Enter or leaving the field keeps the new name,
 * Esc drops it. One rename is one edit, so one undo step.
 */
function TitleEdit({ messages, title, renaming, onRenaming, onRename }: {
  messages: Messages;
  title: string;
  renaming: boolean;
  onRenaming: (renaming: boolean) => void;
  onRename: (name: string) => void;
}) {
  const [draft, setDraft] = useState(title);
  const input = useRef<HTMLInputElement>(null);
  // Enter ends the edit and then the field blurs: this keeps the second from renaming again
  const finished = useRef(false);
  useEffect(() => {
    if (renaming) {
      finished.current = false;
      setDraft(title);
      input.current?.focus();
      input.current?.select();
    }
    // the draft starts from the title when the edit begins, not each time the title changes
  }, [renaming]);
  if (!renaming) {
    return (
      <h1 className="ub-title">
        <Tip label={messages.renameNetworkHint}>
          <button
            type="button"
            className="ub-title-button"
            aria-label={`${messages.renameNetwork}: ${title}`}
            onClick={() => onRenaming(true)}
          >
            {title}
          </button>
        </Tip>
      </h1>
    );
  }
  const finish = (keep: boolean) => {
    if (finished.current) {
      return;
    }
    finished.current = true;
    const name = draft.trim();
    onRenaming(false);
    if (keep && name !== '' && name !== title) {
      onRename(name);
    }
  };
  return (
    <h1 className="ub-title">
      <input
        ref={input}
        className="ub-title-input"
        aria-label={messages.networkNameLabel}
        value={draft}
        maxLength={MAX_NAME}
        onChange={(event) => setDraft(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === 'Enter') {
            event.preventDefault();
            finish(true);
          } else if (event.key === 'Escape') {
            event.preventDefault();
            event.stopPropagation();
            finish(false);
          }
        }}
        onBlur={() => finish(true)}
      />
    </h1>
  );
}

export function TopBar({ messages, title, badge, actions, commands, quick, exports, exportHint, onShare, shareLabel = messages.account.share, onShortcuts, homeHref, fileItems, onRename, renaming = false, onRenaming }: TopBarProps) {
  const file = useAfterClose();
  const help = useAfterClose();
  const { notice, terms, showCookies } = usePrivacy();
  const theme = useThemeSwitch(messages);
  const accountMenu = useAccountMenu(messages);
  const short = useWindow(NARROW) && commands !== undefined;
  const roomy = useWindow(ROOMY);
  const guide = { label: messages.userGuide, href: messages.userGuideUrl, newTab: true };
  // the editor has no room for the site's footer (#3558): Help has its links, in both bars
  const site: BarCommand[] = notice
    ? [
        { label: messages.privacy.privacy, href: notice, newTab: true },
        { label: messages.privacy.cookies, onSelect: showCookies, opensDialog: true },
        ...(terms ? [{ label: messages.privacy.terms, href: terms, newTab: true }] : []),
        { label: messages.privacy.licence, href: LICENCE_URL, newTab: true },
        { label: messages.privacy.source, href: SOURCE_URL, newTab: true },
      ]
    : [];
  const share = onShare && (
    <Tip label={shareLabel}>
      <button type="button" className="ub-button share-open" aria-label={shareLabel} onClick={(event) => onShare(event.currentTarget)}>
        <Icon name="bn-share" />
        <span>{shareLabel}</span>
      </button>
    </Tip>
  );
  return (
    <header className={`ub-topbar${short ? ' short' : ''}`}>
      {homeHref ? (
        <Tip label={messages.backToStart}>
          <a className="ub-brand" href={homeHref} aria-label={messages.backToStart}>
            <BrandMark className="ub-logo" size={28} />
            <span className="ub-brand-name">{messages.title}</span>
          </a>
        </Tip>
      ) : (
        <BrandMark className="ub-logo" size={28} />
      )}
      {onRename && onRenaming ? (
        <TitleEdit messages={messages} title={title} renaming={renaming} onRenaming={onRenaming} onRename={onRename} />
      ) : (
        title && <h1 className="ub-title">{title}</h1>
      )}
      {badge}
      <div className="ub-spacer" />
      {short ? (
        <>
          {roomy && quick}
          {share}
          <MoreMenu
            messages={messages}
            sections={[
              ...commands,
              [
                ...(fileItems?.length ? [{ label: messages.fileMenu, items: fileItems }] : []),
                ...(exports?.length ? [{ label: messages.exportMenu, note: exportHint, items: exports.map((e) => ('href' in e ? { ...e, download: true } : e)) }] : []),
              ],
              [
                { items: [{ label: theme.label, onSelect: theme.change }] },
                onShortcuts
                  ? { label: messages.helpMenu, items: [guide, { label: messages.shortcutsTitle, onSelect: onShortcuts, opensDialog: true, shortcut: '?' }, ...site] }
                  : { items: [guide] },
              ],
              accountMenu ? [accountMenu] : [],
            ]}
          />
        </>
      ) : (
        <>
          {actions}
          {fileItems && fileItems.length > 0 && (
            <Menu.Root>
              <Menu.Trigger ref={file.button} className="ub-button">
                <Icon name="folder-open" />
                {messages.fileMenu}
                <span className="ub-caret" aria-hidden="true" />
              </Menu.Trigger>
              <Menu.Portal>
                <Menu.Content className="ub-menu" align="end" sideOffset={4} onCloseAutoFocus={file.onCloseAutoFocus}>
                  {fileItems.map((item) => (
                    <Menu.Item key={item.label} className="ub-menu-item" onSelect={item.opensDialog ? file.later(item.onSelect) : item.onSelect}>
                      {item.label}
                    </Menu.Item>
                  ))}
                </Menu.Content>
              </Menu.Portal>
            </Menu.Root>
          )}
          {exports && exports.length > 0 && (
            <Menu.Root>
              {wrapTip(
                exportHint,
                <Menu.Trigger className="ub-button">
                  <Icon name="save" />
                  {messages.exportMenu}
                  <span className="ub-caret" aria-hidden="true" />
                </Menu.Trigger>,
              )}
              <Menu.Portal>
                <Menu.Content className="ub-menu" align="end" sideOffset={4}>
                  {exports.map((e) =>
                    'href' in e ? (
                      <Menu.Item key={e.label} className="ub-menu-item" asChild>
                        <a href={e.href} download>
                          {e.label}
                        </a>
                      </Menu.Item>
                    ) : (
                      <Menu.Item key={e.label} className="ub-menu-item" onSelect={e.onSelect}>
                        {e.label}
                      </Menu.Item>
                    ),
                  )}
                </Menu.Content>
              </Menu.Portal>
            </Menu.Root>
          )}
          <span className="ub-separator" aria-hidden="true" />
          <ThemeToggle messages={messages} />
          {onShortcuts ? (
            <Menu.Root>
              <Tip label={messages.helpMenu}>
                <Menu.Trigger ref={help.button} className="ub-icon-button" aria-label={messages.helpMenu}>
                  <Icon name="circle-question-mark" />
                </Menu.Trigger>
              </Tip>
              <Menu.Portal>
                <Menu.Content className="ub-menu" align="end" sideOffset={4} onCloseAutoFocus={help.onCloseAutoFocus}>
                  <Menu.Item className="ub-menu-item" asChild>
                    <a href={messages.userGuideUrl} target="_blank" rel="noreferrer">
                      {messages.userGuide}
                    </a>
                  </Menu.Item>
                  <Menu.Item className="ub-menu-item" onSelect={help.later(onShortcuts)}>
                    {messages.shortcutsTitle}
                    <kbd>?</kbd>
                  </Menu.Item>
                  {site.length > 0 && <Menu.Separator className="ub-menu-separator" />}
                  {site.map((c) =>
                    c.onSelect ? (
                      <Menu.Item key={c.label} className="ub-menu-item" onSelect={help.later(c.onSelect)}>
                        {c.label}
                      </Menu.Item>
                    ) : (
                      <Menu.Item key={c.label} className="ub-menu-item" asChild>
                        <a href={c.href} target="_blank" rel="noreferrer">
                          {c.label}
                        </a>
                      </Menu.Item>
                    ),
                  )}
                </Menu.Content>
              </Menu.Portal>
            </Menu.Root>
          ) : (
            <Tip label={messages.userGuide}>
              <a className="ub-icon-button" href={messages.userGuideUrl} target="_blank" rel="noreferrer" aria-label={messages.userGuide}>
                <Icon name="circle-question-mark" />
              </a>
            </Tip>
          )}
          {share}
          <AccountControl messages={messages} />
        </>
      )}
    </header>
  );
}

/** A control with a tooltip when there is text for one, else the control alone. */
function wrapTip(label: string | undefined, control: ReactElement<{ disabled?: boolean }>) {
  return label ? <Tip label={label}>{control}</Tip> : control;
}

export interface RailTool {
  id: string;
  icon: string;
  label: string;
  active?: boolean;
  disabled?: boolean;
  /** Set for a tool the person may not use: a click says why (#1349). */
  explain?: Explain;
  onClick: () => void;
}

/** The vertical tool bar; groups are separated by a rule. */
export function ToolRail({ messages, groups }: { messages: Messages; groups: RailTool[][] }) {
  return (
    <nav className="ub-rail" aria-label={messages.toolsLabel}>
      {groups.map((group, i) => (
        <div className="ub-rail-group" key={i}>
          {group.map((tool) => (
            <Tip key={tool.id} label={tool.label} side="right">
              <button
                type="button"
                className={`ub-tool${tool.active ? ' active' : ''}`}
                data-tool={tool.id}
                aria-label={tool.label}
                aria-pressed={tool.active === undefined ? undefined : tool.active}
                disabled={tool.disabled}
                onClick={tool.onClick}
                {...(tool.explain && onlyExplains(tool.explain))}
              >
                <Icon name={tool.icon} size={18} />
              </button>
            </Tip>
          ))}
        </div>
      ))}
    </nav>
  );
}

export interface StatusBarProps {
  /** The connection, read out when it changes. */
  connection: string;
  connected: boolean;
  items: ReactNode[];
  /** A sentence after the items; in a narrow window it has a line of its own above them, and wraps (#3528). */
  note?: ReactNode;
  /** Shown at the right end. */
  trailing?: ReactNode;
}

export function StatusBar({ connection, connected, items, note, trailing }: StatusBarProps) {
  return (
    <footer className="ub-statusbar">
      {note && <p className="ub-status-note">{note}</p>}
      <div className="ub-status-line">
        <span className={`ub-connection${connected ? ' ok' : ''}`}>
          <span className="ub-dot" aria-hidden="true" />
          <span role="status">{connection}</span>
        </span>
        {items.map((item, i) => (item ? <span key={i}>{item}</span> : null))}
        <div className="ub-spacer" />
        {trailing}
      </div>
    </footer>
  );
}
