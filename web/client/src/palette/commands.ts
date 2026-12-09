// The command palette's commands and search (issue #905). A command is something the editor can
// do now; node commands carry the node they act on, so typing a node's name (or words of its
// description) lists what can be done to it.

export interface Command {
  id: string;
  label: string;
  /** The node the command acts on; null for a command on the network or the editor. */
  node: string | null;
  /** The node's description, searched as well as its name. */
  description?: string;
  /** The shortcut that does the same, shown beside it. */
  shortcut?: string;
  run: () => void;
}

/** The most commands listed at once. */
export const MAX_SHOWN = 60;

function score(command: Command, words: string[]): number {
  const name = (command.node ?? '').toLowerCase();
  const description = (command.description ?? '').toLowerCase();
  const label = command.label.toLowerCase();
  let total = 0;
  for (const word of words) {
    if (name === word) {
      total += 8;
    } else if (name.startsWith(word)) {
      total += 6;
    } else if (name.includes(word)) {
      total += 4;
    } else if (label.includes(word)) {
      total += 3;
    } else if (description.includes(word)) {
      total += 2;
    } else {
      return 0;
    }
  }
  return total;
}

/**
 * The commands that match every word of the query, in name, label or description, best first
 * (a node whose name matches comes before one whose description does); with no query, the
 * commands that don't act on a node, in their order.
 */
export function search(commands: Command[], query: string): Command[] {
  const words = query.trim().toLowerCase().split(/\s+/).filter(Boolean);
  if (words.length === 0) {
    return commands.filter((c) => c.node === null).slice(0, MAX_SHOWN);
  }
  return commands
    .map((command, index) => ({ command, index, score: score(command, words) }))
    .filter((c) => c.score > 0)
    .sort((a, b) => b.score - a.score || a.index - b.index)
    .slice(0, MAX_SHOWN)
    .map((c) => c.command);
}

/** True on macOS and iOS, where shortcuts use ⌘ rather than Ctrl. */
export function isMac(platform: string = typeof navigator === 'undefined' ? '' : navigator.platform): boolean {
  return /mac|iphone|ipad/i.test(platform);
}

/** "⌘K" on a Mac, "Ctrl+K" elsewhere, from a shortcut written as "Mod+K". */
export function keys(shortcut: string, mac: boolean = isMac()): string {
  if (mac) {
    return shortcut.replace(/Mod\+/g, '⌘').replace(/Shift\+/g, '⇧').replace(/Alt\+/g, '⌥');
  }
  return shortcut.replace(/Mod\+/g, 'Ctrl+');
}
