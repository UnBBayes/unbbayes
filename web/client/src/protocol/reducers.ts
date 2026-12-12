// Local reducers: apply an action-layer op to a network document, as the server would. The
// store uses them to show this client's pending ops at once (optimistic apply) and to follow
// other clients' ops between two `state` messages.
//
// They mirror the action layer (src/main/java/unbbayes/actions) where its effect is fully
// known from the op. Where it is not (the table of a node that gains or loses a parent or
// states), the table is set to null ("stale") and the store reads it again with get_cpt.
// An op they cannot apply, or don't know, gives ok: false: for a pending op the view simply
// leaves it out (the server will answer), and for an accepted op the store resyncs.

import { inHierarchy, isFolderName, normalize, renameIn, without } from './hierarchy';
import { EVIDENCE_TYPES } from './types';
import type { ConditionalRow, Edge, ExplanationPhrase, Finding, HierarchyItem, NetworkDoc, NetworkNode, TableRow } from './types';

export interface Applied {
  ok: boolean;
  doc: NetworkDoc;
  /** Nodes whose table became stale. */
  stale: string[];
}

type Args = Record<string, unknown>;

/** Actions that change nothing in the document. */
const NO_CHANGE = new Set(['describe_network', 'query', 'get_cpt', 'd_separated', 'expected_utilities', 'compile']);

/** The action layer's grid for nodes placed without a position (StructureActions.AddNode). */
const GRID = 160;

const fail = (doc: NetworkDoc): Applied => ({ ok: false, doc, stale: [] });

function clone(doc: NetworkDoc): NetworkDoc {
  return structuredClone(doc);
}

function node(doc: NetworkDoc, name: unknown): NetworkNode | undefined {
  return typeof name === 'string' ? doc.nodes.find((n) => n.name === name) : undefined;
}

function strings(value: unknown): string[] | undefined {
  return Array.isArray(value) && value.every((v) => typeof v === 'string') ? (value as string[]) : undefined;
}

function num(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}

/**
 * Every combination of the given parents' states, the last one varying fastest. get_cpt lists
 * a node's rows with its parents in the reverse of their order in `parents` (CptLayout: the
 * table's first parent varies fastest), so for a node use {@link rowOrder}.
 */
export function configurations(doc: NetworkDoc, parents: string[]): Record<string, string>[] {
  let rows: Record<string, string>[] = [{}];
  for (const parentName of parents) {
    const parent = node(doc, parentName);
    if (!parent) {
      return [];
    }
    const next: Record<string, string>[] = [];
    for (const row of rows) {
      for (const state of parent.states) {
        next.push({ ...row, [parentName]: state });
      }
    }
    rows = next;
  }
  return rows;
}

/** A node's rows in get_cpt's order. */
export function rowOrder(doc: NetworkDoc, target: NetworkNode): Record<string, string>[] {
  return configurations(doc, [...target.parents].reverse());
}

/** True for the nodes that have a table: chance and utility nodes (#908). */
export function hasTable(type: string): boolean {
  return type === 'chance' || type === 'utility';
}

/** The one state the core gives a utility node (UtilityNode's "utilityName" in English). */
export const UTILITY_STATE = 'Utility';

function uniformTable(doc: NetworkDoc, target: NetworkNode): TableRow[] {
  if (target.type === 'utility') {
    return rowOrder(doc, target).map((given) => ({ given, probabilities: [0] }));
  }
  const p = 1 / target.states.length;
  return rowOrder(doc, target).map((given) => ({ given, probabilities: target.states.map(() => p) }));
}

/** Where add_node puts a node given no position: the first free cell of a 5-wide grid. */
export function freePosition(doc: NetworkDoc): { x: number; y: number } {
  for (let cell = 0; ; cell++) {
    const x = 100 + GRID * (cell % 5);
    const y = 80 + GRID * Math.floor(cell / 5);
    const free = doc.nodes.every((other) => Math.abs(other.x - x) > GRID / 2 || Math.abs(other.y - y) > GRID / 2);
    if (free) {
      return { x, y };
    }
  }
}

function reaches(doc: NetworkDoc, from: string, to: string): boolean {
  const seen = new Set<string>();
  const stack = [from];
  while (stack.length > 0) {
    const current = stack.pop()!;
    if (current === to) {
      return true;
    }
    if (!seen.has(current)) {
      seen.add(current);
      stack.push(...(node(doc, current)?.children ?? []));
    }
  }
  return false;
}

