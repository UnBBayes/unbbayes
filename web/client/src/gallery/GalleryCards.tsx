// The gallery's models on the start page (#1339, docs/design/web-gallery.md §6): the smallest first, each with a link
// to its page. They stand in place of the examples where the server lists its models.
import { useEffect, useState } from 'react';

import { EXAMPLES } from '../home/examples';
import type { Messages } from '../i18n';
import { findModel } from './gallery';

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

export function GalleryCards({ messages, models }: { messages: Messages; models: ListedModel[] }) {
  const words = messages.gallery;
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
      {cards.map(({ model, nodes, licence }) => (
        <li key={model.ref} className="home-example">
          <a className="home-card-action" href={`/g/${model.ref}`}>
            {model.name}
          </a>
          <p>
            {nodes !== undefined && `${messages.nodeCount(nodes)} · `}
            {licence && model.version === 1 ? words.licenceText[licence] : model.licence}
          </p>
        </li>
      ))}
    </ul>
  );
}
