// The words of the sign-in screens (docs/design/web-sign-in-ux.md), in the editor's two languages.
import type { OutcomeKind } from './account';

/** An outcome that is not a success, so the page has to explain it. */
export type Problem = Exclude<OutcomeKind, 'done' | 'linked'>;

export interface AccountMessages {
  signIn: string;
  dialogTitle: string;
  dialogLead: string;
  signInAgainLead: string;
  continueWith: (provider: string) => string;
  whatWeKeep: string;
  privacyNotice: string;
  opensInNewTab: string;
  keepAsGuest: string;
  notNow: string;
  close: string;
  tryAgain: string;
  signedInAs: (name: string) => string;
  linked: (provider: string) => string;
  /** Names the provider, or says "the provider" when the address named none this server has. */
  problem: Record<Problem, (provider: string | null) => string>;
  menuLabel: (name: string) => string;
  signedInWith: (provider: string) => string;
  accountPage: string;
  signOut: string;
  signOutFailed: string;
  signInToSee: string;
  nameTitle: string;
  nameLabel: string;
  nameHint: string;
  save: string;
  saved: string;
  nameInvalid: string;
  methodsTitle: string;
  methodsLead: string;
  linkedOn: (when: string) => string;
  notHere: string;
  link: (provider: string) => string;
  unlink: string;
  unlinkLabel: (provider: string) => string;
  unlinked: (provider: string) => string;
  lastMethod: string;
  sessionsTitle: string;
  sessionsLead: string;
  sessionsCheck: string;
  signOutEverywhere: string;
  signedOutElsewhere: string;
  failed: string;
}

const en: AccountMessages = {
  signIn: 'Sign in',
  dialogTitle: 'Sign in to UnBBayes',
  dialogLead: 'Keep your networks on any browser, share them, and use the API.',
  signInAgainLead: 'To change how you sign in, first sign in again. This keeps someone else from changing it if you left a browser open.',
  continueWith: (provider) => `Continue with ${provider}`,
  whatWeKeep: 'We keep your name and an ID from the provider. No e-mail, no password.',
  privacyNotice: 'Privacy notice',
  opensInNewTab: 'opens in a new tab',
  keepAsGuest: 'Keep using as a guest',
  notNow: 'Not now',
  close: 'Close',
  tryAgain: 'Try again',
  signedInAs: (name) => `Signed in as ${name}.`,
  linked: (provider) => `You can now sign in with ${provider} too.`,
  problem: {
    failed: (p) => `Sign-in with ${p ?? 'the provider'} didn't finish. Try again, or use another provider.`,
    error: () => "We couldn't sign you in right now. Your work here is safe; try again in a minute.",
    busy: () => 'Too many sign-ins were started from here. Wait a minute, then try again.',
    expired: () => 'This page had been open for too long. Try again now.',
    'link-failed': (p) => `Linking ${p ?? 'the provider'} didn't finish. Nothing changed; you can try again.`,
    'link-error': (p) => `We couldn't link ${p ?? 'the provider'} right now. Nothing changed; try again in a minute.`,
    'link-taken': (p) => `That ${p ?? 'provider'} account already opens another UnBBayes account, so it wasn't linked.`,
    'link-exists': (p) => `Another ${p ?? 'provider'} account is already linked. Unlink it first to use this one.`,
    'sign-in-again': () => 'Sign in again first.',
  },
  menuLabel: (name) => `Account: ${name}`,
  signedInWith: (provider) => `Signed in with ${provider}`,
  accountPage: 'Account and sign-in',
  signOut: 'Sign out',
  signOutFailed: "We couldn't sign you out. You're still signed in; try again.",
  signInToSee: 'Sign in to see your account.',
  nameTitle: 'Name',
  nameLabel: 'Display name',
  nameHint: '1 to 40 characters.',
  save: 'Save',
  saved: 'Name saved.',
  nameInvalid: 'Use 1 to 40 characters, without line breaks or invisible characters.',
  methodsTitle: 'Sign-in methods',
  methodsLead: "Link a second method. If you lose access to one, the other still signs you in; we can't recover accounts any other way.",
  linkedOn: (when) => `Linked on ${when}`,
  notHere: 'This server no longer offers it, so it can’t sign you in.',
  link: (provider) => `Link ${provider}`,
  unlink: 'Unlink',
  unlinkLabel: (provider) => `Unlink ${provider}`,
  unlinked: (provider) => `${provider} no longer signs you in.`,
  lastMethod: "This is your only way in, so it can't be unlinked. Link another first.",
  sessionsTitle: 'Sessions',
  sessionsLead: 'Sign out this browser and every other one that is signed in to your account.',
  sessionsCheck: "If you think someone else got in, first check the sign-in methods above and unlink any you don't recognise: a linked method still works after signing out.",
  signOutEverywhere: 'Sign out everywhere',
  signedOutElsewhere: "You've been signed out. Sign in again to go on.",
  failed: "That didn't work. Try again in a minute.",
};

