// The junction tree as junction_tree returns it (issue #965), laid out as an indented tree for
// the Analysis panel: each clique under the clique it shares a separator with.

export interface JunctionTreeData {
  log: string;
  logTruncated: boolean;
  cliques: { index: number; nodes: string[]; entries: number }[];
  separators: { from: number; to: number; nodes: string[]; entries: number }[];
}

export interface TreeRow {
  clique: JunctionTreeData['cliques'][number];
  depth: number;
  /** The separator to the clique above; null for a root. */
  separator: JunctionTreeData['separators'][number] | null;
}

/** The cliques in depth-first order from each root (clique 0 first, then any clique not reached). */
export function treeRows(data: JunctionTreeData): TreeRow[] {
  const neighbours = new Map<number, { to: number; separator: JunctionTreeData['separators'][number] }[]>();
  for (const s of data.separators) {
    neighbours.set(s.from, [...(neighbours.get(s.from) ?? []), { to: s.to, separator: s }]);
    neighbours.set(s.to, [...(neighbours.get(s.to) ?? []), { to: s.from, separator: s }]);
  }
  const byIndex = new Map(data.cliques.map((c) => [c.index, c]));
  const seen = new Set<number>();
  const rows: TreeRow[] = [];
  const visit = (index: number, depth: number, separator: TreeRow['separator']) => {
    const clique = byIndex.get(index);
    if (!clique || seen.has(index)) {
      return;
    }
    seen.add(index);
    rows.push({ clique, depth, separator });
    for (const next of neighbours.get(index) ?? []) {
      visit(next.to, depth + 1, next.separator);
    }
  };
  for (const clique of data.cliques) {
    visit(clique.index, 0, null);
  }
  return rows;
}
