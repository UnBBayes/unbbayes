// The words of the site footer and the cookie bar (docs/design/web-sign-in-ux.md §11 and §11a), in the editor's two languages.

export interface PrivacyMessages {
  /** The footer's name for a screen reader. */
  footerLabel: string;
  privacy: string;
  /** The link that shows the bar again, and the bar's name for a screen reader. */
  cookies: string;
  /** The whole name, not *Terms*: that could be taken for the licence beside it (#3863). */
  terms: string;
  /** In the sign-in dialog, around the link with the name above. */
  acceptTerms: { before: string; after: string };
  /** The same for guests, in their banner. */
  guestAcceptsTerms: { before: string; after: string };
  /** In the sign-in dialog of the public copy, for whoever isn't signed in (#3892). */
  minimumAge: string;
  licence: string;
  source: string;
  /** *For example*, because the list is not complete: the privacy notice has it, and a host may set a cookie of its own. */
  bar: string;
  /** Only on a server that counts page views (#1398). */
  counted: string;
  ok: string;
}

const en: PrivacyMessages = {
  footerLabel: 'About this site',
  privacy: 'Privacy',
  cookies: 'Cookies',
  terms: 'Terms of use',
  acceptTerms: { before: 'By signing in, you accept the ', after: '.' },
  minimumAge: 'To make an account, you must be at least 17.',
  guestAcceptsTerms: { before: 'By using this site, you accept the ', after: '.' },
  licence: 'Licence',
  source: 'Source',
  bar: 'UnBBayes uses only the cookies it needs to work, for example to keep you signed in, to keep the networks you made or opened as a guest, and to protect forms. No ads.',
  counted: 'Page views are counted without cookies.',
  ok: 'OK',
};

const pt: PrivacyMessages = {
  footerLabel: 'Sobre este site',
  privacy: 'Privacidade',
  cookies: 'Cookies',
  terms: 'Termos de uso',
  acceptTerms: { before: 'Ao entrar, você aceita os ', after: '.' },
  minimumAge: 'Para criar uma conta, é preciso ter pelo menos 17 anos.',
  guestAcceptsTerms: { before: 'Ao usar este site, você aceita os ', after: '.' },
  licence: 'Licença',
  source: 'Código-fonte',
  bar: 'O UnBBayes usa só os cookies de que precisa para funcionar, por exemplo para manter sua conta aberta, guardar as redes que você criou ou abriu como visitante e proteger formulários. Sem anúncios.',
  counted: 'As visitas às páginas são contadas sem cookies.',
  ok: 'OK',
};

export const privacyMessages = { en, pt };