/** True if the finding is still valid for a node with these states (Finding.check). */
function fits(finding: Finding, states: string[]): boolean {
  if (typeof finding === 'string') {
    return states.includes(finding);
  }
  if ('not' in finding) {
    return states.includes(finding.not);
  }
  if ('conditional' in finding) {
    return finding.conditional.every((r) => r.weights.length === states.length);
  }
  return ('soft' in finding ? finding.soft : finding.likelihood).length === states.length;
}

/**
 * True if a conditional finding (#966) can still be built, as Finding.conditionalTable checks on
 * the server: every given node is a chance or decision node, every row names one of its states,
 * and the rows cover every combination of the given nodes' states.
 */
function conditionalFits(doc: NetworkDoc, finding: { conditional: ConditionalRow[] }): boolean {
  const givenNames = Object.keys(finding.conditional[0]?.given ?? {});
  const given = givenNames.map((g) => node(doc, g));
  if (given.some((g) => !g || (g.type !== 'chance' && g.type !== 'decision'))) {
    return false;
  }
  const combinations = given.reduce((n, g) => n * g!.states.length, 1);
  const seen = new Set<string>();
  for (const row of finding.conditional) {
    if (!givenNames.every((g, i) => given[i]!.states.includes(row.given[g]))) {
      return false;
    }
    seen.add(JSON.stringify(givenNames.map((g) => row.given[g])));
  }
  return seen.size === combinations;
}

/** Like NetworkSession.pruneEvidence: drops conditional findings that can no longer be built. */
function pruneConditional(doc: NetworkDoc) {
  for (const [name, finding] of Object.entries(doc.evidence)) {
    if (typeof finding === 'object' && 'conditional' in finding && !conditionalFits(doc, finding)) {
      delete doc.evidence[name];
    }
  }
}

/** Like Finding.renameGiven: a renamed node keeps its place as a given node of conditional findings. */
function renameGiven(doc: NetworkDoc, from: string, to: string) {
  for (const finding of Object.values(doc.evidence)) {
    if (typeof finding === 'object' && 'conditional' in finding) {
      for (const row of finding.conditional) {
        if (from in row.given) {
          row.given = Object.fromEntries(Object.entries(row.given).map(([g, state]) => [g === from ? to : g, state]));
        }
      }
    }
  }
}

/** Flags a node's table as a default (or not), in the node and in the network's list, as describe_network does. */
function markDefault(doc: NetworkDoc, name: string, isDefault: boolean) {
  const target = node(doc, name);
  if (target) {
    if (isDefault) {
      target.defaultTable = true;
    } else {
      delete target.defaultTable;
    }
  }
  listDefaults(doc);
}

/** The network's list of default tables, in node order (NetworkSession.nodesWithDefaultTables). */
function listDefaults(doc: NetworkDoc) {
  doc.defaultTables = doc.nodes.filter((n) => n.defaultTable).map((n) => n.name);
}

function stale(target: NetworkNode, out: string[]) {
  if (hasTable(target.type)) {
    target.table = null;
    out.push(target.name);
  }
}

/** set_explanation's phrases, checked as the action layer checks them; null if it would refuse them. */
function explanationPhrases(doc: NetworkDoc, owner: string, value: unknown): ExplanationPhrase[] | null {
  if (!Array.isArray(value)) {
    return null;
  }
  const seen = new Set<string>();
  const ret: ExplanationPhrase[] = [];
  for (const item of value) {
    if (!item || typeof item !== 'object') {
      return null;
    }
    const { node: name, type, phrase } = item as Record<string, unknown>;
    // phrases are keyed by name and stay when their node is renamed or removed; whatever
    // describe_network lists is taken back, only a phrase about the node itself is refused (as SetExplanation)
    if (typeof name !== 'string' || name === '') {
      return null;
    }
    const key = node(doc, name)?.name ?? name;
    if (key === owner) {
      return null;
    }
    if (seen.has(key)) {
      return null;
    }
    if (!(EVIDENCE_TYPES as readonly unknown[]).includes(type) || (phrase !== undefined && typeof phrase !== 'string')) {
      return null;
    }
    seen.add(key);
    ret.push({ node: key, type: type as ExplanationPhrase['type'], phrase: (phrase as string | undefined) ?? '' });
  }
  return ret;
}

