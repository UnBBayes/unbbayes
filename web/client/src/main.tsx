import '@fontsource-variable/inter';
import './theme/tokens.css';
import './theme/base.css';

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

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

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <TipProvider>
      <App messages={messagesFor(locale)} networkId={new URLSearchParams(location.search).get('network')} author={tabAuthor()} />
    </TipProvider>
  </StrictMode>,
);
