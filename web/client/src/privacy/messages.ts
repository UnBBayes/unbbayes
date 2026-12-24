// The words of the site footer and the cookie bar (docs/design/web-sign-in-ux.md §11 and §11a), in the editor's two languages.

export interface PrivacyMessages {
  /** The footer's name for a screen reader. */
  footerLabel: string;
  privacy: string;
  /** The link that shows the bar again, and the bar's name for a screen reader. */
  cookies: string;
  licence: string;
  source: string;
  bar: string;
  /** Only on a server that counts page views (#1398). */
  counted: string;
  ok: string;
}

const en: PrivacyMessages = {
  footerLabel: 'About this site',
  privacy: 'Privacy',
  cookies: 'Cookies',
  licence: 'Licence',
  source: 'Source',
  bar: 'UnBBayes uses only the cookies it needs to work: to keep you signed in, keep guest networks, and protect forms. No ads.',
  counted: 'Page views are counted without cookies.',
  ok: 'OK',
};

const pt: PrivacyMessages = {
  footerLabel: 'Sobre este site',
  privacy: 'Privacidade',
  cookies: 'Cookies',
  licence: 'Licença',
  source: 'Código-fonte',
  bar: 'O UnBBayes usa só os cookies de que precisa para funcionar: para manter sua conta aberta, guardar redes de visitantes e proteger formulários. Sem anúncios.',
  counted: 'As visitas às páginas são contadas sem cookies.',
  ok: 'OK',
};

export const privacyMessages = { en, pt };