/** Sets the document's hierarchy as the service would show {@code items} (#969). */
function setHierarchy(doc: NetworkDoc, items: HierarchyItem[] | undefined) {
  const shown = items === undefined ? undefined : normalize(doc, items);
  if (shown) {
    doc.hierarchy = shown;
  } else {
    delete doc.hierarchy;
  }
}

/** set_hierarchy's items, checked as HierarchyActions checks them; null if it would refuse them. */
function hierarchyItems(doc: NetworkDoc, value: unknown): HierarchyItem[] | null {
  if (!Array.isArray(value)) {
    return null;
  }
  const taken = new Set(doc.nodes.flatMap((n) => [n.name, n.description ?? n.name]));
  const seen = new Set<string>();
  const check = (list: unknown[], depth: number): HierarchyItem[] | null => {
    if (depth > 16) {
      return null;
    }
    const folders = new Set<string>();
    const ret: HierarchyItem[] = [];
    for (const item of list) {
      if (typeof item === 'string') {
        const target = node(doc, item);
        if (!target || !inHierarchy(target) || seen.has(item)) {
          return null;
        }
        seen.add(item);
        ret.push(item);
      } else if (item && typeof item === 'object' && !Array.isArray(item)) {
        const { folder, items, ...rest } = item as Record<string, unknown>;
        if (typeof folder !== 'string' || !Array.isArray(items) || Object.keys(rest).length > 0) {
          return null;
        }
        if (folder === '' || folder.trim() !== folder || folder.length > 64 || taken.has(folder) || folders.has(folder)) {
          return null;
        }
        folders.add(folder);
        const inside = check(items, depth + 1);
        if (!inside) {
          return null;
        }
        ret.push({ folder, items: inside });
      } else {
        return null;
      }
    }
    return ret;
  };
  return check(value, 1);
}

