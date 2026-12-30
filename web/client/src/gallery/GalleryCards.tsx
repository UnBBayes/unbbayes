// The gallery's models on the start page (#1339, docs/design/web-gallery.md §6): the smallest first, each with a link
// to its page. They stand in place of the examples where the server lists its models.
import { useEffect, useRef, useState } from 'react';

import { useAccount } from '../account/AccountProvider';
import { START_PAGE } from '../account/account';
import { ServiceError, copyModel, explainServiceError } from '../api';
import { EXAMPLES } from '../home/examples';
import type { Messages } from '../i18n';
import { findModel } from './gallery';
import { ownCopy, startsWithEvidence, type OwnCopy } from './model';

/** A model as GET /api/gallery lists it: its newest version. */
export interface ListedModel {
  ref: string;
  id: string;
  version: number;
  name: string;
  licence: string;
}

/** The server's models; null while it is asked, and where it lists none: the gallery is off, or it couldn't be asked. */
export function useGalleryModels(fetcher: typeof fetch): ListedModel[] | null {
  const [models, setModels] = useState<ListedModel[] | null>(null);
  useEffect(() => {
    let live = true;
    void (async () => {
      const response = await fetcher('/api/gallery');
      const list: unknown = response.ok ? await response.json() : null;
      if (live && Array.isArray(list) && list.length > 0 && list.every((m) => typeof m?.ref === 'string' && typeof m?.name === 'string')) {
        setModels(list as ListedModel[]);
      }
    })().catch(() => undefined);
    return () => {
      live = false;
    };
  }, [fetcher]);
  return models;
}

/** The models that are UnBBayes's own files and aren't in the catalogue of the window *From the gallery or a URL…*. */
const OURS = [...EXAMPLES, { id: 'base-rate', nodes: 2 }];

/** The copies this browser or account has, of any model: empty while it is asked, and where the server can't say. */
function useOwnCopies(fetcher: typeof fetch): OwnCopy[] {
  const [copies, setCopies] = useState<OwnCopy[]>([]);
  useEffect(() => {
    let live = true;
    void (async () => {
      const response = await fetcher('/api/networks?from=*');
      const list: unknown = response.ok ? await response.json() : null;
      if (live && Array.isArray(list)) {
        setCopies(list as OwnCopy[]);
      }
    })().catch(() => undefined);
    return () => {
      live = false;
    };
  }, [fetcher]);
  return copies;
}

export interface GalleryCardsProps {
  messages: Messages;
  models: ListedModel[];
  fetcher?: typeof fetch;
  /** Opens a network. */
  open: (networkId: string) => void;
  /** Loads a page of this site; tests replace it. */
  go?: (address: string) => void;
}

const goTo = (address: string) => location.assign(address);

export function GalleryCards({ messages, models, fetcher = fetch, open, go = goTo }: GalleryCardsProps) {
  const words = messages.gallery;
  const { state, account, notify, refused, goWith } = useAccount();
  const guest = state === 'on' && !account?.signedIn;
  const copies = useOwnCopies(fetcher);
  /** The model whose copy is being opened. */
  const [opening, setOpening] = useState<string | null>(null);
  const busy = useRef(false);
  // coming back with the browser's Back, the page may be as it was left, still "Opening…"
  useEffect(() => {
    const shown = (event: PageTransitionEvent) => {
      if (event.persisted) {
        busy.current = false;
        setOpening(null);
      }
    };
    window.addEventListener('pageshow', shown);
    return () => window.removeEventListener('pageshow', shown);
  }, []);
  const openCopy = async (ref: string) => {
    if (busy.current) {
      return;
    }
    busy.current = true;
    setOpening(ref);
    try {
      // asked at the click: the server reuses only an untouched copy, so with a changed one it would make a new, blank
      // copy. The model's page then asks which.
      const now = await ownCopy(ref, fetcher);
      if (now && !now.untouched) {
        go(`${START_PAGE}g/${ref}?copy=1`);
        return;
      }
      if (now) {
        // the untouched copy there is: asked for all the same, as that starts a guest's 7 days again (design §2), and
        // opened with no note, as it isn't a new one (§5)
        open((await copyModel(ref, fetcher)).id);
        return;
      }
      const [copy, evidence] = await Promise.all([copyModel(ref, fetcher), startsWithEvidence(ref, fetcher)]);
      // the same note as from the model's page (design §5): without it a beginner doesn't see why results have evidence
      goWith(evidence ? words.copyWithEvidence : words.copyWithout, copy.id);
    } catch (error) {
      busy.current = false;
      setOpening(null);
      if (!refused(error)) {
        notify({ text: error instanceof ServiceError ? explainServiceError(error, messages) : messages.unreachable, problem: true });
      }
    }
  };
  // the size and the licence's words are this page's: the server's list has no size, and only the file's licence
  const cards = models
    .map((model) => {
      const known = findModel(model.id);
      const own = OURS.find((o) => o.id === model.id);
      return { model, nodes: known?.nodes ?? own?.nodes, licence: known?.licence ?? (own && ('own' as const)) };
    })
    .sort((a, b) => (a.nodes ?? Infinity) - (b.nodes ?? Infinity));
  return (
    <ul className="home-examples">
      {cards.map(({ model, nodes, licence }) => {
        const mine = copies.filter((copy) => copy.from === model.ref);
        const changed = mine.some((copy) => !copy.untouched);
        return (
        <li key={model.ref} className="home-example">
          <a className="home-card-action" href={`/g/${model.ref}`}>
            {model.name}
          </a>
          <p>
            {nodes !== undefined && `${messages.nodeCount(nodes)} · `}
            {licence && model.version === 1 ? words.licenceText[licence] : model.licence}
          </p>
          {mine.length > 0 && <p>{guest ? words.browserHasCopy : words.youHaveCopy}</p>}
          <button
            type="button"
            className="ub-button home-card-copy"
            aria-label={`${opening === model.ref ? words.openingCopy : changed ? words.openCopyAsk : words.openModelCopy}: ${model.name}`}
            aria-disabled={opening !== null}
            onClick={() => (changed ? go(`${START_PAGE}g/${model.ref}?copy=1`) : void openCopy(model.ref))}
          >
            {opening === model.ref ? words.openingCopy : changed ? words.openCopyAsk : words.openModelCopy}
          </button>
        </li>
        );
      })}
    </ul>
  );
}
