// The command palette (issue #905): ⌘K / Ctrl+K (or Ctrl+F, the desktop's find) opens it; typing
// finds nodes by name or description and lists what can be done to each, and the editor's other
// commands by name. Arrow keys move, Enter runs, Escape closes.

import { useEffect, useMemo, useRef, useState } from 'react';

import { WindowNotices } from '../account/WindowNotices';
import type { Messages } from '../i18n';
import { keys, search, type Command } from './commands';
import './palette.css';

export interface CommandPaletteProps {
  commands: Command[];
  messages: Messages;
  onClose: () => void;
}

export function CommandPalette({ commands, messages, onClose }: CommandPaletteProps) {
  const [query, setQuery] = useState('');
  const [active, setActive] = useState(0);
  const input = useRef<HTMLInputElement>(null);
  const list = useRef<HTMLUListElement>(null);
  const shown = useMemo(() => search(commands, query), [commands, query]);
  const current = Math.min(active, Math.max(shown.length - 1, 0));

  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    input.current?.focus();
    return () => opener?.focus?.();
  }, []);
  useEffect(() => {
    list.current?.querySelector('[aria-selected="true"]')?.scrollIntoView?.({ block: 'nearest' });
  }, [current]);

  const run = (command: Command | undefined) => {
    if (command) {
      onClose();
      command.run();
    }
  };

  return (
    <div className="ub-dialog-backdrop palette-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="ub-dialog palette" role="dialog" aria-modal="true" aria-label={messages.paletteLabel}>
        <input
          ref={input}
          className="palette-input"
          role="combobox"
          aria-expanded="true"
          aria-controls="palette-list"
          aria-activedescendant={shown.length ? `palette-${shown[current].id}` : undefined}
          aria-label={messages.paletteLabel}
          placeholder={messages.palettePlaceholder}
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setActive(0);
          }}
          onKeyDown={(e) => {
            if (e.key === 'ArrowDown') {
              e.preventDefault();
              setActive((current + 1) % Math.max(shown.length, 1));
            } else if (e.key === 'ArrowUp') {
              e.preventDefault();
              setActive((current - 1 + shown.length) % Math.max(shown.length, 1));
            } else if (e.key === 'Enter') {
              e.preventDefault();
              run(shown[current]);
            } else if (e.key === 'Escape') {
              e.preventDefault();
              e.stopPropagation();
              onClose();
            }
          }}
        />
        <ul ref={list} id="palette-list" className="palette-list" role="listbox" aria-label={messages.paletteLabel}>
          {shown.map((command, i) => {
            const groupStart = i === 0 || shown[i - 1].node !== command.node;
            return (
              <li
                key={command.id}
                id={`palette-${command.id}`}
                role="option"
                aria-selected={i === current}
                className={groupStart && command.node ? 'group-start' : undefined}
                onMouseMove={() => setActive(i)}
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => run(command)}
              >
                <span className="palette-label">
                  {command.node && <span className="palette-node">{command.node}</span>}
                  {command.label}
                  {command.node && command.description && groupStart && <span className="palette-description">{command.description}</span>}
                </span>
                {command.shortcut && <kbd>{keys(command.shortcut)}</kbd>}
              </li>
            );
          })}
        </ul>
        {shown.length === 0 && <p className="palette-empty">{messages.paletteNothing}</p>}
        <WindowNotices />
        <p className="palette-footer">{messages.paletteFooter}</p>
      </div>
    </div>
  );
}
