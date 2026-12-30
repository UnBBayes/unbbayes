// The client side of the editing protocol (docs/design/web-platform.md, "How an edit flows";
// server: unbbayes.web.editing.EditingHandler). One NetworkStore follows one network over one
// WebSocket. It holds:
//   - the confirmed network: the server's `state`, then every accepted op in version order;
//   - this client's pending ops, shown at once in view() (optimistic apply) and rolled back
//     when the server rejects them;
//   - the latest beliefs, with the version they were computed for.
// It reconnects by itself with the last confirmed version and resends its pending ops with the
// same clientOpId, which the server answers with their first result instead of applying them
// twice.
// An edit without an answer when the page goes away is kept in this browser (unsent.ts, leaving.ts). When the network is
// opened here again, the store asks the server which of the kept edits it has and makes the others first (#3809).

import type { Shared } from '../account/sharing';
import { applyOp } from './reducers';
import { judge, touchedBy, type Lost } from './kept';
import { changedSince, footprint, inverseOf, leftOut, type Footprint, type Op } from './undo';
import type { BeliefsMessage, NetworkDoc, OpAnswer, OpError, OpMessage, ServerMessage, TableRow } from './types';
import { FIRST_MS, SILENT_MS, Silence } from './silence';
import { BROWSER, forgetAccount, isDeletedHere, KeptEdits, type Found, type Locks, type UnsentEdit } from './unsent';

/** The part of WebSocket the store uses, so tests can give it a fake. */
export interface SocketLike {
  send(data: string): void;
  close(code?: number, reason?: string): void;
  onopen: ((event: unknown) => void) | null;
  onmessage: ((event: { data: unknown }) => void) | null;
  onclose: ((event: { code: number; reason?: string }) => void) | null;
}

export interface StoreOptions {
  networkId: string;
  /** Who edits; shown to other clients and used by the server for resends. */
  author: string;
  /** The WebSocket URL for a version; by default ws(s)://<this host>/ws/networks/<id>?since=..&author=.. */
  url?: (since: number) => string;
  socketFactory?: (url: string) => SocketLike;
  /** A new client op id. */
  newId?: () => string;
  /** The browser's lock manager; null for none. */
  locks?: Locks | null;
  /** Milliseconds before reconnect attempt n (0, 1, ...). */
  reconnectDelay?: (attempt: number) => number;
  /** Milliseconds before an op answered `busy` is sent again. */
  busyRetryMs?: number;
  /** The network's owner token, if this browser keeps one (#1283): sent only with a rename that needs it (#2972). */
  ownerToken?: () => string | null;
}

export interface PendingOp {
  clientOpId: string;
  action: string;
  args: Record<string, unknown> | null;
  baseVersion: number;
}

/** An edit that could not be made, and why if the page knows: also too large to send, or in need of one that was not made (#3670). */
export interface DroppedEdit extends PendingOp {
  why?: Lost | 'too-large' | 'needed';
  /** It was made on this page just now, and the owner had switched editing off for everybody else (#3888). */
  refused?: true;
}

/** Changes that were too large to send, until the person has read it (#3670). */
export interface NotMade {
  kind: 'change' | 'undo';
  count: number;
  /** The change, if the person made others after it, so that they know which one it was. */
  change: PendingOp | null;
  /** How many later changes needed it and were not made either. */
  needed: number;
}

export interface Rejection {
  clientOpId: string;
  action: string;
  error: OpError;
}

export type StoreStatus = 'connecting' | 'ready' | 'closed';

/** The close code of a network deleted while open (EditingHandler.DELETED, #1261). */
export const NETWORK_DELETED = 4410;
/** Nobody is signed in on this connection, and the network is not open to everyone (#1349). */
export const SIGN_IN_NEEDED = 4401;
/** The reason of a 4401 when the account behind the connection was deleted (#3824). */
export const ACCOUNT_DELETED = 'account deleted';
/** The signed-in person may not open the network, or no longer (#1349). */
export const NO_ACCESS = 4403;

/** This person has as many editors open as one may; and all the people behind their address together have (#3592). */
export const TOO_MANY_OF_YOURS = 4429;
export const TOO_MANY_HERE = 4430;
/** The whole server has as many editors open as it may (#3592). */
export const SERVER_FULL = 4431;
const NO_ROOM: Record<number, Full> = { [TOO_MANY_OF_YOURS]: 'person', [TOO_MANY_HERE]: 'address', [SERVER_FULL]: 'server' };

/** The code of the answer to an edit or a question that is larger than the server takes; the page gives it itself (#3670). */
export const TOO_LARGE_TO_SEND = 'too_large_to_send';
/** The server closed the connection because a message was too large. It doesn't say which one. */
const MESSAGE_TOO_BIG = 1009;
/** The largest message, in characters, for a server that doesn't say its own limit in `ready`: 1 MiB is the default there. */
const DEFAULT_MAX_MESSAGE = 1_000_000;
/** An edit without an answer for longer than this shows in the status line, and the browser asks before the page goes (#3809). */
export const LATE_MS = 2000;
/** Edits kept for less than this are from a reload, and nothing is said once they are made. */
const JUST_NOW_MS = 60_000;
/** Room for what a message has besides the action and its arguments: the type, the id, the version and the owner token. */
const ENVELOPE = 300;

/** Whose limit of open editors keeps this one waiting: this person's, that of everybody at their address, or the server's. */
export type Full = 'person' | 'address' | 'server';

/**
 * Why the server ended the connection for good (#3075): the sign-in ended while editing; a browser that was not signed in
 * has no access, or no longer; the signed-in person has none; or their account was deleted (#3824).
 */
export type AccessEnd = 'signed-out' | 'unavailable' | 'no-access' | 'account-deleted';

/** One edit this tab made and can take back (or put back), and how it left the nodes it touched. */
interface Step {
  op: Op;
  /**
   * The op that takes it back; for a redo step, worked out again when it is redone. Null while an edit that this tab can't
   * take back waits for its answer: undo stops at it, and the server may send a way back (#3742).
   */
  inverse: Op | null;
  print: Footprint;
  clientOpId: string;
  /** What the server's way back leaves out, to send after it: folders, colours, explanations and findings. */
  leftOut: Op[];
  /** For a step without an inverse: the person already agreed that it can't be undone. */
  told?: boolean;
}

/**
 * The actions whose exact inverse the server returns with its answer (#1209, #1395): undo sends that
 * instead of the one this tab worked out before the edit, since the server's is made from the
 * network as it really was (table order, default-table marks, positions).
 */
const SERVER_INVERSE = new Set(['remove_edge', 'set_cpt', 'set_states', 'remove_node']);

/** How long a move with the keys waits for the next press (#4038): a key held down repeats within half a second. */
export const NUDGE_MS = 600;

/** The code of the server's answer to an edit by somebody who may not edit, or not now. */
const FORBIDDEN_ROLE = 'forbidden_role';

/** The action that names the network; the server may ask for the owner token with it. */
const RENAME = 'rename_network';

/** The nodes that an edit moves, to tell whether another one moves the same; null if it does anything else. */
function movedNodes(op: { action: string; args: Record<string, unknown> | null }): string | null {
  const ops = flatten({ action: op.action, args: op.args ?? {} });
  return ops.every((o) => o.action === 'move_node') ? JSON.stringify(ops.map((o) => o.args.name).sort()) : null;
}

/** The ops of a batch, or the op itself. */
function flatten(op: Op): Op[] {
  const calls = op.action === 'batch' ? op.args.actions : null;
  return Array.isArray(calls) ? (calls as Op[]) : [op];
}

/** {@code op} followed by {@code more}, as one batch (a batch's name is kept). */
function withAfter(op: Op, more: Op[]): Op {
  const { actions: _own, ...rest } = op.args as { actions?: unknown } & Record<string, unknown>;
  return { action: 'batch', args: { ...rest, actions: [...flatten(op), ...more] } };
}

/** How many edits a tab can take back. */
const UNDO_LIMIT = 200;

/**
 * What undo or redo could not do: nothing to take back, the step's edit still waits for the
 * service's answer, or someone changed a node it touches.
 */
export type UndoProblem = { kind: 'nothing' } | { kind: 'pending' } | { kind: 'changed'; node: string };