const pt: AccountMessages = {
  signIn: 'Entrar',
  dialogTitle: 'Entrar no UnBBayes',
  dialogLead: 'Mantenha suas redes em qualquer navegador, compartilhe-as e use a API.',
  signInAgainLead: 'Para mudar como você entra, entre de novo primeiro. Isso impede que outra pessoa mude algo se você deixou um navegador aberto.',
  continueWith: (provider) => `Continuar com ${provider}`,
  whatWeKeep: 'Guardamos seu nome e um identificador do provedor. Nem e-mail, nem senha.',
  privacyNotice: 'Aviso de privacidade',
  opensInNewTab: 'abre em uma nova aba',
  keepAsGuest: 'Continuar como visitante',
  notNow: 'Agora não',
  close: 'Fechar',
  tryAgain: 'Tentar de novo',
  signedInAs: (name) => `Você entrou como ${name}.`,
  linked: (provider) => `Agora você também pode entrar com ${provider}.`,
  problem: {
    failed: (p) => `A entrada com ${p ?? 'o provedor'} não foi concluída. Tente de novo ou use outro provedor.`,
    error: () => 'Não foi possível entrar agora. Seu trabalho aqui está seguro; tente de novo em um minuto.',
    busy: () => 'Muitas entradas foram iniciadas daqui. Espere um minuto e tente de novo.',
    expired: () => 'Esta página ficou aberta por tempo demais. Tente de novo agora.',
    'link-failed': (p) => `A vinculação com ${p ?? 'o provedor'} não foi concluída. Nada mudou; você pode tentar de novo.`,
    'link-error': (p) => `Não foi possível vincular ${p ?? 'o provedor'} agora. Nada mudou; tente de novo em um minuto.`,
    'link-taken': (p) => `Essa conta ${p ? `do ${p}` : 'do provedor'} já abre outra conta do UnBBayes, por isso não foi vinculada.`,
    'link-exists': (p) => `Outra conta ${p ? `do ${p}` : 'do provedor'} já está vinculada. Desvincule-a antes de usar esta.`,
    'sign-in-again': () => 'Entre de novo primeiro.',
  },
  menuLabel: (name) => `Conta: ${name}`,
  signedInWith: (provider) => `Você entrou com ${provider}`,
  accountPage: 'Conta e formas de entrar',
  signOut: 'Sair',
  signOutFailed: 'Não foi possível sair. Você continua conectado; tente de novo.',
  signInToSee: 'Entre para ver sua conta.',
  nameTitle: 'Nome',
  nameLabel: 'Nome de exibição',
  nameHint: 'De 1 a 40 caracteres.',
  save: 'Salvar',
  saved: 'Nome salvo.',
  nameInvalid: 'Use de 1 a 40 caracteres, sem quebras de linha nem caracteres invisíveis.',
  methodsTitle: 'Formas de entrar',
  methodsLead: 'Vincule uma segunda forma. Se você perder o acesso a uma, a outra ainda funciona; não temos outro jeito de recuperar contas.',
  linkedOn: (when) => `Vinculada em ${when}`,
  notHere: 'Este servidor não a oferece mais, então ela não serve para entrar.',
  link: (provider) => `Vincular ${provider}`,
  unlink: 'Desvincular',
  unlinkLabel: (provider) => `Desvincular ${provider}`,
  unlinked: (provider) => `Você não entra mais com ${provider}.`,
  lastMethod: 'É sua única forma de entrar, então não pode ser desvinculada. Vincule outra antes.',
  sessionsTitle: 'Sessões',
  sessionsLead: 'Sair deste navegador e de todos os outros em que sua conta está aberta.',
  sessionsCheck: 'Se você acha que outra pessoa entrou, confira antes as formas de entrar acima e desvincule as que não reconhece: uma forma vinculada continua funcionando depois de sair.',
  signOutEverywhere: 'Sair de todos os lugares',
  signedOutElsewhere: 'Sua sessão terminou. Entre de novo para continuar.',
  failed: 'Não funcionou. Tente de novo em um minuto.',
};

export const accountMessages = { en, pt };
