// Edits the server had not answered when their page was left or its sign-in ended (issues #3075 and #3809,
// docs/design/web-sign-in-ux.md §12): kept in this browser until the network is opened here again. They are kept per account,
// so that on a shared computer the next person neither sees them nor makes them, and for the browser if nobody was signed in.
//
// Each page writes to a place of its own, and holds a lock with the place's name for as long as it is open. Another page may
// take the edits only when it gets that lock, so two pages with the same network never both make or list one.

import type { Touched } from './kept';
import type { PendingOp } from './store';

const PREFIX = 'unbbayes.unsent.';
/** The notes of the accounts that were deleted in this browser: each has the account's id at the end, and when it was. */
const DELETED = 'unbbayes.deleted-account.';
/** Edits nobody came back for are forgotten after this long. */
export const UNSENT_KEPT_MS = 30 * 24 * 3600 * 1000;
/** Whose the edits are that somebody made without an account; no account's id looks like this. */
export const BROWSER = 'browser';

/** An edit, and what it touched as it looked before and after it (#3376): without that it is not made any more. */
export interface UnsentEdit extends PendingOp {
  touched?: Touched;
}

/** An edit and when it was kept, so that a later one does not make an older one stay longer. */
export interface Kept {
  at: number;
  op: UnsentEdit;
}

/** A kept edit, and whose it is: an account's id or {@link BROWSER}. */
export interface Found extends Kept {
  owner: string;
}

/** What is stored under the key and not too old. */
function read(storage: Storage, key: string, now: number): Kept[] {
  try {
    const kept: unknown = JSON.parse(storage.getItem(key) ?? '[]');
    return Array.isArray(kept)
      ? (kept as Kept[]).filter((k) => now - k?.at < UNSENT_KEPT_MS && typeof k.op?.clientOpId === 'string' && typeof k.op.action === 'string')
      : [];
  } catch {
    return [];
  }
}

function write(storage: Storage, key: string, kept: Kept[]): void {
  if (kept.length === 0) {
    storage.removeItem(key);
  } else {
    storage.setItem(key, JSON.stringify(kept));
  }
}

/**
 * Notes that the account was deleted, for tabs that were offline and heard nothing of it, and forgets what is kept for it
 * (#3848). Only for an account that the server has said is deleted: a wrong note would lose a living account's edits.
 */
export function accountWasDeleted(account: string): void {
  try {
    // before clearing, or another tab could keep an edit between the two
    localStorage.setItem(`${DELETED}${account}`, String(Date.now()));
  } catch {
    // storage off or full: such a tab takes it for a sign-in that ended
  }
  forgetAccount(account);
}

/** Whether this browser has a note that the account was deleted (#3848). */
export function isDeletedHere(account: string): boolean {
  try {
    return localStorage.getItem(`${DELETED}${account}`) !== null;
  } catch {
    return false; // storage off: nobody could note it
  }
}

/** Forgets everything kept for an account that was deleted (#3824). */
export function forgetAccount(account: string, storage: Storage = localStorage): void {
  try {
    Object.keys(storage).filter((k) => k.startsWith(`${PREFIX}${account}.`)).forEach((key) => storage.removeItem(key));
  } catch {
    // storage off: nothing was kept
  }
}

/**
 * Deletes everybody's edits that are too old, all those of accounts that were deleted here, and the notes of these accounts
 * once they are as old (#3848). The page does it whenever it starts, whoever is signed in.
 */
export function forgetExpired(storage: Storage = localStorage, now = Date.now()): void {
  try {
    Object.keys(storage).filter((k) => k.startsWith(DELETED)).forEach((note) => {
      // a tab that looked just before the note was written may have kept some since
      forgetAccount(note.slice(DELETED.length), storage);
      if (!(now - Number(storage.getItem(note)) < UNSENT_KEPT_MS)) {
        storage.removeItem(note);
      }
    });
    Object.keys(storage).filter((k) => k.startsWith(PREFIX)).forEach((key) => {
      const all = storage.getItem(key);
      const left = read(storage, key, now);
      // an open page may be writing its own place: touch only what has something to forget
      if (JSON.stringify(left) !== all) {
        write(storage, key, left);
      }
    });
  } catch {
    // storage off: nothing was kept
  }
}

