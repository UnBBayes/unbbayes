// The page of a gallery model, /g/<id>@<version> (#1339, docs/design/web-gallery.md): the editor, for looking only, with
// the button that makes the person's own copy. Opening the page makes nothing.
import { useEffect, useMemo, useRef, useState } from 'react';

import { useAccount } from '../account/AccountProvider';
import { START_PAGE } from '../account/account';
import { ServiceError, copyModel, editorUrl, explainServiceError } from '../api';
import { Canvas } from '../canvas/Canvas';
import type { Messages } from '../i18n';
import { NetworkStore } from '../protocol/store';
import { CopyLinks } from './CopyLinks';
import { ModelQuestion } from './ModelQuestion';
import { loadModel, ownCopy, type Model, type OwnCopy } from './model';
import { staticSocket } from './staticSocket';

export interface ModelPageProps {
  messages: Messages;
  /** `<id>@<version>`. */
  model: string;
  fetcher?: typeof fetch;
  /** Opens a network that there already is. */
  open?: (id: string) => void;
}

const openNetwork = (id: string) => location.assign(`${START_PAGE}${editorUrl(id)}`);

export function ModelPage({ messages, model: ref, fetcher = fetch, open = openNetwork }: ModelPageProps) {
  const words = messages.gallery;
  // null while it loads; 'gone' if there is no such model, 'failed' if it could not be asked
  const [loaded, setLoaded] = useState<Model | 'gone' | 'failed' | null>(null);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let live = true;
    setLoaded(null);
    loadModel(ref, fetcher).then(
      (model) => live && setLoaded(model),
      (error: unknown) => live && setLoaded(error instanceof ServiceError && error.status === 404 ? 'gone' : 'failed'),
    );
    return () => {
      live = false;
    };
  }, [ref, attempt, fetcher]);

  if (loaded === null) {
    return (
      <main className="model-message">
        <p role="status">{words.modelLoading}</p>
      </main>
    );
  }
  if (loaded === 'gone' || loaded === 'failed') {
    const gone = loaded === 'gone';
    return (
      <main className="model-message">
        <h1>{gone ? words.modelGone : words.modelFailed}</h1>
        <p>{gone ? words.modelGoneWhy : words.modelFailedWhy}</p>
        {gone ? (
          <a className="ub-button" href={START_PAGE}>
            {words.browseModels}
          </a>
        ) : (
          <button type="button" className="ub-button" onClick={() => setAttempt((n) => n + 1)}>
            {words.tryAgain}
          </button>
        )}
      </main>
    );
  }
  return <Shown key={loaded.ref} messages={messages} model={loaded} fetcher={fetcher} open={open} />;
}

function Shown({ messages, model, fetcher, open }: { messages: Messages; model: Model; fetcher: typeof fetch; open: (id: string) => void }) {
  const { notify, refused, goWith } = useAccount();
  const [socket] = useState(() => staticSocket(model));
  const [store] = useState(
    () => new NetworkStore({ networkId: model.doc.networkId, author: 'model', url: () => model.ref, socketFactory: () => socket, locks: null }),
  );
  const [noBeliefs, setNoBeliefs] = useState('error' in model.beliefs);
  const [retrying, setRetrying] = useState(false);
  const retryBeliefs = async () => {
    setRetrying(true);
    // if it fails again, the strip stays as it is and the button works again
    const again = await loadModel(model.ref, fetcher).catch(() => null);
    if (again && !('error' in again.beliefs)) {
      socket.update(again);
      setNoBeliefs(false);
    }
    setRetrying(false);
  };
  useEffect(() => {
    store.connect();
    return () => store.close();
  }, [store]);
  const [copying, setCopying] = useState(false);
  // a second click can come before the page shows the first, and would make a new visitor's second copy
  const busy = useRef(false);
  const evidence = Object.keys(model.doc.evidence).length > 0;
  const [own, setOwn] = useState<OwnCopy | null | undefined>(undefined);
  const [asked, setAsked] = useState(0);
  useEffect(() => {
    let live = true;
    void ownCopy(model.ref, fetcher).then((copy) => live && setOwn(copy));
    return () => {
      live = false;
    };
  }, [model.ref, fetcher, asked]);
  // Back from the copy can bring this page out of the browser's cache as it was left, with the button still busy
  useEffect(() => {
    const again = (event: PageTransitionEvent) => {
      if (event.persisted) {
        busy.current = false;
        setCopying(false);
        // the button waits again until the answer
        setOwn(undefined);
        // there is a copy now, or it has changed
        setAsked((n) => n + 1);
      }
    };
    window.addEventListener('pageshow', again);
    return () => window.removeEventListener('pageshow', again);
  }, []);
  const openCopy = async (reuse = true) => {
    // until it is known which copy there is, the button waits
    if (busy.current || own === undefined) {
      return;
    }
    busy.current = true;
    setCopying(true);
    try {
      if (reuse && own?.untouched) {
        // asked again: changed since the page asked, in another tab or on another device, it is opened as it is, because
        // the server reuses only an untouched one and would make a new, blank copy
        const now = await ownCopy(model.ref, fetcher);
        if (now) {
          // an untouched one is asked for all the same, as that starts a guest's 7 days again (design §2); it isn't a
          // new copy, so it opens with no note (§5)
          open(now.untouched ? (await copyModel(model.ref, fetcher)).id : now.id);
          return;
        }
      }
      const copy = await copyModel(model.ref, fetcher, reuse);
      goWith(evidence ? messages.gallery.copyWithEvidence : messages.gallery.copyWithout, copy.id);
    } catch (error) {
      busy.current = false;
      setCopying(false);
      if (!refused(error)) {
        notify({ text: error instanceof ServiceError ? explainServiceError(error, messages) : messages.unreachable, problem: true });
      }
    }
  };
  // everything that says why it can't be used says it of a model, not of a shared network
  const forModel = useMemo(() => ({ ...messages, account: { ...messages.account, viewOnlyWhy: messages.gallery.modelWhy } }), [messages]);
  // a link that ends in ?copy=1 opens the page with the question; closing it drops that from the address
  const [asking, setAsking] = useState(() => new URLSearchParams(location.search).get('copy') === '1');
  const [linking, setLinking] = useState(false);
  const closeQuestion = () => {
    setAsking(false);
    history.replaceState(history.state, '', location.pathname);
  };
  const shown = { version: model.version, openCopy: () => void openCopy(), newCopy: () => void openCopy(false), own, copying, evidence, about: model.about, retrying, retryBeliefs: noBeliefs ? () => void retryBeliefs() : undefined, ask: () => setAsking(true), copyLink: () => setLinking(true) };
  return (
    <>
      {linking && <CopyLinks messages={messages} model={model.ref} version={model.version} onClose={() => setLinking(false)} />}
      {asking && <ModelQuestion messages={messages} name={model.doc.name ?? ''} model={shown} onClose={closeQuestion} />}
      <Canvas store={store} messages={forModel} model={shown} />
    </>
  );
}
