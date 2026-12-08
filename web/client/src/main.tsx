import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

import { App } from './App';
import { tabAuthor } from './Editor';
import { localeFor, messagesFor } from './i18n';

const locale = localeFor(navigator.language);
document.documentElement.lang = locale;

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App messages={messagesFor(locale)} networkId={new URLSearchParams(location.search).get('network')} author={tabAuthor()} />
  </StrictMode>,
);
