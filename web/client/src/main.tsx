import '@fontsource-variable/inter';
import './theme/tokens.css';
import './theme/base.css';

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

import { readOutcome } from './account/account';
import { AccountProvider } from './account/AccountProvider';
import { App } from './App';
import { installCsrf } from './csrf';
import { startVisitCount } from './analytics';
import { tabAuthor } from './Editor';
import { localeFor, messagesFor } from './i18n';
import { startTheme } from './theme/theme';
import { TipProvider } from './shell/Tip';

installCsrf(); // sends the CSRF token a server with sign-in sets; does nothing without one (#1351)
startTheme();
startVisitCount(); // only if this server turns it on (#1398)

const locale = localeFor(navigator.language);
document.documentElement.lang = locale;

// what a sign-in came back with (#1347): read once, and taken out of the address
const arrival = readOutcome(location.href);
if (arrival.url !== location.href) {
  history.replaceState(history.state, '', arrival.url);
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <TipProvider>
      <AccountProvider messages={messagesFor(locale)} outcome={arrival.outcome}>
        <App
          messages={messagesFor(locale)}
          networkId={new URLSearchParams(location.search).get('network')}
          author={tabAuthor()}
          path={location.pathname}
        />
      </AccountProvider>
    </TipProvider>
  </StrictMode>,
);
