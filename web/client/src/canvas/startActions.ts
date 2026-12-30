// Leaving the open network for another one (#1256): "New network" and "Open a file…" from inside
// the editor, as the start page offers them. Both end by going to the new network's own page, so
// the open network is left as it is (its edits are already on the service).

import { IMPORT_EXTENSIONS, ServiceError, createNetwork, explainServiceError, editorUrl, importNetwork, importWarnings } from '../api';
import { START_PAGE } from '../account/account';
import type { Messages } from '../i18n';

/** What the actions need from the page; tests replace them. */
export interface StartDeps {
  fetcher: typeof fetch;
  /** Shows the network at this id (default: loads its page). */
  go: (networkId: string) => void;
  /** Tells the user something that cannot wait for the next page (default: window.alert). */
  warn: (message: string) => void;
  /** Shows a refusal that has a dialog or toast of its own (#1348); false if it has none. */
  refused?: (error: unknown) => boolean;
}

export const defaultStartDeps: StartDeps = {
  fetcher: (...args) => fetch(...args),
  go: (networkId) => location.assign(START_PAGE + editorUrl(networkId)),
  warn: (message) => window.alert(message),
};

/** Why a start action failed, in the user's words; null if that is shown already. */
function explain(error: unknown, messages: Messages, deps: StartDeps): string | null {
  if (deps.refused?.(error)) {
    return null;
  }
  if (error instanceof ServiceError) {
    return explainServiceError(error, messages);
  }
  return messages.unreachable;
}

/**
 * Starts a new, empty network and goes to it.
 *
 * @returns the message to show; null on success, or if the refusal is shown already
 */
export async function startNew(messages: Messages, deps: StartDeps): Promise<string | null> {
  try {
    deps.go((await createNetwork(messages.newNetworkName, deps.fetcher)).id);
    return null;
  } catch (error) {
    return explain(error, messages, deps);
  }
}

/**
 * Reads a .net, .net.gz, .dne or .xml file into a new network and goes to it. The reader's warnings,
 * if any, are shown first, since the next page would lose them.
 *
 * @returns the message to show; null on success, or if the refusal is shown already
 */
export async function startFromFile(file: File, messages: Messages, deps: StartDeps): Promise<string | null> {
  if (!IMPORT_EXTENSIONS.some((ext) => file.name.toLowerCase().endsWith(ext))) {
    return messages.unsupportedFile(file.name);
  }
  try {
    const network = await importNetwork(file, deps.fetcher);
    const warnings = importWarnings(network, messages);
    if (warnings.length > 0) {
      deps.warn(`${messages.importWarnings(file.name)}\n\n${warnings.join('\n')}`);
    }
    deps.go(network.id);
    return null;
  } catch (error) {
    return explain(error, messages, deps);
  }
}

/** True if a drag carries files, so a drag of text or a node is left alone. */
export function hasFiles(types: ArrayLike<string> | undefined): boolean {
  return !!types && Array.from(types).includes('Files');
}
