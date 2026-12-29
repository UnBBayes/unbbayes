// When the canvas may scroll by itself (issue #4378); that it does so, and stops, is in e2e/arrow-keys.e2e.ts.
import { render } from '@testing-library/react';
import { ReactFlowProvider, useReactFlowStoreApi } from '@xyflow/react';
import { expect, it } from 'vitest';

import { useScrollEnds } from './useScrollEnds';

function open() {
  let may = () => false;
  function Probe() {
    useScrollEnds();
    const store = useReactFlowStoreApi().optionsStore;
    may = () => store.getState().autoPanOnNodeDrag;
    return null;
  }
  const { unmount } = render(<ReactFlowProvider><Probe /></ReactFlowProvider>);
  /** Sends an event as the browser does, with what this one says besides its type. */
  const send = (type: string, more: object = {}) => {
    document.body.dispatchEvent(Object.assign(new Event(type, { bubbles: true }), more));
    return may();
  };
  return { send, unmount };
}

it('may scroll from a press until the mouse button is up', () => {
  const { send } = open();
  expect(send('pointerdown', { isPrimary: true })).toBe(true);
  expect(send('mouseup')).toBe(false);
  expect(send('pointerdown', { isPrimary: true }), 'the next drag').toBe(true);
});

it('ends with a second finger, and stays off until every finger is up and one comes down again', () => {
  const { send } = open();
  send('pointerdown', { isPrimary: true });
  expect(send('touchstart', { touches: [1] })).toBe(true);
  send('pointerdown', { isPrimary: false });
  expect(send('touchstart', { touches: [1, 2] })).toBe(false);
  expect(send('touchend', { touches: [1] })).toBe(false);
  expect(send('touchend', { touches: [] })).toBe(false);
  expect(send('pointerdown', { isPrimary: true })).toBe(true);
});

it.each(['touchend', 'touchcancel'])('ends with %s of the last finger', (type) => {
  const { send } = open();
  send('pointerdown', { isPrimary: true });
  expect(send(type, { touches: [] })).toBe(false);
});

it('listens no more once the canvas is gone', () => {
  const { send, unmount } = open();
  send('pointerdown', { isPrimary: true });
  unmount();
  expect(send('mouseup')).toBe(true);
});
