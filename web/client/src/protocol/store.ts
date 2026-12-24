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

import type { Shared } from '../account/sharing';
import { applyOp } from './reducers';
import { judge, touchedBy, type Lost } from './kept';
import { changedSince, footprint, inverseOf, type Footprint, type Op } from './undo';
import type { BeliefsMessage, NetworkDoc, OpAnswer, OpError, OpMessage, ServerMessage, TableRow } from './types';
import { forgetAccount, forgetUnsent, keepUnsent, unsentEdits, type UnsentEdit } from './unsent';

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
  /** The op that takes it back; for a redo step, worked out again when it is redone. */
  inverse: Op;
  print: Footprint;
  clientOpId: string;
}

/**
 * The actions whose exact inverse the server returns with its answer (#1209, #1395): undo sends that
 * instead of the one this tab worked out before the edit, since the server's is made from the
 * network as it really was (table order, default-table marks, positions).
 */
const SERVER_INVERSE = new Set(['remove_edge', 'set_cpt', 'set_states', 'remove_node']);

/** The action that names the network; the server may ask for the owner token with it. */
const RENAME = 'rename_network';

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
  /** Goes up each time an edit that can't be taken back emptied the undo stack. */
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
  /** How many edits wait in this browser for the account whose sign-in ended (#3376). */
  keptCount = 0;
  /** How many edits were not sent when the account was deleted (#3824): there is nobody left to make them. */
  lostCount = 0;
  /** The account that signed in here, whose edits are kept if the sign-in ends. */
  private account: string | null = null;
  /** The ids of the kept edits sent again and not answered yet. */
  private readonly kept = new Set<string>();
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

  /** True if this browser may look at the network but not change it (#1349). */
  get viewOnly(): boolean {
    return this.shared?.role === 'viewer';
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
  /** The last op the server rejected, for the UI to show with its hint. */
  lastRejection: Rejection | null = null;

  private readonly options: Required<Omit<StoreOptions, 'url' | 'socketFactory'>> & Pick<StoreOptions, 'url' | 'socketFactory'>;
  private socket: SocketLike | null = null;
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
  }

  // ----------------------------------------------------------------------------------------
  // API

  /** Opens the connection. */
  connect(): void {
    this.open(this.confirmed && !this.resyncing ? this.confirmed.version : 0);
  }

  /** Closes the connection for good. */
  close(): void {
    this.status = 'closed';
    this.full = null; // it won't connect by itself any more
    this.detach()?.close(1000, 'closed by the client');
    this.tableReads.clear();
    this.reads.clear();
    // nothing will answer now: settle every edit and read still waiting
    const waiting = [...this.waiters.keys()];
    waiting.forEach((clientOpId) => this.settle(this.closedAnswer(clientOpId)));
    this.notify();
  }

  /**
   * Says whose sign-in this page has, by the account's id. Edits this account made here and could not send are made now
   * (#3075). The first one counts: signing in or changing account loads the page again.
   */
  signedInAs(account: string): void {
    if (this.account !== null) {
      return;
    }
    this.account = account;
    if (this.status === 'ready' && this.viewOnly) {
      this.dropKept();
    } else if (this.status === 'ready') {
      const again = this.takeUpKept();
      this.refuseTooLarge();
      again.filter((op) => this.isPending(op.clientOpId)).forEach((op) => this.sendOp(op));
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

  /**
   * Puts the kept edits that may still be made before this page's own, and returns them. One that would replace what
   * somebody changed since is listed instead (#3376), and one the network already has is forgotten. None while the network is open without the account:
   * another tab may have kept them for it, and what is left here may refuse them (review of #3338).
   */
  private takeUpKept(): PendingOp[] {
    if (this.account === null || this.signInEnded || !this.confirmed) {
      return [];
    }
    const edits = unsentEdits(this.account, this.options.networkId).filter((op) => !this.isPending(op.clientOpId));
    const verdicts = judge(this.confirmed, edits);
    const again: PendingOp[] = [];
    edits.forEach(({ touched: _touched, ...op }, i) => {
      const verdict = verdicts[i];
      if (verdict === 'make') {
        again.push(op);
        return;
      }
      this.forgetKept(op.clientOpId);
      if (verdict !== 'there') {
        this.dropped = [...this.dropped, { ...op, why: verdict }];
      }
    });
    again.forEach((op) => this.kept.add(op.clientOpId));
    this.pending = again.length > 0 ? [...again, ...this.pending] : this.pending;
    return again;
  }

  /**
   * None of the kept edits can be made any more: the network is gone, or closed to this account. If only a page without
   * the account was refused, they stay: the account may still have access.
   */
  private dropKept(): void {
    if (this.account !== null && (!this.signInEnded || this.deleted)) {
      const lost = unsentEdits(this.account, this.options.networkId);
      this.dropped = [...this.dropped, ...lost];
      lost.forEach((op) => this.forgetKept(op.clientOpId));
    }
  }

  /** No edit can be made any more, neither a kept one nor this page's own: lists them, and stops showing them as made. */
  private dropAll(): void {
    const own = this.pending.filter((op) => !this.kept.has(op.clientOpId));
    this.dropKept();
    this.dropped = [...this.dropped, ...own];
    this.discard(own);
  }

  /** The account is gone, so nobody can make its edits here any more: they are counted, and not kept for a sign-in. */
  private loseAll(): void {
    this.lostCount = this.pending.length;
    if (this.account !== null) {
      forgetAccount(this.account);
    }
    this.kept.clear();
    this.discard(this.pending);
  }

  /** Stops showing the waiting edits as made, and answers those made on this page. */
  private discard(own: PendingOp[]): void {
    this.pending = [];
    // what was not made can't be taken back, should this browser be allowed to edit again
    this.undoSteps = [];
    this.redoSteps = [];
    this.countSteps();
    own.forEach((op) => this.settle(this.closedAnswer(op.clientOpId)));
  }

  /**
   * The edits without an answer, each with what it touches, to tell later whether somebody changed that (#3376). It is
   * compared with the network the person saw when making the edit: the one here now may have somebody's change already.
   */
  private withTouched(): UnsentEdit[] {
    return this.pending.map((op) => {
      const doc = this.madeOn.get(op);
      const step = doc && touchedBy(doc, op);
      return step ? { ...op, touched: step.touched } : op;
    });
  }

  private forgetKept(clientOpId: string): void {
    this.kept.delete(clientOpId);
    if (this.account !== null) {
      forgetUnsent(this.account, this.options.networkId, clientOpId);
    }
  }

  /** Stops for good, since connecting again would be refused again. */
  private end(why: AccessEnd): void {
    this.ended = why;
    if (why === 'signed-out' && this.account !== null) {
      this.keptCount = keepUnsent(this.account, this.options.networkId, this.withTouched()) ? this.pending.length : 0;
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
    return !this.beliefs || !this.confirmed || this.beliefs.version !== this.confirmed.version || this.pending.length > 0;
  }

  /**
   * Sends an edit. It shows in view() at once and resolves with the server's answer (accepted
   * or rejected; busy is retried). While disconnected it waits and is sent on reconnect.
   *
   * @param told the person already agreed that it can't be undone, so nothing says it again
   */
  edit(action: string, args: Record<string, unknown> | null = null, told = false): Promise<OpAnswer> {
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
    const { clientOpId, answer } = this.enqueue(action, args);
    const after = this.view();
    const op = { action, args: args ?? {} };
    const inverse = before ? inverseOf(before, op) : null;
    if (inverse && this.tooLarge(inverse)) {
      this.undoSteps = [];
      this.resets += told ? 0 : 1;
    } else if (before && after && inverse) {
      this.undoSteps = [...this.undoSteps, { op, inverse, print: footprint(before, after), clientOpId }].slice(-UNDO_LIMIT);
    } else if (before && after !== before && this.undoSteps.length > 0) {
      // an edit this tab can't take back: undo must not skip over it to an older one
      this.undoSteps = [];
      this.resets++;
    }
    this.redoSteps = [];
    this.countSteps();
    this.notify();
    return answer;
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
    if (!step || !now) {
      return { kind: 'nothing' };
    }
    if (this.isPending(step.clientOpId)) {
      return { kind: 'pending' };
    }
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
    const after = this.view()!;
    this.redoSteps = [...this.redoSteps, { ...step, print: footprint(now, after), clientOpId }];
    this.countSteps();
    this.notify();
    return null;
  }

  /** Makes again the edit that undo took back last. Refused like undo. */
  redo(): UndoProblem | null {
    const step = this.redoSteps[this.redoSteps.length - 1];
    const now = this.view();
    if (!step || !now) {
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
    const inverse = inverseOf(now, step.op);
    const { clientOpId } = this.enqueue(step.op.action, step.op.args);
    const after = this.view()!;
    if (inverse && this.tooLarge(inverse)) {
      this.undoSteps = [];
      this.resets++;
    } else if (inverse) {
      this.undoSteps = [...this.undoSteps, { op: step.op, inverse, print: footprint(now, after), clientOpId }];
    }
    this.countSteps();
    this.notify();
    return null;
  }

  private enqueue(action: string, args: Record<string, unknown> | null): { clientOpId: string; answer: Promise<OpAnswer> } {
    const op: PendingOp = { clientOpId: this.options.newId(), action, args, baseVersion: this.confirmed?.version ?? 0 };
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
    const next: UndoCounts = {
      undo: this.undoSteps.length,
      redo: this.redoSteps.length,
      undoReady: !!top(this.undoSteps) && !this.isPending(top(this.undoSteps).clientOpId),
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
    const isUndo = (p: PendingOp) => this.redoSteps.some((s) => s.clientOpId === p.clientOpId);
    const undo = isUndo(op);
    this.undoSteps = gone.some(isUndo) ? [] : this.undoSteps.filter((s) => !gone.some((p) => p.clientOpId === s.clientOpId));
    this.redoSteps = undo ? this.redoSteps.filter((s) => !gone.some((p) => p.clientOpId === s.clientOpId)) : [];
    this.pending = this.pending.filter((p) => !gone.includes(p));
    if (this.kept.has(op.clientOpId)) {
      // the list of the kept edits says it, and there is no notice for the ones that needed it
      this.dropped = [...this.dropped, { ...op, why: 'too-large' }, ...needed.map((p) => ({ ...p, why: 'needed' as const }))];
    } else {
      this.addNotMade(undo ? 'undo' : 'change', last ? null : op, needed.length);
    }
    gone.forEach((p) => {
      if (this.kept.has(p.clientOpId)) {
        this.forgetKept(p.clientOpId);
      }
      this.settle(this.tooLargeAnswer(p.clientOpId));
    });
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
    const usable = (steps: Step[], sent: (s: Step) => Op) => steps.slice(steps.map((s) => this.tooLarge(sent(s))).lastIndexOf(true) + 1);
    this.undoSteps = usable(this.undoSteps, (s) => s.inverse);
    this.redoSteps = usable(this.redoSteps, (s) => s.op);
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
    if (this.oneByOne) {
      this.sendNext();
      return;
    }
    this.pending.forEach((op) => this.sendOp(op));
    this.reads.forEach((op) => this.sendOp(op));
    this.readStaleTables();
  }

  private sendNext(): void {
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
    const query = new URLSearchParams({ since: String(since), author: this.options.author });
    return `${protocol === 'https:' ? 'wss' : 'ws'}://${host}/ws/networks/${encodeURIComponent(this.options.networkId)}?${query}`;
  }

  private open(since: number): void {
    this.detach()?.close(1000, 'reconnecting');
    this.tableReads.clear();
    this.alone = null;
    this.status = 'connecting';
    const socket = (this.options.socketFactory ?? ((url: string) => new WebSocket(url) as unknown as SocketLike))(this.url(since));
    this.socket = socket;
    socket.onmessage = (event) => this.receive(event.data);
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
          // From the version it has, never from 0: without the account the server logs edits under another author, so it
          // would not know a resend, and only the replay tells which edits it already has
          this.open(this.confirmed.version);
          this.notify();
          return;
        }
        // also for someone who never signed in, when a network open to anyone with the link was claimed (#3083)
        this.end(this.confirmed && this.accountDeleted ? 'account-deleted' : this.confirmed && this.account !== null ? 'signed-out' : 'unavailable');
        return;
      }
      this.socket = null;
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
    if (this.status === 'ready' && this.socket && (!this.oneByOne || op.clientOpId === this.alone)) {
      const token = this.renameNeedsToken && flatten({ action: op.action, args: op.args ?? {} }).some((o) => o.action === RENAME)
        ? this.options.ownerToken() : null;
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

  private receive(data: unknown): void {
    let message: ServerMessage;
    try {
      message = JSON.parse(String(data)) as ServerMessage;
    } catch {
      return;
    }
    switch (message.type) {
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
        this.maxMessage = message.maxMessage ?? DEFAULT_MAX_MESSAGE;
        this.attempts = 0;
        if (this.refusedOnce && this.account !== null) {
          this.signInEnded = true;
          if (message.shared?.role === 'viewer' && this.pending.length > 0) {
            // what is left is a link to look at it, which would refuse the edits: they wait for the account
            this.end(this.accountDeleted ? 'account-deleted' : 'signed-out');
            break;
          }
        }
        this.refusedOnce = false;
        this.accountDeleted = false;
        if (this.viewOnly) {
          this.dropAll();
        } else {
          this.takeUpKept();
        }
        this.refuseTooLarge();
        this.sendWaiting();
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
    if (op.clientOpId && this.kept.has(op.clientOpId)) {
      this.forgetKept(op.clientOpId);
    }
    this.pending = this.pending.filter((p) => p.clientOpId !== op.clientOpId);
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
    if (id && this.tableReads.has(id)) {
      this.tableRead(id, answer);
      return;
    }
    const op = this.pending.find((p) => p.clientOpId === id);
    if (id) {
      this.reads.delete(id);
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
      const wasKept = this.kept.has(op.clientOpId);
      if (wasKept) {
        this.forgetKept(op.clientOpId);
      }
      if (answer.type === 'accepted' && answer.logged && this.confirmed) {
        if (answer.version === this.confirmed.version + 1) {
          this.confirm(op.action, op.args, answer.version);
        } else if (answer.version > this.confirmed.version + 1) {
          this.resync();
        }
        // version <= confirmed: already in, from the state or a replay
      } else if (answer.type === 'rejected' && wasKept) {
        this.dropped = [...this.dropped, op];
      } else if (answer.type === 'rejected' && answer.error) {
        this.lastRejection = { clientOpId: op.clientOpId, action: op.action, error: answer.error };
        // a refused edit (or undo, or redo) never happened, so there is nothing to take back
        this.undoSteps = this.undoSteps.filter((s) => s.clientOpId !== op.clientOpId);
        this.redoSteps = this.redoSteps.filter((s) => s.clientOpId !== op.clientOpId);
        this.countSteps();
      }
      if (answer.type === 'accepted' && SERVER_INVERSE.has(op.action)) {
        this.adoptServerInverse(op.clientOpId, answer);
      }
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
   */
  private adoptServerInverse(clientOpId: string, answer: OpAnswer): void {
    const inverse = answer.result?.inverse;
    if (!inverse || typeof inverse.action !== 'string' || !inverse.args) {
      return;
    }
    this.undoSteps = this.undoSteps.map((s) => {
      if (s.clientOpId !== clientOpId) {
        return s;
      }
      // the server's remove_node inverse does not put the node back in its folder (#969), which this
      // tab's own does: keep that part, after the node is back
      const folders = flatten(s.inverse).filter((o) => o.action === 'set_hierarchy');
      const theirs = folders.length > 0 ? withAfter(inverse, folders) : { action: inverse.action, args: inverse.args };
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
    this.listeners.forEach((listener) => listener());
  }
}
