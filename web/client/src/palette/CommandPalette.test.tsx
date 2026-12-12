import { vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';

import { messagesFor } from '../i18n';
import { CommandPalette } from './CommandPalette';
import type { Command } from './commands';

describe('CommandPalette (#905)', () => {
  function open() {
    const layout = vi.fn();
    const goto = vi.fn();
    const onClose = vi.fn();
    const commands: Command[] = [
      { id: 'layout', label: 'Auto layout', node: null, shortcut: 'L', run: layout },
      { id: 'goto:Rain', label: 'Go to node', node: 'Rain', description: 'Did it rain?', run: goto },
      { id: 'goto:Sprinkler', label: 'Go to node', node: 'Sprinkler', run: () => {} },
    ];
    render(<CommandPalette commands={commands} messages={messagesFor('en')} onClose={onClose} />);
    return { layout, goto, onClose, input: screen.getByRole('combobox', { name: 'Command palette' }) };
  }

  it('lists the commands, runs the highlighted one with Enter and closes', () => {
    const { layout, onClose, input } = open();
    expect(document.activeElement).toBe(input);
    expect(screen.getAllByRole('option')).toHaveLength(1);
    expect(screen.getByRole('option', { name: /Auto layout/ }).getAttribute('aria-selected')).toBe('true');
    fireEvent.keyDown(input, { key: 'Enter' });
    expect(onClose).toHaveBeenCalled();
    expect(layout).toHaveBeenCalled();
  });

  it('finds a node by its description and moves with the arrow keys', () => {
    const { goto, input } = open();
    fireEvent.change(input, { target: { value: 'did it' } });
    expect(screen.getByRole('option').textContent).toContain('Did it rain?');
    fireEvent.change(input, { target: { value: 'go to' } });
    expect(screen.getAllByRole('option')).toHaveLength(2);
    fireEvent.keyDown(input, { key: 'ArrowDown' });
    fireEvent.keyDown(input, { key: 'ArrowDown' });
    // wraps around to the first
    expect(input.getAttribute('aria-activedescendant')).toBe('palette-goto:Rain');
    fireEvent.click(screen.getAllByRole('option')[0]);
    expect(goto).toHaveBeenCalled();
  });

  it('says when nothing matches, and closes with Escape', () => {
    const { input, onClose, layout } = open();
    fireEvent.change(input, { target: { value: 'zzz' } });
    expect(screen.getByText('No node or command matches.')).toBeTruthy();
    fireEvent.keyDown(input, { key: 'Enter' });
    expect(layout).not.toHaveBeenCalled();
    fireEvent.keyDown(input, { key: 'Escape' });
    expect(onClose).toHaveBeenCalled();
  });
});
