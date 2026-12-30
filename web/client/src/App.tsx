import { AccountPage } from './account/AccountPage';
import { useAccount } from './account/AccountProvider';
import { SharedLinkPage } from './account/SharedLinkPage';
import { linkedNetwork } from './account/sharing';
import { TOKENS_PAGE } from './account/tokens';
import { TokensPage } from './account/TokensPage';
import { editorUrl, openedUrl } from './api';
import { Editor } from './Editor';
import { findModel, type GalleryModel } from './gallery/gallery';
import { OpenedToast } from './gallery/OpenedToast';
import { modelRef } from './gallery/model';
import { ModelPage } from './gallery/ModelPage';
import { Home } from './home/Home';
import type { Messages } from './i18n';

export interface AppProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** The network to edit (the page's ?network= parameter); without one the page shows the service's status. */
  networkId?: string | null;
  author?: string;
  /** The page's path; `/account` (#1347) and `/account/tokens` (#1352) are the account's pages, where people can sign in; `/n/<id>` is a share link (#1349). */
  path?: string;
  /** Opens the editor for a network; by default it goes to ?network=<id>. */
  open?: (networkId: string) => void;
  /** The model named by a gallery page's link, `/open?gallery=<id>` (#1800). */
  gallery?: string | null;
  /** The gallery model this page was just opened with, to show its credit. */
  opened?: GalleryModel | null;
  /** Goes to a network opened from the gallery or a URL. */
  goToOpened?: (networkId: string, model: GalleryModel | null) => void;
}

function goTo(networkId: string) {
  location.assign(editorUrl(networkId));
}

const goOpened = (networkId: string, model: GalleryModel | null) => location.assign(openedUrl(networkId, model?.id ?? null));

/**
 * The editor's shell. With a network it shows the canvas; without one, the home page (#904):
 * new network, open or drop a file, examples, and the networks on the server.
 */
export function App({ messages, fetcher = fetch, networkId, author = 'web', path = '/', open = goTo, gallery = null, opened = null, goToOpened = goOpened }: AppProps) {
  const { state } = useAccount();
  if (path === '/account' && state !== 'off') {
    return <AccountPage messages={messages} fetcher={fetcher} />;
  }
  if (path === TOKENS_PAGE && state !== 'off') {
    return <TokensPage messages={messages} fetcher={fetcher} />;
  }
  const linked = linkedNetwork(path);
  if (linked !== null) {
    return <SharedLinkPage messages={messages} networkId={linked} fetcher={fetcher} />;
  }
  if (networkId) {
    return (
      <>
        <Editor networkId={networkId} author={author} messages={messages} />
        {opened && <OpenedToast messages={messages} model={opened} />}
      </>
    );
  }
  const model = modelRef(path);
  if (model !== null) {
    return <ModelPage messages={messages} model={model} fetcher={fetcher} />;
  }
  const link = path === '/open' && gallery !== null ? { model: findModel(gallery) } : null;
  return <Home messages={messages} fetcher={fetcher} open={open} link={link} openedFromGallery={goToOpened} />;
}