/** The part of the browser's lock manager that is used here, so that tests can give it another. */
export interface Locks {
  request(name: string, options: { ifAvailable: true }, held: (lock: unknown) => Promise<void> | undefined): Promise<unknown>;
}

/** Null where a page can't tell whether another one is open: in an old browser, and over plain http. */
function browserLocks(): Locks | null {
  return (navigator as { locks?: Locks }).locks ?? null;
}

/** A place in the browser's storage that this page looks after: its own, or that of a page that is gone. */
interface Place {
  owner: string;
  /** The lock that says that a page looks after it. */
  lock: string;
  kept: Kept[];
}

/** One page's kept edits to its network: its own, and those it took over from pages that are gone. */
export class KeptEdits {
  /** By their keys in the storage. */
  private readonly places = new Map<string, Place>();
  /** The locks this page holds, each with what gives it back. */
  private readonly held = new Map<string, () => void>();
  /** Goes up when the page gives its locks back: one that it still waits for then is given back at once. */
  private stay = 0;
  /** The searches run one after the other, since each asks for locks that the one before may have got. */
  private searching: Promise<unknown> = Promise.resolve();
  private readonly ownLock: string;

  constructor(
    private readonly networkId: string,
    private readonly page: string,
    private readonly locks: Locks | null = browserLocks(),
  ) {
    this.ownLock = `${PREFIX}${networkId}.${page}`;
  }

  /** Whether another page can tell that this one is open. If not, nothing may be kept while it is. */
  get tells(): boolean {
    return this.locks !== null;
  }

  /** The page is open from now on. */
  enter(): void {
    if (this.locks) {
      void this.claim(this.ownLock);
    }
  }

  /** Whether this page has the lock now, or had it already. */
  private claim(name: string): Promise<boolean> {
    if (this.held.has(name)) {
      return Promise.resolve(true);
    }
    const stay = this.stay;
    return new Promise((resolve) => {
      this.locks!
        .request(name, { ifAvailable: true }, (lock) => {
          if (!lock || stay !== this.stay) {
            resolve(false);
            return undefined;
          }
          // held until this promise ends, or the page does
          return new Promise<void>((giveBack) => {
            this.held.set(name, giveBack);
            resolve(true);
          });
        })
        .catch(() => resolve(false));
    });
  }

  private ownKey(owner: string): string {
    return `${PREFIX}${owner}.${this.networkId}.${this.page}`;
  }

  /**
   * Keeps these edits of the page itself, in place of those it kept before. False if the browser does not store them, or if
   * their account was deleted (#3848).
   */
  put(owner: string, ops: UnsentEdit[], now = Date.now()): boolean {
    const key = this.ownKey(owner);
    if (ops.length === 0 && !this.places.has(key)) {
      return true;
    }
    if (ops.length > 0 && isDeletedHere(owner)) {
      this.store(key, []);
      this.places.delete(key);
      return false;
    }
    const kept = ops.map((op) => ({ at: now, op }));
    try {
      write(localStorage, key, kept);
    } catch {
      return false; // storage off or full: they are on this page only
    }
    this.places.set(key, { owner, lock: this.ownLock, kept });
    return true;
  }

  /** Forgets what the page kept of its own, which it still has. */
  unkeepOwn(): void {
    for (const [key, place] of this.places) {
      if (place.lock === this.ownLock) {
        this.store(key, []);
      }
    }
  }

  /** The kept edits this page looks after now, the oldest first. */
  private all(keys: string[]): Found[] {
    return keys.flatMap((key) => {
      const place = this.places.get(key);
      return place ? place.kept.map((k) => ({ ...k, owner: place.owner })) : [];
    }).sort((a, b) => a.at - b.at);
  }

