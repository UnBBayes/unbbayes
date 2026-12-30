// The editing protocol's messages and the network document, as web/server sends them
// (unbbayes.web.editing.EditingHandler, unbbayes.web.network.NetworkState; issues #755, #765).

import type { GuestLimit } from '../account/account';
import type { Shared } from '../account/sharing';

/** A finding: an observed state, a ruled-out state, or soft evidence (one weight per state). */
/** One row of a conditional likelihood (#966): a combination of the given nodes' states and a weight per state. */
export interface ConditionalRow {
  given: Record<string, string>;
  weights: number[];
}

/** A finding: a state, a ruled-out state, likelihood weights, soft evidence targets by Jeffrey's rule (#967), or a conditional likelihood (#966). */
export type Finding = string | { not: string } | { likelihood: number[] } | { soft: number[] } | { conditional: ConditionalRow[] };

/** One row of a chance node's table: the parents' states and one probability per state. */
export interface TableRow {
  given: Record<string, string>;
  probabilities: number[];
}

export interface NodeTable {
  rows: TableRow[];
  defaultTable: boolean;
}

/** The kinds of evidence an explanation phrase can be (#970), as set_explanation names them. */
export const EVIDENCE_TYPES = ['trigger', 'necessary', 'complementary', 'exclusive', 'na'] as const;
export type EvidenceType = (typeof EVIDENCE_TYPES)[number];

/** A phrase of an explanation node: what another chance node's evidence says about it. */
export interface ExplanationPhrase {
  node: string;
  type: EvidenceType;
  phrase: string;
}

/** An explanation node's text and phrases (#970). */
export interface Explanation {
  description: string;
  phrases: ExplanationPhrase[];
}

/** One Gaussian function of a continuous node (#1207): its mean and variance for one combination of discrete parents. */
export interface NormalFunction {
  /** The state of each discrete parent this function applies to (empty without discrete parents). */
  given: Record<string, string>;
  mean: number;
  variance: number;
  /** One multiplier per continuous parent, in the order of {@link ContinuousDistribution.continuousParents}. */
  constants: number[];
}

/** A continuous node's distribution as describe_network gives it (#1206): read-only in the editor. */
export interface ContinuousDistribution {
  kind: 'normal';
  discreteParents: string[];
  continuousParents: string[];
  functions: NormalFunction[];
}

export interface NetworkNode {
  name: string;
  /** "chance", "decision", "utility" or, in a hybrid network, "continuous" (read-only, #1207). */
  type: string;
  /** True on a node the editor only shows (a continuous node, #1206). */
  readOnly?: boolean;
  /** Present only on a continuous node (#1206). */
  distribution?: ContinuousDistribution;
  states: string[];
  parents: string[];
  children: string[];
  description?: string;
  /** True while the table is still the default made by add_node, add_edge or a resize. */
  defaultTable?: boolean;
  /** Present only on an explanation node (#970). */
  explanation?: Explanation;
  /** A colour someone picked, as #rrggbb (#964); absent while the node has its type's colour. */
  color?: string;
  x: number;
  y: number;
  /** A chance node's table; null when it is stale (the server changed it in a way the client can't know) until it is read again. */
  table?: NodeTable | null;
}

export interface Edge {
  from: string;
  to: string;
}

/** An item of the hierarchy of folders (#969): a node name, or a folder of items. */
export type HierarchyItem = string | { folder: string; items: HierarchyItem[] };

/** A network's whole state at one version (the server's `state` message without `type`). */
export interface NetworkDoc {
  networkId: string;
  version: number;
  /** Null before new_network. */
  name: string | null;
  nodes: NetworkNode[];
  edges: Edge[];
  /** The folders that group the chance nodes (#969); absent while there is no folder. */
  hierarchy?: HierarchyItem[];
  evidence: Record<string, Finding>;
  defaultTables: string[];
  dataNotice?: string;
}

/** {code, message, hint} of a rejected op, and the limit of a guest's that it met (#1348). */
export interface OpError {
  code: string;
  message: string;
  hint: string | null;
  guestLimit?: GuestLimit;
}

/** What the server answers to this client's own op. */
export interface OpAnswer {
  type: 'accepted' | 'rejected' | 'busy';
  networkId: string;
  version: number;
  clientOpId: string | null;
  logged: boolean;
  duplicate: boolean;
  result?: { ok: boolean; action: string; summary?: string; data?: Record<string, unknown>; inverse?: { action: string; args: Record<string, unknown> } };
  error?: OpError;
}

/** An accepted op, from another client or replayed after a reconnect. */
export interface OpMessage {
  type: 'op';
  networkId: string;
  version: number;
  author: string;
  clientOpId: string;
  action: string;
  args: Record<string, unknown> | null;
}

export interface Posterior {
  node: string;
  states: string[];
  probabilities: number[];
}

export interface BeliefsMessage {
  type: 'beliefs';
  networkId: string;
  version: number;
  posteriors?: Posterior[];
  probabilityOfEvidence?: number | null;
  error?: OpError;
}

export type ServerMessage =
  | ({ type: 'state' } & NetworkDoc)
  | { type: 'ready'; networkId: string; version: number; /** Only the owner token's holder may rename (#2972). */ renameNeedsToken?: boolean; /** A guest's network, with a guest's limits (#1348). */ guest?: boolean; /** Made before accounts, so everyone with its link can open it (#1349). */ legacy?: boolean; /** When that stops, if the operator set a date. */ linkEnds?: string; /** Somebody else's network, by a share link or joined (#1349). */ shared?: Shared; /** The largest message it takes, in characters (#3670). */ maxMessage?: number; /** It says which edits it has (#3809). */ logged?: boolean; /** Only the owner may edit now (#3888); missing for somebody who may only view anyway. */ onlyOwnerEdits?: boolean; /** It sends a small message every 20 seconds (#3809). */ alive?: boolean; /** A deleted account gave it to the one signed in, who has not closed the note (#3825). */ given?: boolean; /** The teacher of the homework this is a copy of: may only look (#3892). */ teacher?: boolean }
  | { type: 'alive' }
  | { type: 'editing'; networkId: string; onlyOwnerEdits: boolean; /** What this browser may do now; missing for the owner. */ role?: string }
  | OpMessage
  | OpAnswer
  | BeliefsMessage
  | { type: 'error'; code: string; message: string };
