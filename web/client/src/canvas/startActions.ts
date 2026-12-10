// Leaving the open network for another one (#1256): "New network" and "Open a file…" from inside
// the editor, as the start page offers them. Both end by going to the new network's own page, so
// the open network is left as it is (its edits are already on the service).

import { IMPORT_EXTENSIONS, ServiceError, createNetwork, editorUrl, importNetwork, importWarnings } from '../api';
import type { Messages } from '../i18n';

/** What the actions need from the page; tests replace them. */
export interface StartDeps {
  fetcher: typeof fetch;
  /** Shows the network at this id (default: loads its page). */
  go: (networkId: string) => void;
  /** Tells the user something that cannot wait for the next page (default: window.alert). */
  warn: (message: string) => void;
}

export const defaultStartDeps: StartDeps = {
  fetcher: (...args) => fetch(...args),
  go: (networkId) => location.assign(editorUrl(networkId)),
  warn: (message) => window.alert(message),
};

/** Why a start action failed, in the user's words. */
function explain(error: unknown, messages: Messages): string {
  if (error instanceof ServiceError) {
    return error.status === 413 ? messages.fileTooLarge : messages.serviceRefused(error.message, error.hint);
  }
  return messages.unreachable;
}

/**
 * Starts a new, empty network and goes to it.
 *
 * @returns null on success, else the message to show
 */
export async function startNew(messages: Messages, deps: StartDeps): Promise<string | null> {
  try {
    deps.go((await createNetwork(messages.newNetworkName, deps.fetcher)).id);
    return null;
  } catch (error) {
    return explain(error, messages);
  }
}

/**
 * Reads a .net, .net.gz, .dne or .xml file into a new network and goes to it. The reader's warnings,
 * if any, are shown first, since the next page would lose them.
 *
 * @returns null on success, else the message to show
 */
export async function startFromFile(file: File, messages: Messages, deps: StartDeps): Promise<string | null> {
  if (!IMPORT_EXTENSIONS.some((ext) => file.name.toLowerCase().endsWith(ext))) {
    return messages.unsupportedFile(file.name);
  }
  try {
    const network = await importNetwork(file, deps.fetcher);
    const warnings = importWarnings(network);
    if (warnings.length > 0) {
      deps.warn(`${messages.importWarnings(file.name)}\n\n${warnings.join('\n')}`);
    }
    deps.go(network.id);
    return null;
  } catch (error) {
    return explain(error, messages);
  }
}

/** True if a drag carries files, so a drag of text or a node is left alone. */
export function hasFiles(types: ArrayLike<string> | undefined): boolean {
  return !!types && Array.from(types).includes('Files');
}