/** Applies one op to a copy of {@code doc}; the version is not changed. */
export function applyOp(doc: NetworkDoc, action: string, rawArgs: Args | null | undefined): Applied {
  const args: Args = rawArgs ?? {};
  if (NO_CHANGE.has(action)) {
    return { ok: true, doc, stale: [] };
  }
  const next = clone(doc);
  const out: string[] = [];
  const ok = (): Applied => ({ ok: true, doc: next, stale: out });

  if (action === 'new_network') {
    if (typeof args.name !== 'string') {
      return fail(doc);
    }
    return {
      ok: true,
      stale: [],
      doc: { networkId: doc.networkId, version: doc.version, name: args.name, nodes: [], edges: [], evidence: {}, defaultTables: [] },
    };
  }
  if (next.name === null) {
    return fail(doc);
  }
  switch (action) {
    case 'add_node': {
      // a decision has options and no table; a utility node has one built-in state (#908)
      const type = args.type === undefined ? 'chance' : args.type;
      if (type !== 'chance' && type !== 'decision' && type !== 'utility') {
        return fail(doc);
      }
      const states = type === 'utility' ? (args.states === undefined ? [UTILITY_STATE] : undefined) : strings(args.states);
      if (typeof args.name !== 'string' || node(next, args.name) || !states || (type !== 'utility' && states.length < 2)) {
        return fail(doc);
      }
      // a node can't take a folder's name or description (#969)
      if (isFolderName(next.hierarchy, args.name) || isFolderName(next.hierarchy, args.description)) {
        return fail(doc);
      }
      const given = num(args.x) !== undefined || num(args.y) !== undefined;
      const position = given ? { x: num(args.x) ?? 100, y: num(args.y) ?? 100 } : freePosition(next);
      const added: NetworkNode = { name: args.name, type, states, parents: [], children: [], ...position };
      if (typeof args.description === 'string' && args.description !== args.name) {
        added.description = args.description;
      }
      next.nodes.push(added);
      if (hasTable(type)) {
        added.table = { rows: uniformTable(next, added), defaultTable: true };
        markDefault(next, added.name, true);
      }
      setHierarchy(next, next.hierarchy);
      return ok();
    }
    case 'remove_node': {
      const target = node(next, args.name);
      if (!target) {
        return fail(doc);
      }
      next.nodes = next.nodes.filter((n) => n !== target);
      next.edges = next.edges.filter((e) => e.from !== target.name && e.to !== target.name);
      for (const other of next.nodes) {
        if (other.parents.includes(target.name)) {
          other.parents = other.parents.filter((p) => p !== target.name);
          stale(other, out);
        }
        other.children = other.children.filter((c) => c !== target.name);
      }
      delete next.evidence[target.name];
      pruneConditional(next);
      markDefault(next, target.name, false);
      setHierarchy(next, next.hierarchy && without(next.hierarchy, target.name));
      return ok();
    }
    case 'rename_node': {
      const target = node(next, args.name);
      const to = args.new_name;
      if (!target || typeof to !== 'string' || (to !== target.name && node(next, to))) {
        return fail(doc);
      }
      // a node can't take a folder's name or description (#969); keeping its own is fine
      if ((to !== target.name && isFolderName(next.hierarchy, to))
        || (args.description !== (target.description ?? target.name) && isFolderName(next.hierarchy, args.description))) {
        return fail(doc);
      }
      const from = target.name;
      const rename = (n: string) => (n === from ? to : n);
      target.name = to;
      if (typeof args.description === 'string') {
        target.description = args.description;
      }
      // describe_network leaves out a description that is just the name
      if (target.description === to) {
        delete target.description;
      }
      for (const other of next.nodes) {
        other.parents = other.parents.map(rename);
        other.children = other.children.map(rename);
        for (const row of other.table?.rows ?? []) {
          if (from in row.given) {
            const state = row.given[from];
            delete row.given[from];
            row.given[to] = state;
          }
        }
      }
      next.edges = next.edges.map((e) => ({ from: rename(e.from), to: rename(e.to) }));
      if (from in next.evidence) {
        next.evidence[to] = next.evidence[from];
        delete next.evidence[from];
      }
      if (next.hierarchy) {
        next.hierarchy = renameIn(next.hierarchy, from, to);
      }
      renameGiven(next, from, to);
      listDefaults(next);
      return ok();
    }
    case 'add_edge': {
      const parent = node(next, args.from);
      const child = node(next, args.to);
      if (!parent || !child || parent === child || parent.type === 'utility' || child.parents.includes(parent.name) || reaches(next, child.name, parent.name)) {
        return fail(doc);
      }
      child.parents.push(parent.name);
      parent.children.push(child.name);
      next.edges.push({ from: parent.name, to: child.name } satisfies Edge);
      // the server copies the old rows for each state of the new parent and flags the table as
      // default; an arc into a decision is informational and touches no table
      if (hasTable(child.type)) {
        stale(child, out);
        markDefault(next, child.name, true);
      }
      return ok();
    }
    case 'remove_edge': {
      const parent = node(next, args.from);
      const child = node(next, args.to);
      if (!parent || !child || !child.parents.includes(parent.name)) {
        return fail(doc);
      }
      child.parents = child.parents.filter((p) => p !== parent.name);
      parent.children = parent.children.filter((c) => c !== child.name);
      next.edges = next.edges.filter((e) => !(e.from === parent.name && e.to === child.name));
      stale(child, out);
      return ok();
    }
    case 'set_states': {
      const target = node(next, args.name);
      const states = strings(args.states);
      if (!target || target.type === 'utility' || !states || states.length < 2) {
        return fail(doc);
      }
      target.states = states;
      stale(target, out);
      for (const childName of target.children) {
        const child = node(next, childName);
        if (child) {
          stale(child, out);
        }
      }
      // like NetworkSession.pruneEvidence: keep a finding that still fits the new states
      const finding = next.evidence[target.name];
      if (finding !== undefined && !fits(finding, states)) {
        delete next.evidence[target.name];
      }
      pruneConditional(next);
      return ok();
    }
    case 'set_cpt': {
      const target = node(next, args.node);
      if (!target || !hasTable(target.type) || (target.type === 'utility' && args.normalize === true)) {
        return fail(doc);
      }
      const utility = target.type === 'utility';
      const configs = rowOrder(next, target);
      let rows: TableRow[] | undefined;
      if (Array.isArray(args.rows)) {
        rows = configs.map((given) => {
          const match = (args.rows as { given?: Record<string, string>; probabilities?: number[] }[]).find(
            (r) => r.given && target.parents.every((p) => r.given![p] === given[p]),
          );
          return { given, probabilities: match?.probabilities ?? [] };
        });
      } else if (Array.isArray(args.probabilities)) {
        const values = args.probabilities as unknown[];
        const flat = values.every((v) => typeof v === 'number');
        // a utility table may be one flat list, one utility per row
        const perRow = utility && flat && configs.length > 1 ? values.map((v) => [v]) : target.parents.length === 0 && flat ? [values] : values;
        rows = configs.map((given, i) => ({ given, probabilities: (perRow[i] as number[]) ?? [] }));
      }
      if (!rows || rows.some((r) => !Array.isArray(r.probabilities) || r.probabilities.length !== target.states.length)) {
        return fail(doc);
      }
      for (const row of rows) {
        if (utility) {
          if (!row.probabilities.every((v) => typeof v === 'number' && Number.isFinite(v))) {
            return fail(doc);
          }
          continue;
        }
        const sum = row.probabilities.reduce((a, b) => a + b, 0);
        if (args.normalize === true && sum > 0) {
          row.probabilities = row.probabilities.map((p) => p / sum);
        } else if (Math.abs(sum - 1) > 1e-4) {
          // the action layer's CptLayout.SUM_TOLERANCE
          return fail(doc);
        }
      }
      target.table = { rows, defaultTable: false };
      markDefault(next, target.name, false);
      return ok();
    }
    case 'move_node': {
      const target = node(next, args.name);
      const x = num(args.x);
      const y = num(args.y);
      if (!target || x === undefined || y === undefined) {
        return fail(doc);
      }
      target.x = x;
      target.y = y;
      return ok();
    }
    case 'set_explanation': {
      // StructureActions' SetExplanation: chance nodes only; false clears the text and phrases
      const target = node(next, args.name);
      if (!target || target.type !== 'chance' || typeof args.explanation !== 'boolean') {
        return fail(doc);
      }
      const description = args.description;
      if (description !== undefined && typeof description !== 'string') {
        return fail(doc);
      }
      const phrases = args.phrases === undefined ? undefined : explanationPhrases(next, target.name, args.phrases);
      if (phrases === null) {
        return fail(doc);
      }
      if (!args.explanation) {
        if ((description !== undefined && description !== '') || (phrases !== undefined && phrases.length > 0)) {
          return fail(doc);
        }
        delete target.explanation;
        // a plain node joins the hierarchy at the top level again (#969)
        setHierarchy(next, next.hierarchy);
        return ok();
      }
      target.explanation = {
        description: description ?? target.explanation?.description ?? '',
        phrases: phrases ?? target.explanation?.phrases ?? [],
      };
      // and an explanation node leaves it
      setHierarchy(next, next.hierarchy);
      return ok();
    }
    case 'set_hierarchy': {
      const items = hierarchyItems(next, args.hierarchy);
      if (!items) {
        return fail(doc);
      }
      setHierarchy(next, items);
      return ok();
    }
    case 'rename_network': {
      // the service trims it and keeps it to 1..100 characters (#1262); so does the preview
      const given = typeof args.name === 'string' ? args.name.trim() : '';
      if (given === '' || given.length > 100) {
        return fail(doc);
      }
      next.name = given;
      return ok();
    }
    case 'set_node_color': {
      const target = node(next, args.name);
      const color = args.color;
      if (!target || (color !== undefined && color !== null && (typeof color !== 'string' || !/^#[0-9a-fA-F]{6}$/.test(color)))) {
        return fail(doc);
      }
      if (typeof color === 'string') {
        target.color = color.toLowerCase();
      } else {
        delete target.color;
      }
      return ok();
    }
    case 'set_evidence': {
      const findings = args.evidence as Record<string, Finding> | undefined;
      if (!findings || typeof findings !== 'object' || Object.keys(findings).length === 0) {
        return fail(doc);
      }
      for (const [name, finding] of Object.entries(findings)) {
        if (!node(next, name)) {
          return fail(doc);
        }
        next.evidence[name] = finding;
      }
      return ok();
    }
    case 'clear_evidence': {
      const names = strings(args.nodes);
      if (names) {
        names.forEach((n) => delete next.evidence[n]);
      } else {
        next.evidence = {};
      }
      return ok();
    }
    case 'batch': {
      const calls = args.actions;
      if (!Array.isArray(calls)) {
        return fail(doc);
      }
      let current = next;
      for (const call of calls as { action?: string; args?: Args }[]) {
        if (typeof call?.action !== 'string') {
          return fail(doc);
        }
        const applied = applyOp(current, call.action, call.args);
        if (!applied.ok) {
          return fail(doc);
        }
        current = applied.doc;
        out.push(...applied.stale);
      }
      return { ok: true, doc: current, stale: [...new Set(out)] };
    }
    default:
      // import_network, undo and anything new: the store resyncs from the server's state
      return fail(doc);
  }
}
