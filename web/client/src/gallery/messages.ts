// The words of "From the gallery or a URL" (#1800; the spec is the product designer's comment on the issue).
import type { GalleryModel } from './gallery';

export interface GalleryMessages {
  /** For credit(): the word between the last two authors. */
  and: string;
  open: string;
  /** Under *Browse the gallery* on the start page (#4042). */
  browseHint: string;
  /** A model's page, /g/<id>@<version> (#1339, docs/design/web-gallery.md §9). */
  modelLoading: string;
  modelStripLabel: string;
  modelStatus: (version: number) => string;
  modelWhy: string;
  guestKeeps: string;
  openModelCopy: string;
  openingCopy: string;
  copyWithEvidence: string;
  copyWithout: string;
  modelGone: string;
  modelGoneWhy: string;
  browseModels: string;
  modelFailed: string;
  modelFailedWhy: string;
  /** The panel "About this model". */
  about: string;
  aboutTitle: string;
  version: string;
  changes: string;
  startingEvidence: string;
  noEvidence: string;
  citation: string;
  copyCitation: string;
  citationCopied: string;
  beliefsNotLoaded: string;
  /** What the strip says of a copy there is. */
  youChanged: (date: string) => string;
  youUntouched: string;
  browserChanged: (date: string) => string;
  browserUntouched: string;
  openYourCopy: string;
  openThatCopy: string;
  makeAnotherCopy: string;
  makeNewCopy: string;
  /** The question "Open a copy?", and the note's button when it asks first. */
  askTitle: (name: string) => string;
  askWhy: string;
  askEvidence: (evidence: string) => string;
  askGuest: string;
  askSignIn: string;
  onlyLook: string;
  openCopyAsk: string;
  youHaveCopy: string;
  browserHasCopy: string;
  /** Copy link: the button of the top bar and its window. */
  copyLink: string;
  copyLinkTitle: string;
  linkToLook: string;
  linkForClass: string;
  linkStays: (version: number) => string;
  linkGuest: string;
  copyLinkButton: string;
  linkWasCopied: string;
  linkNotCopied: string;
  /** Opens the same window as `open`, from the line about files. */
  fromUrl: string;
  /** Below the start page's models: how many more the window has. */
  more: (count: number) => string;
  close: string;
  cancel: string;
  back: string;
  tryAgain: string;
  opensInNewTab: string;
  search: string;
  noMatch: string;
  models: string;
  nodes: (n: number) => string;
  source: string;
  sourceOf: (title: string) => string;
  chip: Record<GalleryModel['licence'], string>;
  or: string;
  url: string;
  urlWarning: string;
  urlOpen: string;
  notHttps: string;
  notAFormat: (formats: string) => string;
  modelTitle: (title: string) => string;
  modelBy: string;
  licence: string;
  licenceText: Record<GalleryModel['licence'], string>;
  fromSource: string;
  bnlearn: string;
  ownExample: string;
  comesWithUs: string;
  opensOurCopy: string;
  cite: string;
  openModel: string;
  opening: string;
  downloading: (host: string) => string;
  reading: (file: string) => string;
  checked: string;
  converting: string;
  mismatch: string;
  pickedMismatch: (title: string) => string;
  anotherFile: string;
  oursNotLoaded: string;
  oursDamaged: string;
  openAnyway: string;
  down: (status: string) => string;
  offline: string;
  broken: string;
  blocked: string;
  blockedUrl: string;
  tooLarge: (size: string) => string;
  cannotCheck: string;
  unreadable: (reason: string, formats: string) => string;
  viewSource: string;
  report: string;
  sourcePage: string;
  download: string;
  openFile: string;
  unknownModel: string;
  opened: (title: string, credit: string) => string;
}

