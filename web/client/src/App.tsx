import { AccountPage } from './account/AccountPage';
import { useAccount } from './account/AccountProvider';
import { TOKENS_PAGE } from './account/tokens';
import { TokensPage } from './account/TokensPage';
import { editorUrl } from './api';
import { Editor } from './Editor';
import { Home } from './home/Home';
import type { Messages } from './i18n';

export interface AppProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** The network to edit (the page's ?network= parameter); without one the page shows the service's status. */
  networkId?: string | null;
  author?: string;
  /** The page's path; `/account` (#1347) and `/account/tokens` (#1352) are the account's pages, where people can sign in. */
  path?: string;
  /** Opens the editor for a network; by default it goes to ?network=<id>. */
  open?: (networkId: string) => void;
}

function goTo(networkId: string) {
  location.assign(editorUrl(networkId));
}

/**
 * The editor's shell. With a network it shows the canvas; without one, the home page (#904):
 * new network, open or drop a file, examples, and the networks on the server.
 */
export function App({ messages, fetcher = fetch, networkId, author = 'web', path = '/', open = goTo }: AppProps) {
  const { state } = useAccount();
  if (path === '/account' && state !== 'off') {
    return <AccountPage messages={messages} fetcher={fetcher} />;
  }
  if (path === TOKENS_PAGE && state !== 'off') {
    return <TokensPage messages={messages} fetcher={fetcher} />;
  }
  if (networkId) {
    return <Editor networkId={networkId} author={author} messages={messages} />;
  }
  return <Home messages={messages} fetcher={fetcher} open={open} />;
}
