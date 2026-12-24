import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { messagesFor } from '../i18n';
import { toggleTheme } from '../theme/theme';
import { NARROW, ROOMY, type BarGroup } from './MoreMenu';
import { TopBar } from './Shell';

let resized: Set<() => void>;
let matching: string[] = [];
/** A window as wide as a phone, a tablet or a desk's screen; a second call resizes it. */
function windowIs(size: 'phone' | 'tablet' | 'wide') {
  matching = { phone: [NARROW], tablet: [NARROW, ROOMY], wide: [ROOMY] }[size];
  if (!vi.isMockFunction(window.matchMedia)) {
    resized = new Set();
    vi.stubGlobal('matchMedia', vi.fn((query: string) => ({
      get matches() {
        return matching.includes(query);
      },
      addEventListener: (_: string, f: () => void) => resized.add(f),
      removeEventListener: (_: string, f: () => void) => resized.delete(f),
    })));
  }
  act(() => resized.forEach((f) => f()));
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
        exportHint="Without evidence."
        quick={<button type="button">Undo</button>}
        onShortcuts={() => {}}
      />,
    );

  it('puts everything behind one button on a narrow window, each command with its word', () => {
    windowIs('phone');
    bar([[{ items: [{ label: 'Undo' }] }]]);
    expect(screen.queryByRole('button', { name: 'Undo' })).toBeNull();
    open();
    expect(items()).toEqual(['Undo', 'File', 'Export', 'Dark theme', 'Help']);
  });

  it('keeps the whole bar on a wide window, and on a page without commands of its own', () => {
    windowIs('wide');
    bar([[{ items: [{ label: 'Undo' }] }]]);
    expect(screen.getByRole('button', { name: 'Undo' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'More' })).toBeNull();
    cleanup();
    windowIs('phone');
    bar(undefined);
    expect(screen.queryByRole('button', { name: 'More' })).toBeNull();
  });

  it('opens one folded list at a time, in place, and starts folded the next time', () => {
    windowIs('phone');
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
    windowIs('phone');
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

  it('keeps Undo in the bar of a tablet, and shows shortcuts there', () => {
    windowIs('tablet');
    bar([[{ items: [{ label: 'Find', shortcut: 'F2' }, { label: 'Undo', inBar: true }] }], [{ items: [{ label: 'Redo', inBar: true }] }]]);
    expect(screen.getByRole('button', { name: 'Undo' })).toBeTruthy();
    open();
    expect(items()).toEqual(['FindF2', 'File', 'Export', 'Dark theme', 'Help']);
    expect(screen.getAllByRole('separator')).toHaveLength(2); // none for the list that is empty now
  });

  it('says under Export what it saves', () => {
    windowIs('phone');
    bar([]);
    open();
    expect(screen.queryByText('Without evidence.')).toBeNull();
    fireEvent.click(screen.getByRole('menuitem', { name: 'Export' }));
    expect(screen.getByText('Without evidence.')).toBeTruthy();
  });

  it('offers the other theme, also after it was changed in the wide bar', () => {
    windowIs('wide');
    bar([]);
    fireEvent.click(screen.getByRole('button', { name: 'Dark theme' }));
    windowIs('phone');
    open();
    expect(items()).toContain('Light theme');
    fireEvent.click(screen.getByRole('menuitem', { name: 'Light theme' }));
    windowIs('wide');
    expect(screen.getByRole('button', { name: 'Dark theme' })).toBeTruthy();
    act(() => void toggleTheme()); // changed from anywhere else
    expect(screen.getByRole('button', { name: 'Light theme' })).toBeTruthy();
    act(() => void toggleTheme());
  });

  it('has its name in Portuguese', () => {
    windowIs('phone');
    bar([], 'pt');
    open('Mais');
    expect(items()).toEqual(['Arquivo', 'Exportar', 'Tema escuro', 'Ajuda']);
  });
});