const en: GalleryMessages = {
  and: 'and',
  open: 'From the gallery or a URL…',
  browseHint: 'Ready-made networks to look at and copy',
  modelLoading: 'Loading the model…',
  modelStripLabel: 'Gallery model',
  modelStatus: (version) => `Gallery model, version ${version}`,
  modelWhy: 'You can look at this model, not change it. To try evidence, open a copy.',
  guestKeeps: 'As a guest, you keep it for 7 days after your last edit, in this browser only.',
  openModelCopy: 'Open a copy',
  openingCopy: 'Opening…',
  copyWithEvidence: "This is your copy, with the model's starting evidence. The model hasn't changed.",
  copyWithout: "This is your copy. The model hasn't changed.",
  modelGone: "This model isn't in the gallery",
  modelGoneWhy: 'The link may be incomplete. Ask the person who sent it, or look in the gallery.',
  browseModels: 'Browse the gallery',
  modelFailed: "We couldn't load this model.",
  modelFailedWhy: 'Check your connection and try again.',
  about: 'About',
  aboutTitle: 'About this model',
  version: 'Version',
  changes: 'Changes',
  startingEvidence: 'Starting evidence',
  noEvidence: 'None',
  citation: 'Citation',
  copyCitation: 'Copy the citation',
  citationCopied: 'Citation copied.',
  beliefsNotLoaded: "We couldn't load the beliefs.",
  youChanged: (date) => `You have a copy of this model, last changed ${date}.`,
  youUntouched: 'You have a copy of this model, with no changes yet.',
  browserChanged: (date) => `This browser has a copy, last changed ${date}. If it isn't yours, make a new one.`,
  browserUntouched: 'This browser has a copy that nobody has changed yet.',
  openYourCopy: 'Open your copy',
  openThatCopy: 'Open that copy',
  makeAnotherCopy: 'Make another copy',
  makeNewCopy: 'Make a new copy',
  askTitle: (name) => `Open a copy of "${name}"?`,
  askWhy: 'Everybody works in their own copy. The model stays as it is.',
  askEvidence: (evidence) => `It starts with this evidence: ${evidence}.`,
  askGuest: 'As a guest, you keep a copy for 7 days after your last edit, in this browser only.',
  askSignIn: 'To keep it longer, sign in.',
  onlyLook: 'Only look',
  openCopyAsk: 'Open a copy…',
  youHaveCopy: 'You have a copy',
  browserHasCopy: 'This browser has a copy',
  copyLink: 'Copy link…',
  copyLinkTitle: 'Copy a link to this model',
  linkToLook: 'To look at it',
  linkForClass: 'For a class: it asks everybody to open their own copy',
  linkStays: (version) => `Both links stay on version ${version}, even when a newer version is out.`,
  linkGuest: 'Without an account, a copy is kept for 7 days after its last edit. For a longer course, ask people to sign in first.',
  copyLinkButton: 'Copy',
  linkWasCopied: 'Link copied.',
  linkNotCopied: "The browser didn't allow copying. Select the link and copy it yourself.",
  fromUrl: 'From a URL…',
  more: (count) => `There are ${count} more models, and you can open a file from any address.`,
  close: 'Close',
  cancel: 'Cancel',
  back: 'Back to the list',
  tryAgain: 'Try again',
  opensInNewTab: 'opens in a new tab',
  search: 'Search models…',
  noMatch: 'No model has that name.',
  models: 'Gallery models',
  nodes: (n) => `${n} nodes`,
  source: 'Source',
  sourceOf: (title) => `Source of ${title}`,
  chip: { own: 'LGPL', permitted: 'permitted', 'not-stated': 'not stated' },
  or: 'or',
  url: 'URL',
  urlWarning: "A file from any address opens without a check: UnBBayes can't confirm it's what you expect.",
  urlOpen: 'Open',
  notHttps: 'Type an address that starts with https://.',
  notAFormat: (formats) => `The address must end in a file that UnBBayes reads: ${formats}.`,
  modelTitle: (title) => `Open "${title}"`,
  modelBy: 'Model by',
  licence: 'Licence',
  licenceText: {
    own: "UnBBayes's own file, LGPL",
    permitted: 'Redistribution permitted by the author (M. Scutari, 2026)',
    'not-stated': 'Not stated by the source: for your own use; cite the paper.',
  },
  fromSource: "Your browser downloads the file from the source and checks it's the expected file before opening it.",
  bnlearn: 'bnlearn repository',
  ownExample: "UnBBayes's own example",
  comesWithUs: 'This model comes with UnBBayes.',
  opensOurCopy: "This opens UnBBayes's own copy of the model, not the file at the source.",
  cite: 'Cite the model if you use it in your work.',
  openModel: 'Open model',
  opening: 'Opening…',
  downloading: (host) => `Downloading from ${host}…`,
  reading: (file) => `Reading ${file}…`,
  checked: "✓ Checked: it's the expected file",
  converting: 'Converting…',
  mismatch: "This file isn't the one we expected: the source may have changed it. UnBBayes didn't open it.",
  pickedMismatch: (title) => `This isn't the file we expected for ${title}. You can still open it, but UnBBayes can't confirm what it is.`,
  anotherFile: 'Choose another file…',
  oursNotLoaded: "UnBBayes couldn't load its copy of this model. Check your connection and try again.",
  oursDamaged: "UnBBayes's copy of this model is damaged, so it wasn't opened.",
  openAnyway: 'Open it anyway',
  down: (status) => `The source didn't answer (${status}). Try again later, or download the file from its page.`,
  offline: "You're offline. Connect and try again.",
  broken: 'The connection was lost before the whole file arrived. Try again.',
  blocked: "Your browser couldn't get the file: the source may not allow it, or may not be answering. Download the file from its page, then open it here. UnBBayes checks that it's the expected one.",
  blockedUrl: "Your browser couldn't get the file: the source may not allow it, or may not be answering. Download the file from its page, then open it here.",
  tooLarge: (size) => `The file is larger than ${size}, the most you can open here.`,
  cannotCheck: "This page isn't on https, so the browser can't check the file. UnBBayes didn't open it.",
  unreadable: (reason, formats) => `UnBBayes couldn't read this file: ${reason} It reads ${formats}.`,
  viewSource: 'View source',
  report: 'Report it',
  sourcePage: 'Source page',
  download: 'Download the file',
  openFile: 'Open a file…',
  unknownModel: "That link names a model that isn't in this gallery. Choose one here.",
  opened: (title, credit) => `Opened ${title}. Credit: ${credit}.`,
};

