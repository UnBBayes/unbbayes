import { act, fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';

import { Tip, TipProvider, ariaShortcut } from './Tip';

// Radix positions the tooltip with ResizeObserver, which jsdom lacks.
class NoResize {
  observe() {}
  unobserve() {}
  disconnect() {}
}

beforeAll(() => {
  globalThis.ResizeObserver = NoResize as unknown as typeof ResizeObserver;
});

describe('Tip (#1264)', () => {
  it('opens on keyboard focus with the label and the shortcut, and Esc hides it', () => {
    render(
      <Tip label="Undo" shortcut="Mod+Z">
        <button type="button" aria-label="Undo">
          ↶
        </button>
      </Tip>,
    );
    const button = screen.getByRole('button', { name: 'Undo' });
    expect(screen.queryByRole('tooltip')).toBeNull();

    act(() => button.focus());
    // jsdom's platform is not a Mac, so the shortcut reads Ctrl+Z
    expect(screen.getByRole('tooltip').textContent).toBe('UndoCtrl+Z');
    expect(button.getAttribute('aria-keyshortcuts')).toBe('Meta+Z Control+Z');

    fireEvent.keyDown(document.activeElement!, { key: 'Escape' });
    expect(screen.queryByRole('tooltip')).toBeNull();
  });

  it('keeps a button that can be disabled in the same element when it turns on or off', () => {
    function Toggle() {
      const [off, setOff] = useState(true);
      return (
        <>
          <Tip label="Redo">
            <button type="button" aria-label="Redo" disabled={off}>
              ↷
            </button>
          </Tip>
          <button type="button" onClick={() => setOff((o) => !o)}>
            toggle
          </button>
        </>
      );
    }
    render(
      <TipProvider>
        <Toggle />
      </TipProvider>,
    );
    const redo = screen.getByRole('button', { name: 'Redo' });
    // a disabled button gets no pointer events: the wrapper takes the hover for it
    expect(redo.parentElement!.classList.contains('ub-tip-wrap')).toBe(true);
    fireEvent.click(screen.getByRole('button', { name: 'toggle' }));
    expect(screen.getByRole('button', { name: 'Redo' })).toBe(redo);
    expect((redo as HTMLButtonElement).disabled).toBe(false);

    act(() => redo.focus());
    expect(screen.getByRole('tooltip').textContent).toBe('Redo');
  });

  it('writes shortcuts for aria-keyshortcuts with both platforms’ modifier', () => {
    expect(ariaShortcut('Mod+Shift+Z')).toBe('Meta+Shift+Z Control+Shift+Z');
    expect(ariaShortcut('F2')).toBe('F2');
  });
});
