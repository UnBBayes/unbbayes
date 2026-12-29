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
import { readOpened } from './gallery/OpenedToast';
import { tabAuthor } from './Editor';
import { localeFor, messagesFor } from './i18n';
import { PrivacyProvider } from './privacy/PrivacyProvider';
import { startTheme } from './theme/theme';
import { TipProvider } from './shell/Tip';

installCsrf(); // sends the CSRF token a server with sign-in sets; does nothing without one (#1351)
startTheme();
startVisitCount(); // only if this server turns it on (#1398)

const locale = localeFor(navigator.language);
document.documentElement.lang = locale;

// what a sign-in came back with (#1347): read once, and taken out of the address
const arrival = readOutcome(location.href);
// and the gallery model this page was opened with (#1800), in the same way
const { opened, url: address } = readOpened(arrival.url);
if (address !== location.href) {
  history.replaceState(history.state, '', address);
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <TipProvider>
      <AccountProvider messages={messagesFor(locale)} outcome={arrival.outcome}>
        <PrivacyProvider messages={messagesFor(locale)}>
          <App
            messages={messagesFor(locale)}
            networkId={new URLSearchParams(location.search).get('network')}
            author={tabAuthor()}
            path={location.pathname}
            gallery={new URLSearchParams(location.search).get('gallery')}
            opened={opened}
          />
        </PrivacyProvider>
      </AccountProvider>
    </TipProvider>
  </StrictMode>,
);
