// What this browser keeps of edits without an answer (issue #3809), for tests: read and written as another page would.

import { KeptEdits, type UnsentEdit } from '../protocol/unsent';

/** Everything kept for this person, in all places. */
export function keptIn(owner: string, networkId: string): UnsentEdit[] {
  return Object.keys(localStorage).filter((k) => k === `unbbayes.unsent.${owner}.${networkId}` || k.startsWith(`unbbayes.unsent.${owner}.${networkId}.`))
    .flatMap((k) => (JSON.parse(localStorage.getItem(k)!) as { op: UnsentEdit }[]).map((kept) => kept.op));
}

let pages = 0;

/** Keeps edits as a page that is gone now; returns the page's name. */
export function keepAs(owner: string, networkId: string, ops: UnsentEdit[], at = Date.now()): string {
  const page = `gone${++pages}`;
  new KeptEdits(networkId, page, null).put(owner, ops, at);
  return page;
}