/** The undo and redo stacks as the UI needs them; a new object whenever any of it changes. */
export interface UndoCounts {
  undo: number;
  redo: number;
  /** False while the step undo would take back is still waiting for the service. */
  undoReady: boolean;
  redoReady: boolean;
  /** Goes up each time the server made an edit that can't be taken back, so that undo starts again after it. */
  resets: number;
}

interface Waiter {
  resolve: (answer: OpAnswer) => void;
}

/**
 * A new edit's id, 128 random bits: an edit is known by it alone, also among other people's (#2973). Browsers have
 * randomUUID only on https and localhost, and getRandomValues everywhere.
 */
export function defaultId(): string {
  if ('randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  const bytes = (crypto as Crypto).getRandomValues(new Uint8Array(16));
  return `op-${Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')}`;
}

/**
 * This page's random id, by which the server knows that a new connection takes the place of a silent one (#3809). Only in
 * memory and new at every load, so a duplicated tab has one of its own.
 */
const PAGE_ID = defaultId();
/** The page connects again at most this often because the browser says that the computer is online. */
const ONLINE_EVERY_MS = 10_000;

export class NetworkStore {
  status: StoreStatus = 'connecting';
  /** True once the server closed the connection because the network was deleted (#1261, code 4410). */
  deleted = false;

  /**
   * Set while the server has no room for this editor (#3592), from the second refusal on: a page that was reloaded can be
   * refused once, until the server sees that the old connection is gone. The store keeps trying, as after any lost one.
   */
  full: Full | null = null;
  /** True after a refusal for want of room, until the next `ready`. */
  private noRoomOnce = false;

  /** Set, with the status `closed`, once this browser may not edit the network any more (#3075). */
  ended: AccessEnd | null = null;
  /** True once the network opened again without the account whose sign-in ended (#3075). */
  signInEnded = false;
  /** Edits that could not be made: kept from before signing in again, or unanswered when the access ended (#3075). */
  dropped: DroppedEdit[] = [];
  /** The network as it was shown when each waiting edit was made; it goes away with the edit. */
  private madeOn = new WeakMap<PendingOp, NetworkDoc>();
  /** The waiting edits with what they touch, once it was worked out. */
  private readonly touched = new WeakMap<PendingOp, UnsentEdit>();
  /** When each waiting edit was made on this page, or taken up from what was kept. */
  private since = new WeakMap<PendingOp, number>();
  /** True from {@link LATE_MS} after an edit was made until none waits any more (#3809). */
  late = false;
  private lateTimer: ReturnType<typeof setTimeout> | null = null;
  /** Goes up when edits kept for longer than a reload takes were all made (#3809). */
  keptMade = 0;
  /** How many edits wait in this browser after the sign-in ended: for the account (#3376), or made without it (#3848). */
  keptCount = 0;
  /** How many edits were not sent when the account was deleted (#3824): there is nobody left to make them. */
  lostCount = 0;
  /** The account that signed in here, whose edits are kept if the sign-in ends; null if nobody did. */
  private account: string | null = null;
  /** False until the page knows whether somebody is signed in: until then it can't say for whom to keep an edit. */
  private identified = false;
  /** Edits made after the network opened again without the account: they are nobody's (#3809). */
  private readonly withoutAccount = new WeakSet<PendingOp>();
  /** What this page keeps in the browser, and what it took over from pages that are gone. */
  private readonly unsent: KeptEdits;
  /** Kept edits that are not made yet: the server has not said which of them it has, or this browser may not make them now. */
  private held: Found[] = [];
  /** The kept edits among the pending ones, by id. */
  private readonly fromBefore = new Map<string, Found>();
  /** The kept edits that are being made, to say so once all of them are. */
  private making: { ids: string[]; old: boolean; lost: boolean } | null = null;
  /** The waiting edit that takes in the next press of an arrow key, and isn't sent before (#4038). */
  private nudged: { id: string; timer: ReturnType<typeof setTimeout> } | null = null;
  /** While the store looks for kept edits and asks about them, new edits wait here: the kept ones were made before. */
  private sorting = false;
  /** Goes up whenever a search for kept edits is out of date. */
  private search = 0;
  /** The id of the question which kept edits the server has; null if none is open. */
  private question: string | null = null;
  /** True if the server answers that question. */
  private answersLogged = false;
  /** True from when the page goes away until it is back (Back can bring it back as it was). */
  private away = false;
  /** True after a 4401, until the next `ready`: the second in a row is final. */
  private refusedOnce = false;
  /** True if that 4401 said that the account was deleted. */
  private accountDeleted = false;

  /** True if the network is a guest's (#1348). */
  guest = false;

  /** True if it was made before accounts and nobody has claimed it (#1349). */
  legacy = false;
  /** When such a network stops opening by its link; null for no date. */
  linkEnds: string | null = null;

  /** Set if it is somebody else's private network, by a share link or joined (#1349). */
  shared: Shared | null = null;
  /** A deleted account gave this network to the one signed in, which has not closed the note about it yet (#3825). */
  given = false;
  /** A homework's teacher looking at a student's copy (#3892). */
  teacher = false;

  /** True if this browser may look at the network but not change it (#1349). */
  get viewOnly(): boolean {
    return this.shared?.role === 'viewer';
  }

  /** True while the owner has switched editing off for everybody else (#3888); not set for somebody who may only view anyway. */
  onlyOwnerEdits = false;
  /** Goes up each time the server says who may edit, so that an older answer can be told from it. */
  editingHeard = 0;

  /** True if this browser could edit if the owner had not switched editing off (#3888). */
  get watching(): boolean {
    return this.viewOnly && this.onlyOwnerEdits;
  }

  /**
   * The server did what the owner asked for. It also says so to every open page, and what it said after {@code heard}, the
   * value of {@link editingHeard} before the question, is newer than this answer.
   */
  editingSwitched(onlyOwner: boolean, heard: number): void {
    if (heard === this.editingHeard) {
      this.onlyOwnerEdits = onlyOwner;
      this.notify();
    }
  }

  /** True if the server lets only the holder of the network's owner token rename it (#2972). */
  private renameNeedsToken = false;

  /** Whether this browser may rename the network, so the editor offers only what the server accepts. */
  get canRename(): boolean {
    return !this.renameNeedsToken || this.options.ownerToken() !== null;
  }

  /** The network this store edits. */
  get networkId(): string {
    return this.options.networkId;
  }
  /** The network as the server has it; null until the first `state`. */
  confirmed: NetworkDoc | null = null;
  /** This client's ops the server has not answered yet, in the order they were made. */
  pending: PendingOp[] = [];
  beliefs: BeliefsMessage | null = null;
  /** The sizes of this tab's undo and redo stacks. */
  history: UndoCounts = { undo: 0, redo: 0, undoReady: false, redoReady: false, resets: 0 };
  private undoSteps: Step[] = [];
  private resets = 0;
  private redoSteps: Step[] = [];
  /**
   * The ids of the edits that undo sent. Its step in redoSteps can't say it, since the next edit empties that list (#3791).
   * An id is used once, so none has to be taken out.
   */
  private readonly undos = new Set<string>();
  /** What redo had before the latest edit, for when that edit is refused; null once anything else was done (#3742). */
  private redoBefore: { clientOpId: string; steps: Step[] } | null = null;
  /** Set while there is something to say about changes that were too large to send (#3670). */
  notMade: NotMade | null = null;
  /** The largest message the server takes, as far as the page knows. */
  private maxMessage = DEFAULT_MAX_MESSAGE;
  /** One less than the smallest message the server has refused as too large. */
  private refusedAbove = Infinity;
  /**
   * True after the server refused a message as too large without saying which: then the waiting ones are sent one at a
   * time, each after the answer to the one before, until the connection ends on the one it was or none is left.
   */
  private oneByOne = false;
  /** The id of the message sent alone on this connection. */
  private alone: string | null = null;
  /** The ids of the edits sent on this connection that have no answer yet. */
  private readonly onTheWay = new Set<string>();
  /** The last op the server rejected, for the UI to show with its hint. */
  lastRejection: Rejection | null = null;

  private readonly options: Required<Omit<StoreOptions, 'url' | 'socketFactory' | 'locks'>> & Pick<StoreOptions, 'url' | 'socketFactory'>;
  private socket: SocketLike | null = null;
  /** The pieces so far of a long message (#3809). */
  private pieces: string[] = [];
  private readonly silence = new Silence(() => this.comeBack());
  /** Something has come on this connection, so a network may be loading. */
  private begun = false;
  private onlineAt = -Infinity;
  private listening = false;
  private attempts = 0;
  private resyncing = false;
  private readonly waiters = new Map<string, Waiter>();
  /**
   * Reads of stale tables sent on the current connection: client op id to node name. A
   * connection that drops takes its reads with it, so this is emptied then and the tables
   * are read again on the next `ready`.
   */
  private readonly tableReads = new Map<string, string>();
  /** Reads made with read() and not answered yet; sent again on every `ready`. */
  private readonly reads = new Map<string, PendingOp>();
  private readonly listeners = new Set<() => void>();
  private cachedView: { confirmed: NetworkDoc | null; pending: PendingOp[]; view: NetworkDoc | null } | null = null;

  constructor(options: StoreOptions) {
    this.options = {
      newId: defaultId,
      reconnectDelay: (attempt) => Math.min(10_000, 500 * 2 ** attempt),
      busyRetryMs: 250,
      ownerToken: () => null,
      ...options,
    };
    this.unsent = new KeptEdits(options.networkId, defaultId(), options.locks);
  }

  // ----------------------------------------------------------------------------------------
  // API

  /** Opens the connection. */
  connect(): void {
    this.unsent.enter();
    this.listen(true);
    this.open(this.confirmed && !this.resyncing ? this.confirmed.version : 0);
  }

  /** Listens to the browser for as long as the store is open. */
  private listen(on: boolean): void {
    if (on !== this.listening) {
      this.listening = on;
      const change = on ? 'addEventListener' : 'removeEventListener';
      window[change]('online', this.online);
      document[change]('visibilitychange', this.shown);
    }
  }

  /** The computer is online again: the connection from before is most likely dead, though nothing says so. */
  private readonly online = () => {
    const loading = this.status === 'connecting' && this.socket !== null && this.begun;
    if (!loading && Date.now() - this.onlineAt >= ONLINE_EVERY_MS) {
      this.onlineAt = Date.now();
      this.comeBack();
    }
  };

  private readonly shown = () => {
    if (document.visibilityState === 'visible') {
      this.silence.look();
    }
  };

  /** Gives up a connection that went silent and opens a new one, as after a lost one. */
  private comeBack(): void {
    if (this.status !== 'closed') {
      this.open(this.confirmed && !this.resyncing ? this.confirmed.version : 0);
      this.notify();
    }
  }

  /** Closes the connection for good. */
  close(): void {
    this.endNudge();
    this.status = 'closed';
    this.listen(false);
    this.silence.stop();
    this.full = null; // it won't connect by itself any more
    this.detach()?.close(1000, 'closed by the client');
    this.stopSorting();
    this.unsent.release();
    this.tableReads.clear();
    this.reads.clear();
    // nothing will answer now: settle every edit and read still waiting
    const waiting = [...this.waiters.keys()];
    waiting.forEach((clientOpId) => this.settle(this.closedAnswer(clientOpId)));
    this.notify();
  }

  /**
   * Says whose sign-in this page has, by the account's id, or null if nobody is signed in. Edits this account made here and
   * could not send are made now (#3075). The first answer counts: signing in or changing account loads the page again.
   */
  signedInAs(account: string | null): void {
    if (this.identified) {
      return;
    }
    this.identified = true;
    this.account = account;
    if (account !== null && this.status === 'ready') {
      this.takeUpKept();
    } else if (this.ended === 'no-access' || this.deleted) {
      this.dropKept();
    }
    this.notify();
  }

  /** The person has read that a change was too large. */
  dismissNotMade(): void {
    this.notMade = null;
    this.notify();
  }

  /** The person has seen the edits that could not be made. */
  dismissDropped(): void {
    this.dropped = [];
    this.notify();
  }

  // ----------------------------------------------------------------------------------------
  // edits kept in this browser (#3075, #3376, #3809)

  /**
   * Looks for the edits that pages that are gone kept for whoever is here, and asks the server which of them it has. None of
   * the account's while the network is open without it: another tab may have kept them for it, and what is left here may refuse
   * them (review of #3338).
   */
  private takeUpKept(): void {
    const search = ++this.search;
    this.sorting = true;
    this.unsent.take(this.account !== null && !this.signInEnded ? [this.account, BROWSER] : [BROWSER], (found) => {
      this.held = [...this.held, ...found];
      if (search === this.search) {
        this.askWhichAreThere();
      }
    });
  }

  /** The connection ended, so the answer won't come: the next one asks again. */
  private stopSorting(): void {
    this.search++;
    this.sorting = false;
    this.question = null;
  }

  /** What the server has can't be told from how the network looks once the same thing was changed again, so the page asks. */
  private askWhichAreThere(): void {
    const ids = [...(this.viewOnly ? this.pending : []), ...this.held.map((k) => k.op)].map((op) => op.clientOpId);
    if (ids.length === 0 || !this.answersLogged) {
      this.cannotTell();
      return;
    }
    const question = `logged-${defaultId()}`;
    this.question = question;
    this.socket?.send(JSON.stringify({ type: 'logged', clientOpId: question, ids }));
  }

  /** There is nothing to ask, or no answer: the page doesn't guess, and the kept edits wait until the next connection. */
  private cannotTell(): void {
    this.stopSorting();
    if (this.viewOnly) {
      this.refuseOwn(this.pending);
    } else {
      this.sendEdits();
    }
    this.notify();
  }

  private toldWhichAreThere(answer: OpAnswer): void {
    if (answer.type === 'busy') {
      const { question, socket } = this;
      setTimeout(() => {
        if (question === this.question && socket === this.socket) {
          this.askWhichAreThere();
        }
      }, this.options.busyRetryMs);
      return;
    }
    const logged = (answer.result?.data as { logged?: string[] } | undefined)?.logged;
    if (answer.type !== 'accepted' || !Array.isArray(logged) || !this.confirmed) {
      this.cannotTell();
      return;
    }
    this.stopSorting();
    const there = new Set(logged);
    this.held = this.held.filter((k) => !there.has(k.op.clientOpId));
    if (this.viewOnly) {
      const mine = this.pending.filter((op) => !there.has(op.clientOpId));
      if (!this.watching) {
        this.dropHeld(); // else they wait until the owner lets people edit again (#3888)
      }
      this.refuseOwn(mine);
    } else {
      this.makeKept(this.confirmed);
      this.refuseTooLarge();
      this.sendEdits();
    }
  }

  /**
   * Puts the kept edits that may still be made before this page's own. One that would replace what somebody changed since is
   * listed instead (#3376), and one that somebody else made too is forgotten.
   */
  private makeKept(now: NetworkDoc): void {
    // as they were made, also when some were kept for the account and some for this browser
    const kept = [...this.held].sort((a, b) => a.at - b.at);
    this.held = [];
    const verdicts = judge(now, kept.map((k) => k.op));
    const again: PendingOp[] = [];
    const lost: DroppedEdit[] = [];
    kept.forEach((found, i) => {
      const { touched: _touched, ...op } = found.op;
      const verdict = verdicts[i];
      if (verdict === 'make') {
        again.push(op);
        this.since.set(op, Date.now());
        this.fromBefore.set(op.clientOpId, found);
      } else if (verdict !== 'there') {
        lost.push({ ...op, why: verdict });
      }
    });
    if (again.length > 0) {
      this.pending = [...again, ...this.pending];
      this.making = {
        ids: [...(this.making?.ids ?? []), ...again.map((op) => op.clientOpId)],
        old: !!this.making?.old || Date.now() - kept[0].at >= JUST_NOW_MS,
        lost: !!this.making?.lost,
      };
    }
    this.drop(lost);
  }

  /** Lists edits that can't be made. */
  private drop(edits: DroppedEdit[]): void {
    if (edits.length > 0) {
      this.dropped = [...this.dropped, ...edits];
      if (this.making) {
        this.making.lost = true;
      }
    }
  }

  /**
   * Lists the account's kept edits, which can't be made here any more. Those made without an account wait and are not listed:
   * the person here now may not be the one who made them.
   */
  private dropHeld(): void {
    const mine = this.held.filter((k) => k.owner !== BROWSER);
    this.held = this.held.filter((k) => k.owner === BROWSER);
    this.drop(mine.map(({ op: { touched: _touched, ...op } }) => op));
  }

  /**
   * None of the account's kept edits can be made any more: the network is gone, or closed to this account. If only a page
   * without the account was refused, they stay: the account may still have access.
   */
  private dropKept(): void {
    if (this.account !== null && (!this.signInEnded || this.deleted)) {
      this.dropHeld();
      this.unsent.take([this.account], (found) => {
        this.held = [...this.held, ...found];
        this.dropHeld();
        this.notify();
      });
    }
  }

  /**
   * The waiting edits that somebody made here without an account, before this page, go back to waiting in the browser. While
   * only the owner may edit, so do the account's (#3888).
   */
  private putBack(): void {
    const back = this.pending.filter((op) => {
      const kept = this.fromBefore.get(op.clientOpId);
      return kept && (kept.owner === BROWSER || this.watching);
    });
    if (back.length > 0) {
      this.held = [...this.held, ...back.map((op) => this.fromBefore.get(op.clientOpId)!)];
      this.pending = this.pending.filter((op) => !back.includes(op));
    }
    this.making = null;
  }

  /** Lists these edits, and stops showing any that waits as made. */
  private refuseOwn(edits: PendingOp[]): void {
    this.putBack();
    const own = edits.filter((op) => this.pending.includes(op));
    this.drop(this.watching ? own.map((op) => ({ ...op, refused: true })) : own);
    this.discard(this.pending);
  }

  /** No edit can be made any more, neither a kept one nor this page's own. */
  private dropAll(): void {
    this.dropKept();
    this.refuseOwn(this.pending);
  }

  /**
   * The account is gone, so nobody can make its edits here any more: they are counted, and not kept for a sign-in. Those made
   * after the network opened again without it are not the account's: they stay in the browser, and are still shown (#3848).
   */
  private loseAll(): void {
    this.putBack();
    const nobodys = this.pending.filter((op) => this.withoutAccount.has(op));
    const kept = this.unsent.put(BROWSER, nobodys.map((op) => this.withTouched(op))) ? nobodys : [];
    this.unsent.handOver(); // as for a sign-in that ended: this page never makes them
    if (this.account !== null) {
      forgetAccount(this.account);
    }
    const lost = this.pending.filter((op) => !kept.includes(op));
    this.lostCount = lost.length;
    this.keptCount = kept.length;
    this.discard(lost);
    this.pending = kept;
  }

  /** Stops showing the waiting edits as made, and answers those made on this page. */
  private discard(own: PendingOp[]): void {
    this.pending = [];
    // what was not made can't be taken back, should this browser be allowed to edit again
    if (this.watching) {
      this.forgetSteps(new Set(own.map((op) => op.clientOpId)));
    } else {
      this.undoSteps = [];
      this.redoSteps = [];
      this.redoBefore = null;
    }
    this.countSteps();
    own.forEach((op) => this.settle(this.closedAnswer(op.clientOpId)));
  }

  /**
   * These edits were not made: undo and redo go on without their steps. If the latest edit is one of them, redo has again
   * what it had before it (#3742).
   */
  private forgetSteps(ids: Set<string>): void {
    if (this.redoBefore && ids.has(this.redoBefore.clientOpId)) {
      this.redoSteps = this.redoBefore.steps;
      this.redoBefore = null;
    }
    const left = (steps: Step[]) => steps.filter((step) => !ids.has(step.clientOpId));
    this.undoSteps = left(this.undoSteps);
    this.redoSteps = left(this.redoSteps);
    if (this.redoBefore) {
      this.redoBefore = { ...this.redoBefore, steps: left(this.redoBefore.steps) };
    }
  }

  /** The edit was made. If there is still no way back, undo starts again after it, and the page says so (#3742). */
  private made(clientOpId: string): void {
    if (this.redoBefore?.clientOpId === clientOpId) {
      this.redoBefore = null;
    }
    const at = this.undoSteps.findIndex((step) => step.clientOpId === clientOpId);
    if (at >= 0 && this.undoSteps[at].inverse === null) {
      this.resets += this.undoSteps[at].told ? 0 : 1;
      this.undoSteps = this.undoSteps.slice(at + 1);
    }
  }

  /**
   * The edit with what it touches, to tell later whether somebody changed that (#3376). It is compared with the network the
   * person saw when making the edit: the one here now may have somebody's change already.
   */
  private withTouched(op: PendingOp): UnsentEdit {
    const known = this.touched.get(op);
    if (known) {
      return known;
    }
    const doc = this.madeOn.get(op);
    const step = doc && touchedBy(doc, op);
    const ret = step ? { ...op, touched: step.touched } : op;
    this.touched.set(op, ret);
    return ret;
  }

  /** Whether the waiting edit is the account's: made while it was signed in, here or on an earlier page. */
  private isAccounts(op: PendingOp): boolean {
    const before = this.fromBefore.get(op.clientOpId);
    return before ? before.owner !== BROWSER : this.account !== null && !this.withoutAccount.has(op);
  }

  /** Keeps this page's waiting edits in the browser. False if it can't: storage is off or full, or nobody knows yet for whom. */
  private keep(): boolean {
    const own = this.pending.filter((op) => !this.fromBefore.has(op.clientOpId));
    if (own.length === 0) {
      return true;
    }
    if (!this.identified) {
      return false;
    }
    const { account } = this;
    const put = (owner: string, ops: PendingOp[]) => this.unsent.put(owner, ops.map((op) => this.withTouched(op)));
    const forBrowser = put(BROWSER, own.filter((op) => !this.isAccounts(op)));
    return (account === null || put(account, own.filter((op) => this.isAccounts(op)))) && forBrowser;
  }

  /**
   * The page may be about to go away: keeps the waiting edits, and says whether the browser should ask first (#3809). It asks
   * if one has waited for long, since nobody else sees the edit until this browser opens the network again, or if they can't
   * be kept.
   */
  keepToLeave(): boolean {
    this.endNudge();
    if (this.pending.length === 0) {
      return false;
    }
    if (this.status === 'closed') {
      // the sign-in ended, and the strip has said what is kept; the account's is gone if it was deleted since (#3848)
      return this.keptCount === 0 || (this.account !== null && isDeletedHere(this.account) && this.pending.some((op) => this.isAccounts(op)));
    }
    return !this.keep() || Date.now() - this.oldest() >= LATE_MS;
  }

  /** The person stayed. If another page can't tell that this one is open, it must not find its edits. */
  stayed(): void {
    if (!this.unsent.tells && !this.away) {
      this.unsent.unkeepOwn();
    }
  }

  /** The page went into the background, where a phone may end it without a word. */
  hidden(): void {
    this.endNudge();
    if (this.status !== 'closed' && this.unsent.tells) {
      this.keep();
    }
  }

  /** The page goes away. From now on another one may make its edits. */
  left(): void {
    this.endNudge();
    if (this.status !== 'closed') {
      this.away = true;
      this.keep();
      this.unsent.release();
    }
  }

  /** Back brought the page back as it was: it goes on with its edits, but for those that another page has taken. */
  cameBack(): void {
    if (!this.away) {
      return;
    }
    this.unsent.comeBack((lost) => {
      this.away = false;
      const gone = this.pending.filter((op) => lost.has(op.clientOpId));
      this.held = this.held.filter((k) => !lost.has(k.op.clientOpId));
      this.pending = this.pending.filter((op) => !gone.includes(op));
      gone.forEach((op) => this.made(op.clientOpId)); // by the other page, whose answer this one doesn't get
      this.forgetSteps(lost);
      gone.forEach((op) => this.settle(this.closedAnswer(op.clientOpId)));
      this.stayed();
      this.sendEdits();
      this.notify();
    });
  }

  /** When the oldest waiting edit was made. */
  private oldest(): number {
    return Math.min(...this.pending.map((op) => this.since.get(op) ?? Date.now()));
  }

  /** After every change: forgets the kept edits that don't wait any more, and works out {@link late} and {@link keptMade}. */
  private followWaiting(): void {
    const waiting = new Set(this.pending.map((op) => op.clientOpId));
    this.held.forEach((k) => waiting.add(k.op.clientOpId));
    this.unsent.retain(waiting);
    [...this.fromBefore.keys()].filter((id) => !this.isPending(id)).forEach((id) => this.fromBefore.delete(id));
    if (this.making && !this.making.ids.some((id) => this.isPending(id))) {
      this.keptMade += this.making.old && !this.making.lost ? 1 : 0;
      this.making = null;
    }
    if (this.pending.length === 0 || this.status === 'closed') {
      this.late = false;
      clearTimeout(this.lateTimer ?? undefined);
      this.lateTimer = null;
    } else if (!this.late && this.lateTimer === null) {
      const left = LATE_MS - (Date.now() - this.oldest());
      this.late = left <= 0;
      this.lateTimer = this.late ? null : setTimeout(() => {
        this.lateTimer = null;
        this.notify();
      }, left);
    }
  }

  /**
   * Why the account's sign-in is over. A tab that was offline while the account was deleted hears only that nobody is signed
   * in, so it looks for the note of the page that deleted it (#3848). If the page went on without the account, and only edits
   * made since then wait, nothing of the account's is lost: they are kept, as after any sign-in that ended.
   */
  private signInGone(): AccessEnd {
    if (this.pending.some((op) => this.withoutAccount.has(op)) && !this.pending.some((op) => this.isAccounts(op))) {
      return 'signed-out';
    }
    return this.accountDeleted || (this.account !== null && isDeletedHere(this.account)) ? 'account-deleted' : 'signed-out';
  }

  /** Stops for good, since connecting again would be refused again. */
  private end(why: AccessEnd): void {
    this.ended = why;
    if (why === 'signed-out' && this.account !== null) {
      this.keptCount = this.keep() ? this.pending.length : 0;
      this.unsent.handOver(); // this page never makes them, and another one may open with the account first
    } else if (why === 'account-deleted') {
      this.loseAll();
    } else {
      this.dropAll();
    }
    this.close();
  }

  /** Calls {@code listener} after every change; returns a function that removes it. */
  subscribe(listener: () => void): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  /**
   * The network as this client should show it: the confirmed network with the pending ops
   * applied. A pending op the reducers cannot apply is left out until the server answers.
   * The same object is returned until something changes.
   */
  view(): NetworkDoc | null {
    const cached = this.cachedView;
    if (cached && cached.confirmed === this.confirmed && cached.pending === this.pending) {
      return cached.view;
    }
    let doc = this.confirmed;
    for (const op of this.pending) {
      if (doc) {
        const applied = applyOp(doc, op.action, op.args);
        if (applied.ok) {
          doc = applied.doc;
        }
      }
    }
    this.cachedView = { confirmed: this.confirmed, pending: this.pending, view: doc };
    return doc;
  }

  /** True when the beliefs were computed for an older network than the one shown. */
  beliefsStale(): boolean {
    return !this.beliefs || !this.confirmed || this.beliefs.version !== this.confirmed.version
      || this.pending.some((op) => op.clientOpId !== this.nudged?.id); // a place changes no belief
  }

  /**
   * Sends an edit. It shows in view() at once and resolves with the server's answer (accepted
   * or rejected; busy is retried). While disconnected it waits and is sent on reconnect.
   *
   * @param told the person already agreed that it can't be undone, so nothing says it again
   * @param id   its id, if the caller has to know it before
   */
  edit(action: string, args: Record<string, unknown> | null = null, told = false, id = this.options.newId()): Promise<OpAnswer> {
    if (this.nudged?.id !== id) {
      this.endNudge(); // the server gets the edits in the order they were made
    }
    if (this.ended || this.viewOnly) {
      return Promise.resolve(this.closedAnswer(this.options.newId()));
    }
    if (this.tooLarge({ action, args })) {
      // never sent, so undo and redo stay as they were
      this.addNotMade('change', null, 0);
      this.notify();
      return Promise.resolve(this.tooLargeAnswer(this.options.newId()));
    }
    const before = this.view();
    const { clientOpId, answer } = this.enqueue(action, args, id);
    const after = this.view();
    this.addStep({ action, args: args ?? {} }, before, after, clientOpId, told);
    this.redoBefore = { clientOpId, steps: this.redoSteps };
    this.redoSteps = [];
    this.countSteps();
    this.notify();
    return answer;
  }

  /**
   * Adds an edit that waits for its answer to what undo can take back. One without a way back is there too until the answer
   * comes, so that undo doesn't skip over it to an older one (#3742).
   */
  private addStep(op: Op, before: NetworkDoc | null, after: NetworkDoc | null, clientOpId: string, told = false): void {
    if (!before || !after) {
      return;
    }
    const own = inverseOf(before, op);
    const inverse = own && !this.tooLarge(own) ? own : null;
    if (own || after !== before) {
      const step: Step = { op, inverse, print: footprint(before, after), clientOpId, leftOut: leftOut(before, after, op), ...(inverse ? {} : { told }) };
      this.undoSteps = [...this.undoSteps, step].slice(-UNDO_LIMIT);
    }
  }

  /**
   * Like {@link edit}, for a move that goes on with the next press of an arrow key (#4038). It shows at once and is one of
   * the waiting edits, but it is sent only when no press has followed for {@link NUDGE_MS}, or before anything else is done.
   * Another move of the same nodes until then takes its place. So a row of presses is one edit and one step in undo.
   */
  nudge(action: string, args: Record<string, unknown>): void {
    const op = this.pending[this.pending.length - 1];
    if (!this.nudged || op?.clientOpId !== this.nudged.id || movedNodes(op) !== movedNodes({ action, args }) || this.tooLarge({ action, args })) {
      this.endNudge();
      const waiting = this.pending;
      const id = this.options.newId();
      this.nudged = { id, timer: setTimeout(() => this.endNudge(), NUDGE_MS) };
      void this.edit(action, args, false, id);
      if (this.pending === waiting) {
        this.endNudge(); // nothing was made
      }
      return;
    }
    clearTimeout(this.nudged.timer);
    this.nudged.timer = setTimeout(() => this.endNudge(), NUDGE_MS);
    const next: PendingOp = { ...op, action, args };
    this.since.set(next, Date.now());
    if (this.withoutAccount.has(op)) {
      this.withoutAccount.add(next);
    }
    const before = this.madeOn.get(op);
    if (before) {
      this.madeOn.set(next, before);
    }
    this.pending = [...this.pending.slice(0, -1), next];
    const after = this.view();
    this.undoSteps = this.undoSteps.map((step) =>
      step.clientOpId === op.clientOpId && before && after ? { ...step, op: { action, args }, print: footprint(before, after) } : step);
    this.notify();
  }

  /** The move with the keys is over: sends it. */
  private endNudge(): void {
    const { nudged } = this;
    if (nudged) {
      clearTimeout(nudged.timer);
      this.nudged = null;
      const op = this.pending.find((p) => p.clientOpId === nudged.id);
      if (op) {
        this.sendOp(op);
      }
      this.countSteps(); // from now on, undo waits for its answer
      this.notify();
    }
  }

  /**
   * Undo of a move with the keys that still waits for the next press: the server doesn't have it yet, so it is simply not
   * sent, and redo can make it.
   */
  private takeBackNudge(step: Step, now: NetworkDoc): void {
    clearTimeout(this.nudged!.timer);
    this.nudged = null;
    this.redoBefore = null;
    this.undoSteps = this.undoSteps.slice(0, -1);
    this.pending = this.pending.filter((op) => op.clientOpId !== step.clientOpId);
    this.redoSteps = [...this.redoSteps, { ...step, print: footprint(now, this.view()!) }];
    this.settle(this.closedAnswer(step.clientOpId));
    this.stayed();
    this.countSteps();
    this.notify();
  }

  /** Whether a message with this action would be larger than the server takes (#3670). */
  tooLarge(op: { action: string; args: Record<string, unknown> | null }): boolean {
    return this.sizeOf(op) > Math.min(this.maxMessage, this.refusedAbove);
  }

  private sizeOf({ action, args }: { action: string; args: Record<string, unknown> | null }): number {
    return JSON.stringify({ action, args }).length + ENVELOPE;
  }

  /** Whether the edit, made now, could not be undone because what takes it back is too large to send (#3670). */
  undoTooLarge(action: string, args: Record<string, unknown>): boolean {
    const now = this.view();
    const inverse = now ? inverseOf(now, { action, args }) : null;
    return inverse !== null && this.tooLarge(inverse);
  }

  /**
   * Takes back this tab's latest edit that is still on its undo stack, by sending its inverse as a
   * normal edit. Refused, and the step dropped, if someone else has changed a node it touched.
   */
  undo(): UndoProblem | null {
    const step = this.undoSteps[this.undoSteps.length - 1];
    const now = this.view();
    if (step && now && step.clientOpId === this.nudged?.id) {
      this.takeBackNudge(step, now);
      return null;
    }
    this.endNudge();
    if (!step || !now || this.viewOnly) {
      return { kind: 'nothing' };
    }
    if (this.isPending(step.clientOpId) || !step.inverse) {
      return { kind: 'pending' };
    }
    this.redoBefore = null;
    this.undoSteps = this.undoSteps.slice(0, -1);
    const node = changedSince(step.print, now);
    if (node !== null) {
      this.redoSteps = [];
      this.countSteps();
      this.notify();
      return { kind: 'changed', node };
    }
    if (this.tooLarge(step.inverse)) {
      // this step stays made, and undo must not skip over it to an older one
      this.undoSteps = [];
      this.addNotMade('undo', null, 0);
      this.countSteps();
      this.notify();
      return null;
    }
    const { clientOpId } = this.enqueue(step.inverse.action, step.inverse.args);
    this.undos.add(clientOpId);
    const after = this.view()!;
    this.redoSteps = [...this.redoSteps, { ...step, print: footprint(now, after), clientOpId }];
    this.countSteps();
    this.notify();
    return null;
  }

  /** Makes again the edit that undo took back last. Refused like undo. */
  redo(): UndoProblem | null {
    this.endNudge();
    const step = this.redoSteps[this.redoSteps.length - 1];
    const now = this.view();
    if (!step || !now || this.viewOnly) {
      return { kind: 'nothing' };
    }
    if (this.isPending(step.clientOpId)) {
      return { kind: 'pending' };
    }
    this.redoSteps = this.redoSteps.slice(0, -1);
    const node = changedSince(step.print, now);
    if (node !== null) {
      this.redoSteps = [];
      this.countSteps();
      this.notify();
      return { kind: 'changed', node };
    }
    if (this.tooLarge(step.op)) {
      // the other steps were made after this one
      this.redoSteps = [];
      this.addNotMade('change', null, 0);
      this.countSteps();
      this.notify();
      return null;
    }
    const { clientOpId } = this.enqueue(step.op.action, step.op.args);
    this.addStep(step.op, now, this.view(), clientOpId);
    this.countSteps();
    this.notify();
    return null;
  }

  private enqueue(action: string, args: Record<string, unknown> | null, id = this.options.newId()): { clientOpId: string; answer: Promise<OpAnswer> } {
    const op: PendingOp = { clientOpId: id, action, args, baseVersion: this.confirmed?.version ?? 0 };
    this.since.set(op, Date.now());
    if (this.signInEnded) {
      this.withoutAccount.add(op);
    }
    const seen = this.view();
    if (seen) {
      this.madeOn.set(op, seen);
    }
    this.pending = [...this.pending, op];
    const answer = this.wait(op.clientOpId);
    this.sendOp(op);
    return { clientOpId: op.clientOpId, answer };
  }

  private isPending(clientOpId: string): boolean {
    return this.pending.some((p) => p.clientOpId === clientOpId);
  }

  private countSteps(): void {
    const top = (steps: Step[]) => steps[steps.length - 1];
    const last = top(this.undoSteps);
    const next: UndoCounts = {
      undo: this.undoSteps.length,
      redo: this.redoSteps.length,
      // a move that waits for the next press of a key is taken back without the server (#4038)
      undoReady: !!last && (last.clientOpId === this.nudged?.id || !this.isPending(last.clientOpId)),
      redoReady: !!top(this.redoSteps) && !this.isPending(top(this.redoSteps).clientOpId),
      resets: this.resets,
    };
    const h = this.history;
    if (h.undo !== next.undo || h.redo !== next.redo || h.undoReady !== next.undoReady || h.redoReady !== next.redoReady || h.resets !== next.resets) {
      this.history = next;
    }
  }

  /** Runs a read-only action (query, get_cpt, ...) and resolves with the answer. */
  read(action: string, args: Record<string, unknown> | null = null): Promise<OpAnswer> {
    const clientOpId = `read-${this.options.newId()}`;
    if (this.status === 'closed') {
      return Promise.resolve(this.closedAnswer(clientOpId));
    }
    const op: PendingOp = { clientOpId, action, args, baseVersion: this.confirmed?.version ?? 0 };
    if (this.tooLarge(op)) {
      return Promise.resolve(this.tooLargeAnswer(clientOpId));
    }
    const answer = this.wait(clientOpId);
    this.reads.set(clientOpId, op);
    this.sendOp(op);
    return answer;
  }

  // ----------------------------------------------------------------------------------------
  // changes too large to send (#3670)

  private addNotMade(kind: NotMade['kind'], change: PendingOp | null, needed: number): void {
    const open = this.notMade;
    // one notice for all of them, until the person closes it
    this.notMade = open ? { kind: 'change', count: open.count + 1, change: null, needed: open.needed + needed } : { kind, count: 1, change, needed };
  }

  private tooLargeAnswer(clientOpId: string): OpAnswer {
    return { ...this.closedAnswer(clientOpId), error: { code: TOO_LARGE_TO_SEND, message: 'The message is larger than the server takes.', hint: null } };
  }

  /**
   * Takes back an edit that is shown as made but is too large for the server, with the later ones that can't be made
   * without it. Undo and redo then offer what the design says (#3670, part 3).
   */
  private refuse(op: PendingOp): void {
    let shown = this.confirmed;
    let left = this.confirmed;
    const needed: PendingOp[] = [];
    for (const p of this.pending) {
      const was = shown && applyOp(shown, p.action, p.args);
      shown = was?.ok ? was.doc : shown;
      if (p === op) {
        continue;
      }
      const is = left && applyOp(left, p.action, p.args);
      left = is?.ok ? is.doc : left;
      if (was?.ok && !is?.ok) {
        needed.push(p);
      }
    }
    const last = this.pending[this.pending.length - 1] === op;
    const gone = [op, ...needed];
    const undo = this.undos.has(op.clientOpId);
    // an undo that is not made leaves its change made, and undo must not skip over it to an older step
    const notUndone = this.pending.map((p) => gone.includes(p) && this.undos.has(p.clientOpId)).lastIndexOf(true);
    if (notUndone >= 0) {
      // the edits made after it keep their steps
      const later = new Set(this.pending.slice(notUndone + 1).map((p) => p.clientOpId));
      this.undoSteps = this.undoSteps.filter((step) => later.has(step.clientOpId));
    }
    if (!undo) {
      this.redoSteps = []; // unless the latest edit is one of them, see forgetSteps
    }
    this.forgetSteps(new Set(gone.map((p) => p.clientOpId)));
    this.pending = this.pending.filter((p) => !gone.includes(p));
    if (this.fromBefore.has(op.clientOpId)) {
      // the list of the kept edits says it, and there is no notice for the ones that needed it
      this.drop([{ ...op, why: 'too-large' }, ...needed.map((p) => ({ ...p, why: 'needed' as const }))]);
    } else {
      this.addNotMade(undo ? 'undo' : 'change', last || undo ? null : op, needed.length);
    }
    gone.forEach((p) => this.settle(this.tooLargeAnswer(p.clientOpId)));
  }

  /** Refuses what waits and is larger than the server takes, now that the page knows its limit, and what undo could not send. */
  private refuseTooLarge(): void {
    for (const op of this.pending) {
      if (this.isPending(op.clientOpId) && this.tooLarge(op)) {
        this.refuse(op);
      }
    }
    [...this.reads.values()].filter((op) => this.tooLarge(op)).forEach((op) => this.refuseRead(op));
    // a step that can't be sent, and those behind it
    const usable = (steps: Step[], sent: (s: Step) => Op | null) =>
      steps.slice(steps.map((s) => sent(s)).map((op) => op !== null && this.tooLarge(op)).lastIndexOf(true) + 1);
    this.undoSteps = usable(this.undoSteps, (s) => s.inverse);
    this.redoSteps = usable(this.redoSteps, (s) => s.op);
    if (this.redoBefore) {
      this.redoBefore = { ...this.redoBefore, steps: usable(this.redoBefore.steps, (s) => s.op) };
    }
  }

  private refuseRead(op: PendingOp): void {
    this.reads.delete(op.clientOpId);
    this.settle(this.tooLargeAnswer(op.clientOpId));
  }

  /** After the server closed the connection on a message that was too large: finds out which one it was. */
  private foundTooLarge(): void {
    const op = this.pending.find((p) => p.clientOpId === this.alone) ?? this.reads.get(this.alone ?? '');
    this.oneByOne = true;
    if (!op) {
      return; // several were on their way: they go one by one on the next connection
    }
    this.refusedAbove = Math.min(this.refusedAbove, this.sizeOf(op) - 1);
    this.refuseTooLarge();
  }

  /** Sends what the server has not answered; it answers a resend with its first result. */
  private sendWaiting(): void {
    this.takeUpKept(); // sends the edits, after the kept ones
    if (!this.oneByOne) {
      this.reads.forEach((op) => this.sendOp(op));
      this.readStaleTables();
    }
  }

  /** Sends the waiting edits, unless they have to wait for the kept ones; while messages go one by one, the next of any kind. */
  private sendEdits(): void {
    if (this.oneByOne) {
      this.sendNext();
    } else {
      // one that is on its way already gets its answer
      this.pending.filter((op) => !this.onTheWay.has(op.clientOpId)).forEach((op) => this.sendOp(op));
    }
  }

  private sendNext(): void {
    if (this.sorting || this.away || this.onTheWay.has(this.alone ?? '')) {
      return; // it goes on after that
    }
    const next = this.pending[0] ?? [...this.reads.values()][0];
    this.alone = next?.clientOpId ?? null;
    if (next) {
      this.sendOp(next);
    } else {
      this.oneByOne = false;
      this.readStaleTables();
    }
  }

  // ----------------------------------------------------------------------------------------
  // connection

  private url(since: number): string {
    if (this.options.url) {
      return this.options.url(since);
    }
    const { protocol, host } = window.location;
    const query = new URLSearchParams({ since: String(since), author: this.options.author, pieces: '1', page: PAGE_ID });
    return `${protocol === 'https:' ? 'wss' : 'ws'}://${host}/ws/networks/${encodeURIComponent(this.options.networkId)}?${query}`;
  }

  private open(since: number): void {
    this.detach()?.close(1000, 'reconnecting');
    this.stopSorting();
    this.tableReads.clear();
    this.alone = null;
    this.onTheWay.clear();
    this.status = 'connecting';
    this.pieces = [];
    this.begun = false;
    this.silence.heard();
    this.silence.allow(FIRST_MS);
    const socket = (this.options.socketFactory ?? ((url: string) => new WebSocket(url) as unknown as SocketLike))(this.url(since));
    this.socket = socket;
    socket.onmessage = (event) => {
      this.begun = true;
      this.silence.heard();
      this.receive(event.data);
    };
    socket.onclose = (event) => {
      if (this.socket !== socket || this.status === 'closed') {
        return;
      }
      if (event?.code === NETWORK_DELETED) {
        // deleted elsewhere: reconnecting would only find no network
        this.deleted = true;
        this.dropAll();
        this.close();
        return;
      }
      if (event?.code === NO_ACCESS) {
        this.end('no-access');
        return;
      }
      if (event?.code === SIGN_IN_NEEDED) {
        if (this.confirmed && !this.refusedOnce) {
          // the sign-in ended; a network anyone with the link may edit opens again without it, so try once
          this.refusedOnce = true;
          this.accountDeleted = event.reason === ACCOUNT_DELETED;
          // from the version it has, so that the replay tells which edits the server already has
          this.open(this.confirmed.version);
          this.notify();
          return;
        }
        // also for someone who never signed in, when a network open to anyone with the link was claimed (#3083)
        this.end(this.confirmed && (this.accountDeleted || this.account !== null) ? this.signInGone() : 'unavailable');
        return;
      }
      this.socket = null;
      this.silence.stop();
      this.stopSorting();
      this.tableReads.clear();
      this.status = 'connecting';
      if (event?.code === MESSAGE_TOO_BIG) {
        this.foundTooLarge();
      }
      const whose = NO_ROOM[event?.code] ?? null;
      this.full = this.noRoomOnce ? whose : null;
      this.noRoomOnce = whose !== null;
      const delay = this.options.reconnectDelay(this.attempts++);
      setTimeout(() => {
        if (this.status !== 'closed' && this.socket === null) {
          this.connect();
        }
      }, delay);
      this.notify();
    };
  }

  /** Connects again, to hear what this browser may do with the network now that it is the account's (#1349). */
  reconnect(): void {
    if (this.status !== 'closed') {
      this.open(this.confirmed?.version ?? 0);
      this.notify();
    }
  }

  /** Stops listening to the current socket and returns it. */
  private detach(): SocketLike | null {
    const socket = this.socket;
    if (socket) {
      socket.onmessage = null;
      socket.onclose = null;
      socket.onopen = null;
    }
    this.socket = null;
    return socket;
  }

  /** Starts again from the server's state: after a gap in versions or an op the reducers don't know. */
  private resync(): void {
    this.resyncing = true;
    this.open(0);
  }

  private sendOp(op: PendingOp): void {
    const waits = op.clientOpId === this.nudged?.id || ((this.sorting || this.away) && this.isPending(op.clientOpId));
    if (this.status === 'ready' && this.socket && !waits && (!this.oneByOne || op.clientOpId === this.alone)) {
      const token = this.renameNeedsToken && flatten({ action: op.action, args: op.args ?? {} }).some((o) => o.action === RENAME)
        ? this.options.ownerToken() : null;
      if (this.isPending(op.clientOpId)) {
        this.onTheWay.add(op.clientOpId);
      }
      this.socket.send(JSON.stringify({ type: 'op', ...op, ...(token ? { ownerToken: token } : {}) }));
    }
  }

  private wait(clientOpId: string): Promise<OpAnswer> {
    return new Promise((resolve) => this.waiters.set(clientOpId, { resolve }));
  }

  /** The answer every edit and read still waiting gets when the store is closed. */
  private closedAnswer(clientOpId: string): OpAnswer {
    return {
      type: 'rejected',
      networkId: this.options.networkId,
      version: this.confirmed?.version ?? 0,
      clientOpId,
      logged: false,
      duplicate: false,
      error: { code: 'closed', message: 'The connection was closed before the server answered.', hint: null },
    };
  }

  private settle(answer: OpAnswer): void {
    if (answer.clientOpId) {
      this.waiters.get(answer.clientOpId)?.resolve(answer);
      this.waiters.delete(answer.clientOpId);
    }
  }

  // ----------------------------------------------------------------------------------------
  // messages

  /**
   * Puts a long message together, which comes in pieces so that it also gets through a slow connection (#3809): each starts
   * with a `+`, or a `.` if it is the last one. The server sends more only as they are confirmed. An older server sends every
   * message whole, and a whole message starts with a `{`.
   *
   * @returns the whole message, or null while more is to come
   */
  private whole(text: string): string | null {
    const last = text.startsWith('.');
    if (!last && !text.startsWith('+')) {
      return text;
    }
    this.pieces.push(text.slice(1));
    this.keepsComing();
    this.socket?.send('{"type":"piece"}');
    if (!last) {
      return null;
    }
    const whole = this.pieces.join('');
    this.pieces = [];
    return whole;
  }

  /** This server sends small messages or pieces, so while it loads the network a shorter silence is too long. `ready` says how it goes on. */
  private keepsComing(): void {
    if (this.status === 'connecting') {
      this.silence.allow(SILENT_MS);
    }
  }

  private receive(data: unknown): void {
    const text = this.whole(String(data));
    if (text === null) {
      return;
    }
    let message: ServerMessage;
    try {
      message = JSON.parse(text) as ServerMessage;
    } catch {
      return;
    }
    switch (message.type) {
      case 'alive':
        this.keepsComing();
        return; // nothing to show
      case 'state': {
        const { type: _type, ...doc } = message;
        this.confirmed = doc;
        this.resyncing = false;
        break;
      }
      case 'ready':
        this.status = 'ready';
        this.full = null;
        this.noRoomOnce = false;
        this.renameNeedsToken = message.renameNeedsToken === true;
        this.guest = message.guest === true;
        this.legacy = message.legacy === true;
        this.linkEnds = message.linkEnds ?? null;
        this.shared = message.shared ?? null;
        this.given = message.given === true;
        this.teacher = message.teacher === true;
        this.onlyOwnerEdits = message.onlyOwnerEdits === true;
        this.editingHeard++;
        this.maxMessage = message.maxMessage ?? DEFAULT_MAX_MESSAGE;
        this.answersLogged = message.logged === true;
        this.silence.allow(message.alive === true ? SILENT_MS : null);
        this.attempts = 0;
        if (this.refusedOnce && this.account !== null) {
          this.signInEnded = true;
          if (message.shared?.role === 'viewer' && this.pending.length > 0) {
            // what is left is a link to look at it, which would refuse the edits: they wait for the account
            this.end(this.signInGone());
            break;
          }
        }
        this.refusedOnce = false;
        this.accountDeleted = false;
        if (!this.viewOnly) {
          this.refuseTooLarge();
        }
        this.sendWaiting();
        break;
      case 'editing':
        this.editingHeard++;
        this.nowEditing(message.onlyOwnerEdits === true, message.role);
        break;
      case 'op':
        this.remoteOp(message);
        break;
      case 'accepted':
      case 'rejected':
      case 'busy':
        this.answer(message);
        break;
      case 'beliefs':
        if (!this.beliefs || message.version >= this.beliefs.version) {
          this.beliefs = message;
        }
        break;
      default:
        break;
    }
    this.notify();
  }

  /** The new owner closed the note about the network that was given to them (#3825): off here, and on the server for every device. */
  closeGiven(fetcher: typeof fetch = fetch): void {
    this.given = false;
    this.notify();
    // if this fails the note comes back with the next connection
    void fetcher(`/api/networks/${encodeURIComponent(this.networkId)}/given`, { method: 'DELETE' }).catch(() => undefined);
  }

  /**
   * The owner switched editing off or on for everybody else (#3888). Edits on their way get their own answers: some were
   * made before the switch. Kept ones that can be made again now are.
   */
  private nowEditing(onlyOwner: boolean, role: string | undefined): void {
    const watched = this.watching;
    this.onlyOwnerEdits = onlyOwner;
    if (role !== undefined && this.shared) {
      this.shared = { ...this.shared, role };
    }
    if (this.watching) {
      this.endNudge();
    } else if (watched && !this.viewOnly) {
      this.refuseTooLarge();
      this.takeUpKept();
    }
  }

  /** An accepted op from another client, or one of this client's replayed after a reconnect. */
  private remoteOp(op: OpMessage): void {
    if (!this.confirmed || op.version <= this.confirmed.version) {
      this.dropPending(op);
      return;
    }
    if (op.version !== this.confirmed.version + 1) {
      this.resync();
      return;
    }
    if (!this.confirm(op.action, op.args, op.version)) {
      return;
    }
    this.dropPending(op);
  }

  /**
   * An op of this client's that comes back is not pending any more. It is known by its id alone, which is random: with
   * sign-in on the server logs it under an author of its own choosing (#2973).
   */
  private dropPending(op: OpMessage): void {
    if (this.isPending(op.clientOpId)) {
      this.pending = this.pending.filter((p) => p.clientOpId !== op.clientOpId);
      this.made(op.clientOpId); // its answer was lost, and with it any way back
    }
  }

  /** Applies an accepted op to the confirmed network; resyncs and returns false if it can't. */
  private confirm(action: string, args: Record<string, unknown> | null, version: number): boolean {
    const applied = applyOp(this.confirmed!, action, args);
    if (!applied.ok) {
      this.resync();
      return false;
    }
    this.confirmed = { ...applied.doc, version };
    if (applied.stale.length > 0) {
      this.readStaleTables();
    }
    return true;
  }

  private answer(answer: OpAnswer): void {
    const id = answer.clientOpId;
    if (id && id === this.question) {
      this.toldWhichAreThere(answer);
      return;
    }
    if (id && this.tableReads.has(id)) {
      this.tableRead(id, answer);
      return;
    }
    const op = this.pending.find((p) => p.clientOpId === id);
    if (id) {
      this.reads.delete(id);
      this.onTheWay.delete(id);
    }
    if (answer.type === 'busy') {
      if (op) {
        setTimeout(() => this.sendOp(op), this.options.busyRetryMs);
      } else {
        this.settle(answer);
        this.answered(id);
      }
      return;
    }
    if (op) {
      this.pending = this.pending.filter((p) => p !== op);
      const kept = this.fromBefore.get(op.clientOpId);
      // the owner may have switched editing off, or this person has another role: the next message says which (#3888)
      const mayNotNow = answer.type === 'rejected' && answer.error?.code === FORBIDDEN_ROLE && this.shared !== null;
      if (answer.type === 'accepted' && answer.logged && this.confirmed) {
        if (answer.version === this.confirmed.version + 1) {
          this.confirm(op.action, op.args, answer.version);
        } else if (answer.version > this.confirmed.version + 1) {
          this.resync();
        }
        // version <= confirmed: already in, from the state or a replay
      } else if (mayNotNow && kept) {
        this.held = [...this.held, kept];
        this.making = null;
      } else if (mayNotNow) {
        this.drop([{ ...op, refused: true }]);
      } else if (answer.type === 'rejected' && kept) {
        this.drop([op]);
      } else if (answer.type === 'rejected' && answer.error) {
        this.lastRejection = { clientOpId: op.clientOpId, action: op.action, error: answer.error };
      }
      if (answer.type === 'accepted') {
        this.adoptServerInverse(op, answer);
        this.made(op.clientOpId);
      } else {
        // a refused edit (or undo, or redo) never happened, so there is nothing to take back
        this.forgetSteps(new Set([op.clientOpId]));
      }
      this.countSteps();
    }
    this.settle(answer);
    this.answered(id);
  }

  /** While messages go one by one, sends the next when the one before has its answer. */
  private answered(id: string | null | undefined): void {
    if (this.oneByOne && id && id === this.alone) {
      this.sendNext();
    }
  }

  /**
   * Puts the inverse the server sent in place of the one worked out here, for the undo step of this
   * edit if it is still there (#1395). The local one stays when the server sent none, or one too large to send (#3670).
   * A step without a local one takes the server's for any action (#3742).
   */
  private adoptServerInverse({ clientOpId, action }: PendingOp, answer: OpAnswer): void {
    const inverse = answer.result?.inverse;
    if (!inverse || typeof inverse.action !== 'string' || !inverse.args) {
      return;
    }
    this.undoSteps = this.undoSteps.map((s) => {
      if (s.clientOpId !== clientOpId || (s.inverse && !SERVER_INVERSE.has(action))) {
        return s;
      }
      const theirs = s.leftOut.length > 0 ? withAfter(inverse, s.leftOut) : { action: inverse.action, args: inverse.args };
      return this.tooLarge(theirs) ? s : { ...s, inverse: theirs };
    });
  }

  // ----------------------------------------------------------------------------------------
  // stale tables

  /** Reads the table of every chance or utility node whose table is stale, unless a read is in flight. */
  private readStaleTables(): void {
    if (!this.confirmed || this.status !== 'ready' || this.oneByOne) {
      return;
    }
    const inFlight = new Set(this.tableReads.values());
    for (const n of this.confirmed.nodes) {
      if ((n.type === 'chance' || n.type === 'utility') && n.table === null && !inFlight.has(n.name)) {
        const clientOpId = `table-${this.options.newId()}`;
        this.tableReads.set(clientOpId, n.name);
        this.sendOp({ clientOpId, action: 'get_cpt', args: { node: n.name }, baseVersion: this.confirmed.version });
      }
    }
  }

  private tableRead(clientOpId: string, answer: OpAnswer): void {
    const name = this.tableReads.get(clientOpId)!;
    this.tableReads.delete(clientOpId);
    if (answer.type === 'busy') {
      setTimeout(() => this.readStaleTables(), this.options.busyRetryMs);
      return;
    }
    const data = answer.result?.data as { rows?: TableRow[]; defaultTable?: boolean } | undefined;
    const confirmed = this.confirmed;
    // the answer belongs to the version it was computed at; an op since then reads it again
    if (answer.type === 'accepted' && data?.rows && confirmed && answer.version === confirmed.version) {
      this.confirmed = {
        ...confirmed,
        nodes: confirmed.nodes.map((n) => (n.name === name && n.table === null ? { ...n, table: { rows: data.rows!, defaultTable: !!data.defaultTable } } : n)),
      };
    }
    this.readStaleTables();
  }

  private notify(): void {
    // a step becomes ready once its edit is answered
    this.countSteps();
    this.followWaiting();
    this.listeners.forEach((listener) => listener());
  }
}
