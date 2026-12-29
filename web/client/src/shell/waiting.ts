/**
 * For a side panel that is open while another one has its place (issue #3745). It stays mounted, so it comes back as it was, and it
 * is `visibility: hidden`, which Tab and a screen reader skip. `display: none` would lose how far its list was scrolled.
 */
export const waits = (waiting: boolean) => (waiting ? ({ 'data-waiting': '', style: { visibility: 'hidden' } } as const) : {});
