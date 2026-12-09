// The hierarchy of folders (issue #969), as describe_network lists it: node names and folders, by
// name. These helpers mirror the action layer (HierarchyActions): only chance nodes that are not
// explanation nodes are in it, nodes no item names sit at the top level after the others, and only
// folders that hold a node are shown.

import type { HierarchyItem, NetworkDoc, NetworkNode } from './types';

export const isFolder = (item: HierarchyItem): item is { folder: string; items: HierarchyItem[] } => typeof item !== 'string';

/** True for the nodes the hierarchy holds. */
export function inHierarchy(node: NetworkNode): boolean {
  return node.type === 'chance' && !node.explanation;
}

/** The items without empty folders. */
function prune(items: HierarchyItem[]): HierarchyItem[] {
  const ret: HierarchyItem[] = [];
  for (const item of items) {
    if (isFolder(item)) {
      const inside = prune(item.items);
      if (inside.length > 0) {
        ret.push({ folder: item.folder, items: inside });
      }
    } else {
      ret.push(item);
    }
  }
  return ret;
}

/** Every node name in the items, in order. */
export function namesIn(items: HierarchyItem[]): string[] {
  return items.flatMap((item) => (isFolder(item) ? namesIn(item.items) : [item]));
}

/**
 * The hierarchy as the service shows it once {@code items} are the tree: empty folders dropped,
 * missing nodes added at the top level, undefined when no folder is left.
 */
export function normalize(doc: NetworkDoc, items: HierarchyItem[]): HierarchyItem[] | undefined {
  const members = new Set(doc.nodes.filter(inHierarchy).map((n) => n.name));
  const keep = (list: HierarchyItem[]): HierarchyItem[] =>
    list.flatMap((item): HierarchyItem[] => (isFolder(item) ? [{ folder: item.folder, items: keep(item.items) }] : members.has(item) ? [item] : []));
  const pruned = prune(keep(items));
  if (!pruned.some(isFolder)) {
    return undefined;
  }
  const listed = new Set(namesIn(pruned));
  return [...pruned, ...doc.nodes.filter((n) => members.has(n.name) && !listed.has(n.name)).map((n) => n.name)];
}

/** The items with {@code from} renamed {@code to}. */
export function renameIn(items: HierarchyItem[], from: string, to: string): HierarchyItem[] {
  return items.map((item) => (isFolder(item) ? { folder: item.folder, items: renameIn(item.items, from, to) } : item === from ? to : item));
}

/** The items without {@code name}. */
export function without(items: HierarchyItem[], name: string): HierarchyItem[] {
  return items.flatMap((item): HierarchyItem[] => (isFolder(item) ? [{ folder: item.folder, items: without(item.items, name) }] : item === name ? [] : [item]));
}

/** The path of folder names that holds {@code name}: [] at the top level, null if it is not listed. */
export function folderOf(items: HierarchyItem[] | undefined, name: string): string[] | null {
  for (const item of items ?? []) {
    if (isFolder(item)) {
      const inside = folderOf(item.items, name);
      if (inside) {
        return [item.folder, ...inside];
      }
    } else if (item === name) {
      return [];
    }
  }
  return null;
}

/** Every folder path, depth first, in the tree's order. */
export function folderPaths(items: HierarchyItem[] | undefined, prefix: string[] = []): string[][] {
  return (items ?? []).flatMap((item) => (isFolder(item) ? [[...prefix, item.folder], ...folderPaths(item.items, [...prefix, item.folder])] : []));
}

/** True if a folder anywhere in the tree has this name; nodes can't take it (HierarchyActions.checkNotAFolder). */
export function isFolderName(items: HierarchyItem[] | undefined, label: unknown): boolean {
  return typeof label === 'string' && folderPaths(items).some((path) => path[path.length - 1] === label);
}

/** The items with {@code name} moved to the end of the folder at {@code path}, created if missing. */
export function moveTo(items: HierarchyItem[] | undefined, name: string, path: string[]): HierarchyItem[] {
  const rest = without(items ?? [], name);
  const put = (list: HierarchyItem[], at: string[]): HierarchyItem[] => {
    if (at.length === 0) {
      return [...list, name];
    }
    const index = list.findIndex((item) => isFolder(item) && item.folder === at[0]);
    if (index < 0) {
      return [...list, { folder: at[0], items: put([], at.slice(1)) }];
    }
    const folder = list[index] as { folder: string; items: HierarchyItem[] };
    return list.map((item, i) => (i === index ? { folder: folder.folder, items: put(folder.items, at.slice(1)) } : item));
  };
  return put(rest, path);
}

/** Splits a typed path such as "Patient / Body" into folder names; empty parts are dropped. */
export function parsePath(text: string): string[] {
  return text
    .split('/')
    .map((part) => part.trim())
    .filter((part) => part !== '');
}
