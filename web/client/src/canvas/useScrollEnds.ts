// The canvas scrolls by itself while a node is held at its edge, and has to stop with the drag (issue #4378).
import { useReactFlowStoreApi } from '@xyflow/react';
import { useEffect } from 'react';

/**
 * Ends that scrolling when nothing is held any more. React Flow does it only for a drag that ends as usual: after one that a
 * second finger ended, or whose node somebody else deleted meanwhile, it went on scrolling for ever. Its loop reads
 * `autoPanOnNodeDrag` before each step, so it is off from the end of one drag, or the second finger, to the next press. It is
 * set in React Flow's store and not as a property, since each click would draw the whole editor again.
 */
export function useScrollEnds(): void {
  const { setState } = useReactFlowStoreApi().optionsStore;
  useEffect(() => {
    const allow = (autoPanOnNodeDrag: boolean) => setState({ autoPanOnNodeDrag });
    const pressed = (event: PointerEvent) => event.isPrimary && allow(true);
    const released = () => allow(false);
    const touched = (event: TouchEvent) => event.touches.length > 1 && allow(false);
    const lifted = (event: TouchEvent) => event.touches.length === 0 && allow(false);
    // first of all, as a drag keeps its events from everybody after it
    const listeners = new AbortController();
    const options = { capture: true, passive: true, signal: listeners.signal };
    window.addEventListener('pointerdown', pressed, options);
    window.addEventListener('mouseup', released, options);
    window.addEventListener('touchstart', touched, options);
    window.addEventListener('touchend', lifted, options);
    window.addEventListener('touchcancel', lifted, options);
    return () => listeners.abort();
  }, [setState]);
}
