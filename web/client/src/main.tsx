import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

import { App } from './App';
import { localeFor, messagesFor } from './i18n';

const locale = localeFor(navigator.language);
document.documentElement.lang = locale;

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App messages={messagesFor(locale)} />
  </StrictMode>,
);
