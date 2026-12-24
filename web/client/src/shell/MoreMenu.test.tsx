import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { NARROW, type BarGroup } from './MoreMenu';
import { TopBar } from './Shell';

/** A window that is narrow, or not. */
function windowIs(narrow: boolean) {
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: query === NARROW && narrow, addEventListener: () => {}, removeEventListener: () => {} }));
}
const open = (name = 'More') => fireEvent.keyDown(screen.getByRole('button', { name }), { key: 'Enter' });
const items = () => screen.getAllByRole('menuitem').map((i) => i.textContent);

describe('the short top bar (#3645)', () => {
  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  const bar = (commands: BarGroup[][] | undefined, locale: 'en' | 'pt' = 'en') =>
    render(
      <TopBar
        messages={messagesFor(locale)}
        title="Asia"
        actions={<button type="button">Undo</button>}
        commands={commands}
        fileItems={[{ label: 'New network', onSelect: () => {} }]}
        exports={[{ label: 'Export .net', href: '/x.net' }]}
        onShortcuts={() => {}}
      />,
    );

  it('puts everything behind one button on a narrow window, each command with its word', () => {
    windowIs(true);
    bar([[{ items: [{ label: 'Undo' }] }]]);
    expect(screen.queryByRole('button', { name: 'Undo' })).toBeNull();
    open();
    expect(items()).toEqual(['Undo', 'File', 'Export', 'Dark theme', 'Help']);
  });

  it('keeps the whole bar on a wide window, and on a page without commands of its own', () => {
    windowIs(false);
    bar([[{ items: [{ label: 'Undo' }] }]]);
    expect(screen.getByRole('button', { name: 'Undo' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'More' })).toBeNull();
    cleanup();
    windowIs(true);
    bar(undefined);
    expect(screen.queryByRole('button', { name: 'More' })).toBeNull();
  });

  it('opens one folded list at a time, in place, and starts folded the next time', () => {
    windowIs(true);
    bar([]);
    open();
    fireEvent.click(screen.getByRole('menuitem', { name: 'File' }));
    expect(items()).toEqual(['File', 'New network', 'Export', 'Dark theme', 'Help']);
    expect(screen.getByRole('menuitem', { name: 'File' }).getAttribute('aria-expanded')).toBe('true');
    fireEvent.click(screen.getByRole('menuitem', { name: 'Export' }));
    expect(items()).toEqual(['File', 'Export', 'Export .net', 'Dark theme', 'Help']);
    const link = screen.getByRole('menuitem', { name: 'Export .net' });
    expect([link.getAttribute('href'), link.hasAttribute('download')]).toEqual(['/x.net', true]);
    fireEvent.keyDown(screen.getByRole('menu'), { key: 'Escape' });
    open();
    expect(items()).toEqual(['File', 'Export', 'Dark theme', 'Help']);
  });

  it('runs a command, not one that is off, and says why somebody may not use one', async () => {
    windowIs(true);
    const [undo, redo, explain] = [vi.fn(), vi.fn(), vi.fn()];
    bar([[{ items: [{ label: 'Undo', onSelect: undo }, { label: 'Redo', onSelect: redo, disabled: true }, { label: 'Clear', onSelect: redo, explain }] }]]);
    open();
    fireEvent.click(screen.getByRole('menuitem', { name: 'Redo' }));
    fireEvent.click(screen.getByRole('menuitem', { name: 'Undo' }));
    expect(undo).toHaveBeenCalledOnce();
    open();
    fireEvent.click(screen.getByRole('menuitem', { name: 'Clear' }));
    // beside the button, which is still there once the menu has closed
    await vi.waitFor(() => expect(explain).toHaveBeenCalledWith(screen.getByRole('button', { name: 'More' })));
    expect(redo).not.toHaveBeenCalled();
  });

  it('has its name in Portuguese', () => {
    windowIs(true);
    bar([], 'pt');
    open('Mais');
    expect(items()).toEqual(['Arquivo', 'Exportar', 'Tema escuro', 'Ajuda']);
  });
});