  /** The keys of these people's edits to the network that this page doesn't look after yet, each with its lock. */
  private others(owners: string[]): { key: string; owner: string; lock: string }[] {
    try {
      const keys = Object.keys(localStorage).filter((key) => !this.places.has(key));
      return owners.filter((owner) => !isDeletedHere(owner)).flatMap((owner) => {
        // the page's name comes last; versions before Web 1.3.0 had one place for all pages, without it
        const all = `${PREFIX}${owner}.${this.networkId}`;
        return keys.filter((key) => key === all || key.startsWith(`${all}.`))
          .map((key) => ({ key, owner, lock: key === all ? key : `${PREFIX}${key.slice(PREFIX.length + owner.length + 1)}` }));
      });
    } catch {
      return []; // storage off: nothing was kept
    }
  }

  /**
   * Takes over what pages that are gone kept for these people, and hands it to {@code found}: at once if there is nothing or
   * the browser has no locks.
   */
  take(owners: string[], found: (kept: Found[]) => void): void {
    const others = this.others(owners);
    if (others.length === 0 || !this.locks) {
      this.look(others, found);
      return;
    }
    this.searching = this.searching.then(async () => {
      const free = [];
      for (const other of this.others(owners)) {
        if (await this.claim(other.lock)) {
          free.push(other);
        }
      }
      this.look(free, found);
    });
  }

  /** In one step with telling it, so that nothing looks like it is not wanted any more in between. */
  private look(places: { key: string; owner: string; lock: string }[], found: (kept: Found[]) => void): void {
    const now = Date.now();
    places.forEach(({ key, owner, lock }) => this.places.set(key, { owner, lock, kept: read(localStorage, key, now) }));
    found(this.all(places.map(({ key }) => key)));
  }

  /** Forgets every kept edit but these, which still wait. */
  retain(waiting: Set<string>): void {
    for (const [key, place] of this.places) {
      const left = place.kept.filter((k) => waiting.has(k.op.clientOpId));
      if (left.length < place.kept.length) {
        this.store(key, left);
      }
    }
  }

  /** Writes what is left in a place this page looks after; nothing for an account that was deleted (#3848). */
  private store(key: string, kept: Kept[]): void {
    const place = this.places.get(key);
    if (!place) {
      return;
    }
    try {
      write(localStorage, key, isDeletedHere(place.owner) ? [] : kept);
      place.kept = kept;
    } catch {
      // storage off: it goes after 30 days
    }
  }

  /** The page goes away, or gives its edits up: another page may take them from now on. */
  release(): void {
    this.stay++;
    this.held.forEach((giveBack) => giveBack());
    this.held.clear();
  }

  /** The page gives its edits up for good. */
  handOver(): void {
    this.release();
    this.places.clear();
  }

  /**
   * The page is back after {@link release}: tells {@code lost} which of its edits another page has taken meanwhile. Those of an
   * account that was deleted were cleared, not taken: the page still has them, to say how many weren't saved (#3848).
   */
  comeBack(lost: (ids: Set<string>) => void): void {
    const before = this.all([...this.places.keys()]).map((k) => k.op.clientOpId);
    const cleared = new Set<string>();
    const readAgain = (mine: (place: Place) => boolean) => {
      for (const [key, place] of this.places) {
        if (mine(place) && isDeletedHere(place.owner)) {
          place.kept.forEach((k) => cleared.add(k.op.clientOpId));
          this.places.delete(key);
        } else if (mine(place)) {
          place.kept = read(localStorage, key, Date.now());
        } else {
          this.places.delete(key);
        }
      }
      const still = new Set(this.all([...this.places.keys()]).map((k) => k.op.clientOpId));
      lost(new Set(before.filter((id) => !still.has(id) && !cleared.has(id))));
    };
    if (!this.locks) {
      readAgain(() => true);
      return;
    }
    const names = [...new Set([this.ownLock, ...[...this.places.values()].map((p) => p.lock)])];
    void Promise.all(names.map((name) => this.claim(name))).then((got) => readAgain((place) => got[names.indexOf(place.lock)]));
  }
}