const pt: GalleryMessages = {
  and: 'e',
  open: 'Da galeria ou de uma URL…',
  browseHint: 'Redes prontas para ver e copiar',
  modelLoading: 'Carregando o modelo…',
  modelStripLabel: 'Modelo da galeria',
  modelStatus: (version) => `Modelo da galeria, versão ${version}`,
  modelWhy: 'Você pode ver este modelo, mas não mudá-lo. Para testar evidências, abra uma cópia.',
  guestKeeps: 'Como visitante, você fica com ela por 7 dias depois da sua última edição, só neste navegador.',
  openModelCopy: 'Abrir uma cópia',
  openingCopy: 'Abrindo…',
  copyWithEvidence: 'Esta é a sua cópia, com as evidências iniciais do modelo. O modelo não mudou.',
  copyWithout: 'Esta é a sua cópia. O modelo não mudou.',
  modelGone: 'Este modelo não está na galeria',
  modelGoneWhy: 'O link pode estar incompleto. Fale com quem o enviou ou procure na galeria.',
  browseModels: 'Ver a galeria',
  modelFailed: 'Não foi possível carregar este modelo.',
  modelFailedWhy: 'Verifique sua conexão e tente de novo.',
  about: 'Sobre',
  aboutTitle: 'Sobre este modelo',
  version: 'Versão',
  changes: 'Alterações',
  startingEvidence: 'Evidências iniciais',
  noEvidence: 'Nenhuma',
  citation: 'Citação',
  copyCitation: 'Copiar a citação',
  citationCopied: 'Citação copiada.',
  beliefsNotLoaded: 'Não foi possível carregar as crenças.',
  youChanged: (date) => `Você tem uma cópia deste modelo, alterada pela última vez em ${date}.`,
  youUntouched: 'Você tem uma cópia deste modelo, ainda sem alterações.',
  browserChanged: (date) => `Este navegador tem uma cópia, alterada pela última vez em ${date}. Se ela não é sua, crie uma nova.`,
  browserUntouched: 'Este navegador tem uma cópia que ninguém alterou ainda.',
  openYourCopy: 'Abrir sua cópia',
  openThatCopy: 'Abrir essa cópia',
  makeAnotherCopy: 'Criar outra cópia',
  makeNewCopy: 'Criar uma cópia nova',
  askTitle: (name) => `Abrir uma cópia de "${name}"?`,
  askWhy: 'Cada pessoa trabalha na própria cópia. O modelo continua como está.',
  askEvidence: (evidence) => `Ela começa com esta evidência: ${evidence}.`,
  askGuest: 'Como visitante, você fica com uma cópia por 7 dias depois da sua última edição, só neste navegador.',
  askSignIn: 'Para ficar com ela por mais tempo, entre na sua conta.',
  onlyLook: 'Só ver',
  openCopyAsk: 'Abrir uma cópia…',
  youHaveCopy: 'Você tem uma cópia',
  browserHasCopy: 'Este navegador tem uma cópia',
  copyLink: 'Copiar link…',
  copyLinkTitle: 'Copiar um link para este modelo',
  linkToLook: 'Para ver o modelo',
  linkForClass: 'Para uma turma: pede que cada pessoa abra a própria cópia',
  linkStays: (version) => `Os dois links continuam na versão ${version}, mesmo quando sair uma versão mais nova.`,
  linkGuest: 'Sem conta, uma cópia é mantida por 7 dias depois da última edição. Em um curso mais longo, peça que as pessoas entrem na conta antes.',
  copyLinkButton: 'Copiar',
  linkWasCopied: 'Link copiado.',
  linkNotCopied: 'O navegador não permitiu copiar. Selecione o link e copie você mesmo.',
  fromUrl: 'De uma URL…',
  more: (count) => `Há mais ${count} modelos, e você pode abrir um arquivo de qualquer endereço.`,
  close: 'Fechar',
  cancel: 'Cancelar',
  back: 'Voltar à lista',
  tryAgain: 'Tentar de novo',
  opensInNewTab: 'abre em uma nova aba',
  search: 'Buscar modelos…',
  noMatch: 'Nenhum modelo tem esse nome.',
  models: 'Modelos da galeria',
  nodes: (n) => `${n} nós`,
  source: 'Fonte',
  sourceOf: (title) => `Fonte de ${title}`,
  chip: { own: 'LGPL', permitted: 'permitida', 'not-stated': 'não informada' },
  or: 'ou',
  url: 'URL',
  urlWarning: 'Um arquivo de qualquer endereço abre sem conferência: o UnBBayes não pode confirmar que é o esperado.',
  urlOpen: 'Abrir',
  notHttps: 'Digite um endereço que comece com https://.',
  notAFormat: (formats) => `O endereço deve terminar em um arquivo que o UnBBayes lê: ${formats}.`,
  modelTitle: (title) => `Abrir "${title}"`,
  modelBy: 'Modelo de',
  licence: 'Licença',
  licenceText: {
    own: 'Arquivo do próprio UnBBayes, LGPL',
    permitted: 'Redistribuição permitida pelo autor (M. Scutari, 2026)',
    'not-stated': 'Não informada pela fonte: para uso próprio; cite o artigo.',
  },
  fromSource: 'O seu navegador baixa o arquivo da fonte e confere se é o arquivo esperado antes de abri-lo.',
  bnlearn: 'Repositório bnlearn',
  ownExample: 'Exemplo do próprio UnBBayes',
  comesWithUs: 'Este modelo vem com o UnBBayes.',
  opensOurCopy: 'Isto abre a cópia do próprio UnBBayes, não o arquivo da fonte.',
  cite: 'Cite o modelo se usá-lo no seu trabalho.',
  openModel: 'Abrir modelo',
  opening: 'Abrindo…',
  downloading: (host) => `Baixando de ${host}…`,
  reading: (file) => `Lendo ${file}…`,
  checked: '✓ Conferido: é o arquivo esperado',
  converting: 'Convertendo…',
  mismatch: 'Este não é o arquivo que esperávamos: a fonte pode tê-lo alterado. O UnBBayes não o abriu.',
  pickedMismatch: (title) => `Este não é o arquivo que esperávamos para ${title}. Você ainda pode abri-lo, mas o UnBBayes não pode confirmar o que ele é.`,
  anotherFile: 'Escolher outro arquivo…',
  oursNotLoaded: 'O UnBBayes não conseguiu carregar a própria cópia deste modelo. Verifique a conexão e tente de novo.',
  oursDamaged: 'A cópia do UnBBayes deste modelo está danificada e não foi aberta.',
  openAnyway: 'Abrir mesmo assim',
  down: (status) => `A fonte não respondeu (${status}). Tente mais tarde ou baixe o arquivo pela página dela.`,
  offline: 'Você está sem conexão. Conecte-se e tente de novo.',
  broken: 'A conexão caiu antes de o arquivo chegar inteiro. Tente de novo.',
  blocked: 'Seu navegador não conseguiu baixar o arquivo: a fonte pode não permitir ou pode não estar respondendo. Baixe o arquivo pela página da fonte e abra-o aqui. O UnBBayes confere se é o arquivo esperado.',
  blockedUrl: 'Seu navegador não conseguiu baixar o arquivo: a fonte pode não permitir ou pode não estar respondendo. Baixe o arquivo pela página da fonte e abra-o aqui.',
  tooLarge: (size) => `O arquivo tem mais de ${size}, o máximo que você pode abrir aqui.`,
  cannotCheck: 'Esta página não está em https, então o navegador não pode conferir o arquivo. O UnBBayes não o abriu.',
  unreadable: (reason, formats) => `O UnBBayes não conseguiu ler este arquivo: ${reason} Ele lê ${formats}.`,
  viewSource: 'Ver a fonte',
  report: 'Relatar o problema',
  sourcePage: 'Página da fonte',
  download: 'Baixar o arquivo',
  openFile: 'Abrir um arquivo…',
  unknownModel: 'Esse link indica um modelo que não está nesta galeria. Escolha um aqui.',
  opened: (title, credit) => `${title} foi aberto. Crédito: ${credit}.`,
};

export const galleryMessages = { en, pt };
