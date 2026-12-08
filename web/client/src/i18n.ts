// User-visible strings in English and Portuguese (AGENTS.md rule 7). Every UI text goes here.

export type Locale = 'en' | 'pt';

/** Every text the UI shows; each locale must have all of them. */
export interface Messages {
  title: string;
  subtitle: string;
  checking: string;
  connected: (actions: number) => string;
  unreachable: string;
  /** The canvas (#795). */
  canvasLabel: string;
  canvasHint: string;
  /** New nodes are named newNodeBase1, newNodeBase2, ... and get these states. */
  newNodeBase: string;
  newNodeStates: string[];
  statusConnecting: string;
  statusReady: string;
  statusClosed: string;
  cycle: (from: string, to: string) => string;
  rejected: (action: string, message: string) => string;
  /** Undo step names for gestures sent as one batch. */
  deleteStep: string;
  moveStep: string;
  /** Evidence (#798). */
  observe: (node: string, state: string) => string;
  clearFinding: (node: string, state: string) => string;
  ruledOut: (node: string, state: string) => string;
  softEvidence: string;
  clearEvidence: string;
  updating: string;
  probabilityOfEvidence: (p: number) => string;
  beliefsError: (message: string) => string;
}

/** A probability with four significant digits, in the locale's number format. */
function formatProbability(p: number, locale: Locale): string {
  return p.toLocaleString(locale === 'pt' ? 'pt-BR' : 'en-US', { maximumSignificantDigits: 4 });
}

const messages: Record<Locale, Messages> = {
  en: {
    title: 'UnBBayes',
    subtitle: 'Bayesian networks in the browser',
    checking: 'Connecting to the service…',
    connected: (actions: number) => `Connected to the service: ${actions} actions available.`,
    unreachable: 'The service cannot be reached. Start it with mvn spring-boot:run in web/server.',
    canvasLabel: 'Network canvas',
    canvasHint: 'Double-click to add a node. Drag from the bottom of a node to another to add an arc. Select and press Delete to remove.',
    newNodeBase: 'Node',
    newNodeStates: ['yes', 'no'],
    statusConnecting: 'Connecting…',
    statusReady: 'Connected',
    statusClosed: 'Disconnected',
    cycle: (from: string, to: string) => `An arc from ${from} to ${to} would make a cycle.`,
    rejected: (action: string, message: string) => `The service refused ${action}: ${message}`,
    deleteStep: 'Delete',
    moveStep: 'Move nodes',
    observe: (node: string, state: string) => `Observe ${node} = ${state}`,
    clearFinding: (node: string, state: string) => `${node} = ${state} is observed. Click to clear it.`,
    ruledOut: (node: string, state: string) => `${node} = ${state} is ruled out. Click to observe it instead.`,
    softEvidence: 'soft evidence',
    clearEvidence: 'Clear evidence',
    updating: 'Updating beliefs…',
    probabilityOfEvidence: (p: number) => `P(evidence) = ${formatProbability(p, 'en')}`,
    beliefsError: (message: string) => `Beliefs could not be computed: ${message}`,
  },
  pt: {
    title: 'UnBBayes',
    subtitle: 'Redes bayesianas no navegador',
    checking: 'Conectando ao serviço…',
    connected: (actions: number) => `Conectado ao serviço: ${actions} ações disponíveis.`,
    unreachable: 'Não foi possível acessar o serviço. Inicie-o com mvn spring-boot:run em web/server.',
    canvasLabel: 'Área de edição da rede',
    canvasHint: 'Clique duas vezes para adicionar um nó. Arraste da parte de baixo de um nó até outro para adicionar um arco. Selecione e pressione Delete para remover.',
    newNodeBase: 'No',
    newNodeStates: ['sim', 'não'],
    statusConnecting: 'Conectando…',
    statusReady: 'Conectado',
    statusClosed: 'Desconectado',
    cycle: (from: string, to: string) => `Um arco de ${from} para ${to} criaria um ciclo.`,
    rejected: (action: string, message: string) => `O serviço recusou ${action}: ${message}`,
    deleteStep: 'Remover',
    moveStep: 'Mover nós',
    observe: (node: string, state: string) => `Observar ${node} = ${state}`,
    clearFinding: (node: string, state: string) => `${node} = ${state} está observado. Clique para limpar.`,
    ruledOut: (node: string, state: string) => `${node} = ${state} está descartado. Clique para observá-lo.`,
    softEvidence: 'evidência suave',
    clearEvidence: 'Limpar evidências',
    updating: 'Atualizando crenças…',
    probabilityOfEvidence: (p: number) => `P(evidência) = ${formatProbability(p, 'pt')}`,
    beliefsError: (message: string) => `Não foi possível calcular as crenças: ${message}`,
  },
};

/** The locale for a browser language such as "pt-BR"; English unless it is Portuguese. */
export function localeFor(language: string | undefined): Locale {
  return language?.toLowerCase().startsWith('pt') ? 'pt' : 'en';
}

export function messagesFor(locale: Locale): Messages {
  return messages[locale];
}
