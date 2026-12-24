// The words of the API tokens page (docs/design/web-sign-in-ux.md §10), in the editor's two languages.

import type { Lifetime } from './tokens';

export interface TokenMessages {
  title: string;
  lead: string;
  signInToSee: string;
  empty: string;
  loadFailed: string;
  newTitle: string;
  name: string;
  nameHint: string;
  nameInvalid: string;
  allows: string;
  read: string;
  write: string;
  scopeMissing: string;
  expires: string;
  lifetime: Record<Lifetime, string>;
  create: string;
  tooMany: string;
  copyNow: string;
  tokenLabel: (name: string) => string;
  copy: string;
  copied: string;
  copyFailed: string;
  howToUse: string;
  done: string;
  created: (when: string) => string;
  lastUsed: (when: string) => string;
  neverUsed: string;
  expiresOn: (when: string) => string;
  expiredOn: (when: string) => string;
  revoke: string;
  revokeLabel: (name: string) => string;
  revoked: (name: string) => string;
}

const en: TokenMessages = {
  title: 'API tokens',
  lead: 'A token lets a script use UnBBayes as you, without your browser. Anyone who has it can do what it allows, so keep it like a password.',
  signInToSee: 'Sign in to use API tokens.',
  empty: 'No tokens. Create one to use UnBBayes from Python or scripts.',
  loadFailed: "We couldn't load your tokens. Try again in a minute.",
  newTitle: 'New token',
  name: 'Name',
  nameHint: 'What you will use it for, such as "Laptop". 1 to 40 characters.',
  nameInvalid: 'Use 1 to 40 characters, without line breaks or invisible characters.',
  allows: 'It can',
  read: 'read: open, query and export your networks',
  write: 'write: also create, change and delete them',
  scopeMissing: 'Choose what the token can do.',
  expires: 'Expires after',
  lifetime: { 30: '30 days', 90: '90 days', 365: '1 year' },
  create: 'Create token',
  tooMany: 'You have 20 tokens that work, the most an account can have. Revoke one you no longer need first.',
  copyNow: "Copy your token now. You won't see it again.",
  tokenLabel: (name) => `Token ${name}`,
  copy: 'Copy',
  copied: 'Copied.',
  copyFailed: "The browser didn't allow copying. Select the token and copy it yourself.",
  howToUse: 'In Python, set it as the environment variable UNBBAYES_TOKEN. Never paste it into a notebook file.',
  done: 'Done',
  created: (when) => `Created ${when}`,
  lastUsed: (when) => `Last used ${when}`,
  neverUsed: 'Last used: never',
  expiresOn: (when) => `Expires ${when}`,
  expiredOn: (when) => `Expired ${when}: it no longer works`,
  revoke: 'Revoke',
  revokeLabel: (name) => `Revoke ${name}`,
  revoked: (name) => `${name} no longer works.`,
};

const pt: TokenMessages = {
  title: 'Tokens de API',
  lead: 'Com um token, um script usa o UnBBayes em seu nome, sem o seu navegador. Quem o tiver pode fazer o que ele permite, então guarde-o como uma senha.',
  signInToSee: 'Entre para usar tokens de API.',
  empty: 'Nenhum token. Crie um para usar o UnBBayes no Python ou em scripts.',
  loadFailed: 'Não foi possível carregar seus tokens. Tente de novo em um minuto.',
  newTitle: 'Novo token',
  name: 'Nome',
  nameHint: 'Para que você vai usá-lo, como "Notebook". De 1 a 40 caracteres.',
  nameInvalid: 'Use de 1 a 40 caracteres, sem quebras de linha nem caracteres invisíveis.',
  allows: 'Ele pode',
  read: 'read: abrir, consultar e exportar suas redes',
  write: 'write: também criar, alterar e excluir redes',
  scopeMissing: 'Escolha o que o token pode fazer.',
  expires: 'Expira depois de',
  lifetime: { 30: '30 dias', 90: '90 dias', 365: '1 ano' },
  create: 'Criar token',
  tooMany: 'Você tem 20 tokens que funcionam, o máximo de uma conta. Revogue antes um de que não precisa mais.',
  copyNow: 'Copie seu token agora. Você não o verá de novo.',
  tokenLabel: (name) => `Token ${name}`,
  copy: 'Copiar',
  copied: 'Copiado.',
  copyFailed: 'O navegador não permitiu copiar. Selecione o token e copie você mesmo.',
  howToUse: 'No Python, defina-o como a variável de ambiente UNBBAYES_TOKEN. Nunca o cole em um arquivo de notebook.',
  done: 'Pronto',
  created: (when) => `Criado em ${when}`,
  lastUsed: (when) => `Último uso em ${when}`,
  neverUsed: 'Último uso: nunca',
  expiresOn: (when) => `Expira em ${when}`,
  expiredOn: (when) => `Expirou em ${when}: não funciona mais`,
  revoke: 'Revogar',
  revokeLabel: (name) => `Revogar ${name}`,
  revoked: (name) => `${name} não funciona mais.`,
};

export const tokenMessages = { en, pt };
