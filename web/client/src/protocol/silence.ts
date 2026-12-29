// Notices a connection that went silent without closing (issue #3809, section 5 of its design). A page can't see the pings of a
// WebSocket, so the server sends a small message every 20 seconds. The store says when a message came, and is told when
// nothing has come for too long.

/** How long a connection may be silent once the server sends small messages. Each connection adds up to SPREAD_MS. */
export const SILENT_MS = 45_000;
/** So that the pages of a class don't all come back at the same moment. */
export const SPREAD_MS = 5_000;
/** How long to wait for the first message: a server without small messages can need that long for a large network. */
export const FIRST_MS = 90_000;
/** A timer that comes later than this shows that the page or the computer slept, and messages may still wait to be read. */
export const LATE_MS = 5_000;

export class Silence {
  private heardAt = 0;
  private limit: number | null = null;
  private readonly spread = Math.random() * SPREAD_MS;
  private timer: ReturnType<typeof setTimeout> | undefined;

  /** @param silent called once when nothing has come for too long */
  constructor(private readonly silent: () => void) {}

  /** A connection begins, or something came on it. */
  heard(): void {
    this.heardAt = Date.now();
  }

  /** From now on this long a silence is too long; null while it doesn't count. */
  allow(limit: number | null): void {
    const next = limit === SILENT_MS ? limit + this.spread : limit;
    if (next !== this.limit) {
      this.limit = next;
      this.plan();
    }
  }

  /** The page is shown again: its timers may have slept, so it looks at once. */
  look(): void {
    if (this.limit !== null && this.left() <= 0) {
      this.letIn();
    }
  }

  stop(): void {
    clearTimeout(this.timer);
    this.limit = null;
  }

  private left(): number {
    return this.heardAt + (this.limit ?? 0) - Date.now();
  }

  /** Looks again when the silence would be too long. A message only moves `heardAt`, so that it costs no timer. */
  private plan(): void {
    clearTimeout(this.timer);
    if (this.limit === null) {
      return;
    }
    const due = Date.now() + Math.max(0, this.left());
    this.timer = setTimeout(() => {
      if (this.left() > 0) {
        this.plan();
      } else if (Date.now() - due > LATE_MS) {
        this.letIn();
      } else {
        this.end();
      }
    }, Math.max(0, this.left()));
  }

  /** Lets the messages in that came while the page slept, and then decides. However late this timer is, it decides. */
  private letIn(): void {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => (this.left() > 0 ? this.plan() : this.end()), LATE_MS);
  }

  private end(): void {
    this.stop();
    this.silent();
  }
}
