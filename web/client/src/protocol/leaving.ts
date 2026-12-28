// What the page does with the edits that the server doesn't have yet when somebody leaves it (issue #3809): it keeps them in
// this browser, and asks first if one has waited for long or can't be kept.

import type { NetworkStore } from './store';

/** True once the person chose to sign out, which leaves the page without a question. */
let quiet = false;

/** The page is about to go away because the person signed out: their edits are kept, and nothing is asked. */
export function leaveQuietly(): void {
  quiet = true;
}

/** Looks after the store's edits whenever the page goes away or into the background, until the returned function is called. */
export function watchLeaving(store: NetworkStore): () => void {
  const ask = (event: BeforeUnloadEvent) => {
    // keep first: only then is it known whether they could be
    if (store.keepToLeave() && !quiet) {
      event.preventDefault();
      event.returnValue = ''; // for browsers that don't look at preventDefault here
    }
    // runs if the person stays, and perhaps while the page still goes: pagehide keeps them again then
    setTimeout(() => store.stayed());
  };
  let asking = false;
  // only while an edit waits: with this listener some browsers can't bring the page back at once with Back
  const update = () => {
    const wanted = store.pending.length > 0;
    if (wanted !== asking) {
      asking = wanted;
      if (wanted) {
        window.addEventListener('beforeunload', ask);
      } else {
        window.removeEventListener('beforeunload', ask);
      }
    }
  };
  // a phone can end a page in the background without a word
  const hidden = () => {
    if (document.visibilityState === 'hidden') {
      store.hidden();
    }
  };
  const gone = () => store.left();
  const back = (event: PageTransitionEvent) => {
    if (event.persisted) {
      quiet = false;
      store.cameBack();
    }
  };
  const unsubscribe = store.subscribe(update);
  update();
  document.addEventListener('visibilitychange', hidden);
  window.addEventListener('pagehide', gone);
  window.addEventListener('pageshow', back);
  return () => {
    unsubscribe();
    window.removeEventListener('beforeunload', ask);
    document.removeEventListener('visibilitychange', hidden);
    window.removeEventListener('pagehide', gone);
    window.removeEventListener('pageshow', back);
  };
}
