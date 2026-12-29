// The keyboard shortcuts (issue #905), from Help or with "?": the desktop's, with ⌘ on macOS.

import { useEffect, useRef } from 'react';

import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';
import { keys } from './commands';
import './palette.css';

/** Every shortcut of the editor, as "Mod+K" (⌘ on macOS, Ctrl elsewhere), with what it does. */
export function shortcutList(messages: Messages): [string, string][] {
  return [
    ['Mod+K', messages.paletteLabel],
    ['Mod+F', messages.shortcutFind],
    ['Mod+L', messages.shortcutFilter],
    ['Mod+R', messages.clearEvidence],
    ['Mod+Z', messages.undo],
    ['Mod+Shift+Z', messages.redo],
    ['Mod+A', messages.shortcutSelectAll],
    ['Mod+C', messages.shortcutCopy],
    ['Mod+X', messages.shortcutCut],
    ['Mod+V', messages.shortcutPaste],
    ['Mod+P', messages.printNetwork],
    ['F2', messages.renameNetwork],
    ['Delete', messages.shortcutDelete],
    ['← ↑ ↓ →', messages.shortcutMove],
    ['Shift+← ↑ ↓ →', messages.shortcutMoveFar],
    ['V', messages.toolSelect],
    ['N', messages.toolChance],
    ['D', messages.toolDecision],
    ['U', messages.toolUtility],
    ['L', messages.autoLayout],
    ['Escape', messages.shortcutEscape],
    ['Alt+click', messages.shortcutRuleOut],
    ['?', messages.shortcutsTitle],
  ];
}

export function ShortcutsDialog({ messages, onClose }: { messages: Messages; onClose: () => void }) {
  const close = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    close.current?.focus();
    return () => opener?.focus?.();
  }, []);
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="ub-dialog shortcuts"
        role="dialog"
        aria-modal="true"
        aria-labelledby="shortcuts-title"
        onKeyDown={(e) => {
          if (e.key === 'Escape') {
            e.stopPropagation();
            onClose();
          }
        }}
      >
        <h2 id="shortcuts-title">{messages.shortcutsTitle}</h2>
        <table className="shortcuts-table">
          <tbody>
            {shortcutList(messages).map(([shortcut, action]) => (
              <tr key={shortcut}>
                <td>
                  <kbd>{keys(shortcut)}</kbd>
                </td>
                <td>{action}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <WindowNotices />
        <div className="ub-dialog-buttons">
          <a className="ub-button" href={messages.userGuideUrl} target="_blank" rel="noreferrer">
            {messages.userGuide}
          </a>
          <span className="ub-spacer" />
          <button ref={close} type="button" className="ub-button primary" onClick={onClose}>
            {messages.close}
          </button>
        </div>
      </div>
    </div>
  );
}
