// User-visible strings in English and Portuguese (AGENTS.md rule 7). Every UI text goes here.

import { accountMessages, type AccountMessages } from './account/messages';
import { tokenMessages, type TokenMessages } from './account/tokenMessages';
import type { MissingUtilities } from './canvas/graph';
import { privacyMessages, type PrivacyMessages } from './privacy/messages';
import { galleryMessages, type GalleryMessages } from './gallery/messages';

export type Locale = 'en' | 'pt';

/** What the reader of a file says about it, as the server sends it. */
export type FileWarning = { message: string; messagePt?: string };

/** Every text the UI shows; each locale must have all of them. */
export interface Messages {
  /** The sign-in screens and the account page (#1347). */
  account: AccountMessages;
  /** The API tokens page (#1352). */
  tokens: TokenMessages;
  /** The site footer and the cookie bar (#3558). */
  privacy: PrivacyMessages;
  /** From the gallery or a URL (#1800). */
  gallery: GalleryMessages;
  title: string;
  subtitle: string;
  checking: string;
  connected: (actions: number) => string;
  /** The build, for bug reports (#990): the web service's and the core's versions. */
  versions: (web: string, core: string) => string;
  unreachable: string;
  /** The canvas (#795). */
  canvasLabel: string;
  canvasHint: string;
  /** New nodes are named newNodeBase1, newNodeBase2, ... and get these states. */
  newNodeBase: string;
  newNodeStates: string[];
  statusConnecting: string;
  statusReady: string;
  /** An edit has waited for the server for a while (#3809). */
  statusSaving: string;
  statusNotSaved: string;
  statusClosed: string;
  cycle: (from: string, to: string) => string;
  rejected: (action: string, message: string) => string;
  /** Undo step names for gestures sent as one batch. */
  deleteStep: string;
  moveStep: string;
  colourHeading: string;
  colourLabel: string;
  colourApply: string;
  colourDefault: string;
  arrangeMenu: string;
  arrangeHint: string;
  arrangeStep: string;
  alignLeft: string;
  alignCenter: string;
  alignRight: string;
  alignTop: string;
  alignMiddle: string;
  alignBottom: string;
  distributeHorizontally: string;
  distributeVertically: string;
  /** The node panel (#797). */
  panelLabel: (node: string) => string;
  nameLabel: string;
  saveDetails: string;
  descriptionLabel: string;
  /** The node's type ("chance", "decision" or "utility") in words. */
  nodeKind: (type: string) => string;
  /** Hint for screen readers on a state chip. */
  stateMoveHint: string;
  revert: string;
  reorderKeepsTables: string;
  reorderNeedsTables: string;
  invalidName: string;
  statesHeading: string;
  stateLabel: (n: number) => string;
  removeState: (state: string) => string;
  addState: string;
  applyStates: string;
  /** New states are named newStateBase3, newStateBase4, ... */
  newStateBase: string;
  statesTooFew: string;
  statesEmpty: string;
  statesInvalid: string;
  statesDuplicate: string;
  statesResetTable: string;
  /** Explanation nodes (#970). */
  explanationHeading: string;
  explanationToggle: string;
  explanationText: string;
  explanationPhrases: string;
  explanationNoPhrases: string;
  explanationAddPhrase: string;
  explanationEvidenceNode: string;
  explanationType: string;
  explanationRemovePhrase: (node: string) => string;
  explanationPhraseText: (node: string) => string;
  explanationDuplicate: (node: string) => string;
  explanationSave: string;
  /** The hierarchy of folders (#969). */
  folderLabel: string;
  folderTopLevel: string;
  folderMove: string;
  folderTaken: (name: string) => string;
  evidenceTypeName: (type: string) => string;
  tableHeading: string;
  /** Influence diagrams (#908). */
  utilityTableHeading: string;
  decisionNoTable: string;
  distributionHeading: string;
  distributionReadOnly: string;
  distributionFormula: (continuousParents: string[]) => string;
  distributionGiven: (given: string) => string;
  distributionNoParents: string;
  distributionMean: string;
  distributionVariance: string;
  distributionConstant: (parent: string) => string;
  utilityDefault: string;
  /** The same for somebody who only looks (#3892). */
  utilityDefaultRead: string;
  utilityHeading: string;
  utilityCellLabel: (row: number) => string;
  utilityMustBeNumber: string;
  optionsHeading: string;
  toolDecision: string;
  toolUtility: string;
  newDecisionBase: string;
  newUtilityBase: string;
  utilityNoChildren: (name: string) => string;
  expectedUtilityOf: (node: string, option: string, value: string) => string;
  bestOption: string;
  /** What an option shows instead of its expected utility when the evidence is impossible under it (#3490). */
  impossibleOption: string;
  impossibleOptionOf: (node: string, option: string) => string;
  /** Why a decision has no expected utilities yet, and what to do about it; the desktop's words (#3528). */
  missingUtilities: (node: string, missing: MissingUtilities) => string;
  missingUtilityOf: (node: string, option: string) => string;
  /** Why no option is the best: this evidence depends on the decision (#3528). */
  noBestOption: (node: string, evidence: string[]) => string;
  /** Why an option has no expected utility once the decision is made; the desktop's words (#3521). */
  notChosenOption: (node: string, chosen: string) => string;
  noExpectedUtilities: (error: string) => string;
  tableLoading: string;
  tableDefault: string;
  cellLabel: (state: string, row: number) => string;
  /** A cell in the desktop layout: its state and the parents' states ("" with no parents). */
  cellGivenLabel: (state: string, given: string) => string;
  probabilityHeading: string;
  tableLayout: string;
  layoutStatesAsRows: string;
  layoutStatesAsColumns: string;
  tableFunctions: string;
  uniform: string;
  uniformHint: string;
  normalizeTable: string;
  normalizeTableHint: string;
  fillZeros: string;
  fillZerosHint: string;
  columnsMustSumToOne: string;
  sumHeading: string;
  normalize: string;
  normalizeRow: (row: number) => string;
  applyTable: string;
  resetTable: string;
  rowsMustSumToOne: string;
  /** Evidence (#798). */
  observe: (node: string, state: string) => string;
  clearFinding: (node: string, state: string) => string;
  ruledOut: (node: string, state: string) => string;
  /** Added to a state's tooltip: how to rule it out (#900). */
  ruleOutHint: string;
  leftPanelLabel: string;
  evidenceTab: string;
  nodesTab: string;
  filterNodes: string;
  noEvidence: string;
  clearAll: string;
  evidenceHint: string;
  noMatch: string;
  evidenceOrder: string;
  orderGraph: string;
  orderAlphabetical: string;
  orderEvidenceFirst: string;
  orderFile: string;
  showLeftPanel: string;
  hideLeftPanel: string;
  softEvidence: string;
  clearEvidence: string;
  /** Soft (likelihood) evidence dialog (#906). */
  softEvidenceOpen: string;
  softEvidenceFor: (node: string) => string;
  softEvidenceTitle: (node: string) => string;
  softEvidenceHint: string;
  conditionalOpen: string;
  conditionalTitle: (node: string) => string;
  conditionalHint: string;
  conditionalGiven: string;
  conditionalNeedsGiven: string;
  conditionalWeightLabel: (node: string, state: string, given: string) => string;
  findingConditional: (given: string) => string;
  softModeLabel: string;
  softModeLikelihood: string;
  softModeJeffrey: string;
  softEvidenceHintJeffrey: string;
  targetHeading: string;
  findingJeffrey: (targets: string) => string;
  stateHeading: string;
  weightHeading: string;
  shareHeading: string;
  weightLabel: (node: string, state: string) => string;
  weightsInvalid: string;
  weightsAllZero: string;
  applyEvidence: string;
  clearNodeEvidence: string;
  cancel: string;
  evidenceHeading: string;
  findingNone: string;
  findingObserved: (state: string) => string;
  findingRuledOut: (state: string) => string;
  findingSoft: (weights: string) => string;
  /** Command palette and shortcuts (#905). */
  paletteLabel: string;
  /** Copy, cut, paste and image export (#909). */
  exportSvg: string;
  exportPng: string;
  imageFailed: (error: string) => string;
  /** Printing (#958). */
  printNetwork: string;
  printTable: string;
  printFailed: (error: string) => string;
  cutStep: string;
  pasteStep: string;
  pasteTooLarge: string;
  /** ⌘C on a student's copy, seen by the teacher of the homework (#3892). */
  nodesNotCopied: string;
  /** ⌘P on a student's copy, seen by the teacher of the homework (#3892). */
  copyNotPrinted: string;
  shortcutCopy: string;
  shortcutCut: string;
  shortcutPaste: string;
  paletteOpen: string;
  palettePlaceholder: string;
  paletteNothing: string;
  paletteFooter: string;
  shortcutsTitle: string;
  shortcutFind: string;
  shortcutFilter: string;
  shortcutSelectAll: string;
  shortcutDelete: string;
  shortcutMove: string;
  shortcutMoveFar: string;
  shortcutEscape: string;
  shortcutRuleOut: string;
  close: string;
  helpMenu: string;
  /** The button for the commands that a narrow window has no room for (#3645). */
  moreMenu: string;
  cmdGoTo: string;
  cmdEditTable: string;
  cmdClearNode: string;
  cmdImpact: string;
  cmdSeparation: string;
  cmdBeliefsView: string;
  cmdCompactView: string;
  /** Analysis panel (#907). */
  analysisLabel: string;
  showAnalysis: string;
  hideAnalysis: string;
  impactTab: string;
  separationTab: string;
  checkTab: string;
  scenariosTab: string;
  scenariosHint: string;
  scenariosLoad: string;
  scenariosLoaded: (file: string, rows: number) => string;
  scenariosTargets: string;
  scenariosRun: string;
  scenariosDownload: string;
  scenariosImpossible: string;
  scenariosNoRows: string;
  scenariosUnknownColumn: (column: string) => string;
  scenariosUnknownState: (row: number, node: string, value: string) => string;
  scenariosMoreProblems: (n: number) => string;
  scenariosTooMany: (rows: number, max: number) => string;
  scenariosFileTooLarge: (megabytes: number) => string;
  scenariosTooBig: string;
  evidenceLoad: string;
  evidenceSave: string;
  evidenceLoaded: (n: number, skipped: string[], more?: number) => string;
  evidenceSaved: (skipped: string[]) => string;
  treeTab: string;
  treeHint: string;
  treeRun: string;
  treeSummary: (cliques: number, separators: number) => string;
  treeClique: (index: number, nodes: string, entries: number) => string;
  treeSeparator: string;
  treeLog: string;
  treeLogTruncated: string;
  analysisRunning: string;
  analysisFailed: (error: string) => string;
  analysisOutdated: string;
  analysisRerun: string;
  impactHint: string;
  impactNoTarget: string;
  impactTarget: string;
  impactState: string;
  impactRun: string;
  impactHeadline: (target: string, state: string, withAll: string, prior: string) => string;
  impactNoEvidence: string;
  impactFinding: string;
  impactWithout: string;
  impactChange: string;
  impactSeparated: string;
  percentagePoints: (value: string) => string;
  separationHint: string;
  nodeHeading: string;
  separationRole: (role: 'x' | 'y' | 'z') => string;
  separationRoleOf: (node: string, role: 'x' | 'y' | 'z') => string;
  separationRun: string;
  separationNeedsX: string;
  separationYes: (x: string, y: string, z: string) => string;
  separationNo: (x: string, y: string, z: string) => string;
  separationFromX: (x: string) => string;
  separationNone: string;
  checkHint: string;
  checkRun: string;
  checkClean: string;
  checkFound: (count: number) => string;
  checkCompiles: string;
  checkDoesNotCompile: string;
  problemKind: (kind: string) => string;
  checkMore: (count: number) => string;
  /** The evaluation tab (#968): the desktop's Evaluate network. */
  evaluationTab: string;
  evaluationHint: string;
  evaluationTarget: string;
  evaluationEvidence: string;
  evaluationCondition: string;
  evaluationCost: string;
  evaluationEvidenceOf: (node: string) => string;
  evaluationConditionOf: (node: string) => string;
  evaluationCostOf: (node: string) => string;
  evaluationNoCondition: string;
  evaluationMethod: string;
  evaluationApproximate: string;
  evaluationExact: string;
  evaluationSampleSize: string;
  evaluationSeed: string;
  evaluationRun: string;
  evaluationProblem: (problem: 'target' | 'evidence' | 'sampleSize' | 'seed' | 'cost') => string;
  evaluationPcc: (pcc: string) => string;
  evaluationStandardError: (error: string) => string;
  evaluationExactNote: string;
  evaluationUnsampled: (states: string) => string;
  evaluationMatrix: string;
  evaluationMatrixHint: string;
  evaluationPointsTo: (state: string) => string;
  evaluationTrue: (state: string) => string;
  evaluationRanking: string;
  evaluationPccWithout: string;
  evaluationImprovement: string;
  evaluationPccAlone: string;
  evaluationCostRate: string;
  undo: string;
  redo: string;
  undoHint: string;
  redoHint: string;
  /** Undo or redo was refused because someone else changed this node since. */
  undoChanged: (node: string) => string;
  /** The last edit can't be taken back, so undo starts again after it. */
  undoReset: string;
  /** What a continuous node forbids, said before anything is sent (#3742). */
  keptContinuous: (node: string) => string;
  keptParent: (node: string, child: string) => string;
  keptArc: (from: string, to: string) => string;
  noArcContinuous: (node: string) => string;
  statesContinuousChild: (node: string, child: string) => string;
  /** Before a delete or a cut that can't be undone, because the undo would be too large to send (#3670). */
  deleteForGood: string;
  cutForGood: string;
  /** Changes that were too large to send; `change` names it if the person made others after it. */
  notMade: (kind: 'change' | 'undo', count: number, change: string | null, needed: number) => string;
  /** A question to the server that was too large. */
  readTooLarge: string;
  updating: string;
  probabilityOfEvidence: (p: number) => string;
  /** The same number when some evidence is soft: the weights' scale makes it a likelihood (#906). */
  likelihoodOfEvidence: (p: number) => string;
  beliefsError: (message: string) => string;
  /** Shown instead of the beliefs error on a network with a continuous node, which the web editor cannot compute beliefs for (#2423). */
  beliefsNeedDesktop: string;
  /** New network, open a file, export (#800). */
  newNetwork: string;
  newNetworkName: string;
  openFile: string;
  /** `size` is the largest file the visitor may import, already written out ("5 MB"). */
  openFileHint: (size: string) => string;
  working: string;
  unsupportedFile: (name: string) => string;
  fileTooLarge: string;
  /** A 429 from creating or importing too fast (#1263), with the seconds to wait when known. */
  creatingTooFast: (seconds: number | null) => string;
  serviceRefused: (message: string, hint: string | null) => string;
  importWarnings: (fileName: string) => string;
  fileWarning: (warning: FileWarning) => string;
  openNetwork: string;
  /** The home page (#904). */
  homeHeading: string;
  homeLead: string;
  newNetworkHint: string;
  openFileFormats: string;
  dropFile: string;
  dropFileHint: string;
  examplesHeading: string;
  /** An example's title and what it is about. */
  example: (id: 'asia' | 'sprinkler' | 'oil' | 'alarm') => { title: string; about: string };
  nodeCount: (n: number) => string;
  networksHeading: string;
  networksEmpty: string;
  /** The list's heading, note and empty state when it holds only what this browser opened (#1918). */
  recentNetworksHeading: string;
  recentNetworksNote: string;
  recentNetworksEmpty: string;
  networksUnavailable: string;
  /** The start page's Delete on a network's row (#1261), its confirmation and its failure. */
  deleteNetwork: string;
  deleteNetworkConfirm: (name: string, days: number) => string;
  deleteNetworkFailed: string;
  /** #1283: an example's unedited copy, a deleted row with Restore, and a failed restore. */
  deleteExampleCopy: string;
  networkDeletedRow: (name: string, days: number) => string;
  restoreNetwork: string;
  restoreFailed: string;
  /** The editor's notice when its network was deleted elsewhere (#1261). */
  networkDeleted: string;
  /** The deleted notice's link to the start page. */
  deletedBackToStart: string;
  untitled: string;
  editCount: (n: number) => string;
  /** When something last changed, relative to now. */
  changedAgo: (when: string, now?: Date) => string;
  exportNet: string;
  exportXml: string;
  exportNetGz: string;
  exportDne: string;
  exportHint: string;
  /** Theme switch (#897): the label names the theme it switches to. */
  switchToDark: string;
  switchToLight: string;
  /** App shell (#898). */
  toolsLabel: string;
  toolSelect: string;
  toolChance: string;
  zoomIn: string;
  zoomOut: string;
  fitView: string;
  exportMenu: string;
  fileMenu: string;
  renameNetwork: string;
  renameNetworkHint: string;
  networkNameLabel: string;
  backToStart: string;
  dropToOpen: string;
  userGuide: string;
  userGuideUrl: string;
  /** The one line the hosted public copy shows on the start page about what it counts and stores (#2137). */
  privacyNote: string;
  privacyLinkText: string;
  privacyUrl: string;
  sizeSummary: (nodes: number, arcs: number) => string;
  dismiss: string;
  /** Node view and minimap (#899). */
  viewLabel: string;
  viewBeliefs: string;
  viewCompact: string;
  minimapLabel: string;
  /** Auto layout (#903). */
  autoLayout: string;
  layoutStep: string;
  layoutFailed: (message: string) => string;
}

/** How long ago {@code when} (an ISO time) was, such as "3 minutes ago" or "yesterday". */
function relativeTime(when: string, now: Date, language: string): string {
  const seconds = (new Date(when).getTime() - now.getTime()) / 1000;
  const format = new Intl.RelativeTimeFormat(language, { numeric: 'auto' });
  const units: [Intl.RelativeTimeFormatUnit, number][] = [
    ['year', 365 * 24 * 3600],
    ['month', 30 * 24 * 3600],
    ['day', 24 * 3600],
    ['hour', 3600],
    ['minute', 60],
  ];
  for (const [unit, size] of units) {
    if (Math.abs(seconds) >= size) {
      return format.format(Math.round(seconds / size), unit);
    }
  }
  return format.format(0, 'second');
}

/** A probability with four significant digits, in the locale's number format. */
function formatProbability(p: number, locale: Locale): string {
  return p.toLocaleString(locale === 'pt' ? 'pt-BR' : 'en-US', { maximumSignificantDigits: 4 });
}

const messages: Record<Locale, Messages> = {
  en: {
    account: accountMessages.en,
    tokens: tokenMessages.en,
    privacy: privacyMessages.en,
    gallery: galleryMessages.en,
    title: 'UnBBayes',
    subtitle: 'Bayesian networks in the browser',
    checking: 'Connecting to the service…',
    connected: (actions: number) => `Connected to the service: ${actions} actions available.`,
    versions: (web, core) => `UnBBayes Web ${web} · core ${core}`,
    unreachable: 'The service cannot be reached. Start it with mvn spring-boot:run in web/server.',
    canvasLabel: 'Network canvas',
    canvasHint: 'Double-click to add a node. Drag from the bottom of a node to another to add an arc. Select and press Delete to remove.',
    newNodeBase: 'Node',
    newNodeStates: ['yes', 'no'],
    statusConnecting: 'Connecting…',
    statusReady: 'Connected',
    statusSaving: 'Saving changes…',
    statusNotSaved: 'Connecting… changes not saved yet',
    statusClosed: 'Disconnected',
    cycle: (from: string, to: string) => `An arc from ${from} to ${to} would make a cycle.`,
    rejected: (action: string, message: string) => `The service refused ${action}: ${message}`,
    deleteStep: 'Delete',
    moveStep: 'Move nodes',
    colourHeading: 'Color',
    colourLabel: 'Node color',
    colourApply: 'Apply color',
    colourDefault: 'Default color',
    arrangeMenu: 'Arrange',
    arrangeHint: 'Align or distribute the selected nodes (select two or more)',
    arrangeStep: 'Arrange nodes',
    alignLeft: 'Align left',
    alignCenter: 'Align centers',
    alignRight: 'Align right',
    alignTop: 'Align top',
    alignMiddle: 'Align middles',
    alignBottom: 'Align bottom',
    distributeHorizontally: 'Distribute horizontally',
    distributeVertically: 'Distribute vertically',
    panelLabel: (node: string) => `Node ${node}`,
    nameLabel: 'Name',
    saveDetails: 'Save',
    descriptionLabel: 'Description',
    nodeKind: (type: string) => ({ chance: 'Chance node', decision: 'Decision node', utility: 'Utility node', continuous: 'Continuous node' })[type] ?? type,
    stateMoveHint: 'Drag, or press Alt with an arrow key, to move this state.',
    revert: 'Revert',
    reorderKeepsTables: 'The new order keeps every probability with its state, in this table and in the children\'s.',
    reorderNeedsTables: 'States can be reordered once every table here and in the children is loaded, and only when all children are chance nodes.',
    invalidName: 'Use letters, digits and _ only, starting with a letter or _, at most 64 characters.',
    statesHeading: 'States',
    stateLabel: (n: number) => `State ${n}`,
    removeState: (state: string) => `Remove state ${state}`,
    addState: 'Add state',
    applyStates: 'Apply states',
    newStateBase: 'state',
    statesTooFew: 'A node needs at least two states.',
    statesEmpty: 'A state needs a name.',
    statesInvalid: 'State names have at most 64 characters, no double quotes, and no spaces at either end.',
    statesDuplicate: 'Each state needs a different name.',
    statesResetTable: 'Adding or removing states resizes this table and the tables of its children; set them again afterwards.',
    explanationHeading: 'Explanation',
    explanationToggle: 'Explanation node',
    explanationText: 'Explanation text',
    explanationPhrases: 'Phrases',
    explanationNoPhrases: 'No phrases yet. A phrase says what evidence on another node means for this one.',
    explanationAddPhrase: 'Add phrase',
    explanationEvidenceNode: 'Evidence node',
    explanationType: 'Evidence type',
    explanationRemovePhrase: (node: string) => `Remove the phrase for ${node}`,
    explanationPhraseText: (node: string) => `Phrase for ${node}`,
    explanationDuplicate: (node: string) => `Two phrases name ${node}; keep one.`,
    explanationSave: 'Save explanation',
    folderLabel: 'Folder',
    folderTopLevel: 'Top level (type Folder / Subfolder to make one)',
    folderMove: 'Move to folder',
    folderTaken: (name: string) => `"${name}" is a node's name or description; pick another folder name.`,
    evidenceTypeName: (type: string) =>
      ({ trigger: 'Trigger', necessary: 'Necessary', complementary: 'Complementary', exclusive: 'Exclusive', na: 'Not applicable' })[type] ?? type,
    tableHeading: 'Probability table',
    utilityTableHeading: 'Utility table',
    decisionNoTable: 'A decision has no table: its options are chosen, and the expected utilities show which is best.',
    distributionHeading: 'Distribution',
    distributionReadOnly: 'This node is continuous. The web editor shows it but cannot change it yet; edit it in the desktop app.',
    distributionFormula: (parents: string[]) => (parents.length === 0 ? '~ N(mean, variance)' : `~ ${parents.map((p, i) => `k${i + 1} * ${p}`).join(' + ')} + N(mean, variance)`),
    distributionGiven: (given: string) => `Given ${given}`,
    distributionNoParents: 'Always',
    distributionMean: 'Mean',
    distributionVariance: 'Variance',
    distributionConstant: (parent: string) => `Multiplier of ${parent}`,
    utilityDefault: 'Every utility is still 0: type the payoff for each combination.',
    utilityDefaultRead: 'Every utility is still 0.',
    utilityHeading: 'Utility',
    utilityCellLabel: (row: number) => `Utility, row ${row}`,
    utilityMustBeNumber: 'Each utility must be a number (negative values are fine).',
    optionsHeading: 'Options',
    toolDecision: 'Decision node (D): click the canvas to place it',
    toolUtility: 'Utility node (U): click the canvas to place it',
    newDecisionBase: 'Decision',
    newUtilityBase: 'Utility',
    utilityNoChildren: (name: string) => `${name} is a utility node: arcs can go into it, not out of it.`,
    expectedUtilityOf: (node: string, option: string, value: string) => `Expected utility of ${node} = ${option}: ${value}`,
    bestOption: 'best',
    impossibleOption: 'impossible',
    impossibleOptionOf: (node: string, option: string) => `${node} = ${option} is impossible with this evidence, so it has no expected utility.`,
    missingUtilities: (node: string, { decide, enter, remove }: MissingUtilities) =>
      remove.length === 0
        ? `No expected utilities for ${node} yet. This network is too large to calculate them while ${decide} is open, so decide ${decide} first.`
        : `No expected utilities for ${node} yet. Decide ${decide}, add evidence on ${enter.length > 2 ? `everything that is known at ${decide}` : enter.join(' and ')}, or remove the evidence ${remove.length > 2 ? `that depends on ${decide}` : `on ${remove.join(' and ')}`}.`,
    missingUtilityOf: (node: string, option: string) => `Expected utility of ${node} = ${option}: not known yet.`,
    noBestOption: (node: string, evidence: string[]) =>
      `No best option for ${node}: ${evidence.length > 2 ? 'some of the evidence depends' : `the evidence on ${evidence.join(' and ')} depends`} on this decision. The numbers answer a what-if. They don't say which option to choose.`,
    notChosenOption: (node: string, chosen: string) => `Not chosen: you decided ${node} = ${chosen}.`,
    noExpectedUtilities: (error: string) => `No expected utilities yet: ${error}`,
    tableLoading: 'Loading the table…',
    tableDefault: 'This is still the default table: every row is uniform.',
    cellLabel: (state: string, row: number) => `P(${state}), row ${row}`,
    cellGivenLabel: (state: string, given: string) => (given ? `P(${state} | ${given})` : `P(${state})`),
    probabilityHeading: 'Probability',
    tableLayout: 'Table layout',
    layoutStatesAsRows: 'States as rows',
    layoutStatesAsColumns: 'States as columns',
    tableFunctions: 'Table functions',
    uniform: 'Uniform',
    uniformHint: 'Make every column uniform.',
    normalizeTable: 'Normalize table',
    normalizeTableHint: 'Divide every column by its sum.',
    fillZeros: 'Zeros → uniform',
    fillZerosHint: 'Share what each column lacks to sum to 1 equally among its zero cells.',
    columnsMustSumToOne: 'Each column must sum to 1 before the table can be applied.',
    sumHeading: 'Sum',
    normalize: 'Normalize',
    normalizeRow: (row: number) => `Normalize row ${row}`,
    applyTable: 'Apply table',
    resetTable: 'Reset',
    rowsMustSumToOne: 'Each row must sum to 1 before the table can be applied.',
    observe: (node: string, state: string) => `Observe ${node} = ${state}`,
    clearFinding: (node: string, state: string) => `${node} = ${state} is observed. Click to clear it.`,
    ruledOut: (node: string, state: string) => `${node} = ${state} is ruled out. Click to observe it instead.`,
    ruleOutHint: '(Alt-click: rule it out)',
    leftPanelLabel: 'Evidence and nodes',
    evidenceTab: 'Evidence',
    nodesTab: 'Nodes',
    filterNodes: 'Filter nodes',
    noEvidence: 'No evidence',
    clearAll: 'Clear all',
    evidenceHint: 'Click a state to observe it, Alt-click to rule it out; click again to clear.',
    noMatch: 'No node matches the filter.',
    evidenceOrder: 'Order',
    orderGraph: 'Graph position',
    orderAlphabetical: 'Alphabetical',
    orderEvidenceFirst: 'Evidence first',
    orderFile: 'File order',
    showLeftPanel: 'Show the evidence panel',
    hideLeftPanel: 'Hide the evidence panel',
    softEvidence: 'soft evidence',
    clearEvidence: 'Clear evidence',
    softEvidenceOpen: 'Soft evidence…',
    softEvidenceFor: (node: string) => `Soft evidence on ${node}…`,
    softEvidenceTitle: (node: string) => `Soft evidence: ${node}`,
    softEvidenceHint: 'Give each state a weight: how likely what you saw is if the node is in that state. Only the ratios matter.',
    conditionalOpen: 'Conditional likelihood…',
    conditionalTitle: (node: string) => `Conditional likelihood: ${node}`,
    conditionalHint: 'Choose the nodes the evidence depends on, then give each state a weight for every combination of their states. They must share a clique with the node, such as its parents.',
    conditionalGiven: 'Given',
    conditionalNeedsGiven: 'Choose at least one node to condition on.',
    conditionalWeightLabel: (node: string, state: string, given: string) => `Weight of ${node} = ${state} given ${given}`,
    findingConditional: (given: string) => `Conditional likelihood given ${given}`,
    softModeLabel: 'Kind of soft evidence',
    softModeLikelihood: 'Likelihood (weights)',
    softModeJeffrey: "Target probabilities (Jeffrey's rule)",
    softEvidenceHintJeffrey: 'Give each state the probability it should end up with, given the other evidence. Values are normalized.',
    targetHeading: 'Target',
    findingJeffrey: (targets: string) => `Soft evidence, target probabilities (${targets})`,
    stateHeading: 'State',
    weightHeading: 'Weight',
    shareHeading: 'Share',
    weightLabel: (node: string, state: string) => `Weight of ${node} = ${state}`,
    weightsInvalid: 'Each weight must be a number of 0 or more.',
    weightsAllZero: 'At least one weight must be more than 0.',
    applyEvidence: 'Apply',
    clearNodeEvidence: 'Clear',
    cancel: 'Cancel',
    evidenceHeading: 'Evidence',
    findingNone: 'No evidence on this node.',
    findingObserved: (state: string) => `Observed: ${state}`,
    findingRuledOut: (state: string) => `Ruled out: ${state}`,
    findingSoft: (weights: string) => `Soft evidence (${weights})`,
    paletteLabel: 'Command palette',
    exportSvg: 'Export image (.svg)',
    exportPng: 'Export image (.png)',
    imageFailed: (error: string) => `The image could not be made: ${error}`,
    printNetwork: 'Print network…',
    printTable: 'Print table…',
    printFailed: (error: string) => `The network could not be printed: ${error}`,
    cutStep: 'Cut',
    pasteStep: 'Paste',
    pasteTooLarge: 'Too much to paste at once: paste fewer nodes, or open the network as a file.',
    nodesNotCopied: "Nodes of this copy can't be copied.",
    copyNotPrinted: "This copy can't be printed.",
    shortcutCopy: 'Copy the selected nodes and the arcs between them',
    shortcutCut: 'Cut the selected nodes',
    shortcutPaste: 'Paste nodes, with their arcs and tables',
    paletteOpen: 'Find',
    palettePlaceholder: 'Find a node or a command…',
    paletteNothing: 'No node or command matches.',
    paletteFooter: '↑↓ to move · Enter to run · Esc to close',
    shortcutsTitle: 'Keyboard shortcuts',
    shortcutFind: 'Find a node (the command palette)',
    shortcutFilter: 'Filter the nodes in the evidence panel',
    shortcutSelectAll: 'Select all nodes',
    shortcutDelete: 'Delete the selection',
    shortcutMove: 'Move the selected nodes',
    shortcutMoveFar: 'Move them further',
    shortcutEscape: 'Back to the select tool; close a dialog',
    shortcutRuleOut: 'Rule a state out',
    close: 'Close',
    helpMenu: 'Help',
    moreMenu: 'More',
    cmdGoTo: 'Go to node',
    cmdEditTable: 'Edit node and table',
    cmdClearNode: 'Clear its evidence',
    cmdImpact: 'Evidence impact on it',
    cmdSeparation: 'What is d-separated from it',
    cmdBeliefsView: 'Show beliefs on the nodes',
    cmdCompactView: 'Show compact nodes',
    analysisLabel: 'Analysis',
    showAnalysis: 'Show the analysis panel',
    hideAnalysis: 'Hide the analysis panel',
    impactTab: 'Evidence impact',
    separationTab: 'Independence',
    checkTab: 'Check',
    scenariosTab: 'Scenarios',
    scenariosHint: 'Load a CSV of cases (a header of node names, one state per cell, ? for unknown; tab, comma or semicolon separated). Each row runs on its own, without the evidence on the network.',
    scenariosLoad: 'Load CSV…',
    scenariosLoaded: (file: string, rows: number) => `${file}: ${rows} ${rows === 1 ? 'scenario' : 'scenarios'}`,
    scenariosTargets: 'Show the probabilities of',
    scenariosRun: 'Run scenarios',
    scenariosDownload: 'Download results',
    scenariosImpossible: 'impossible',
    scenariosNoRows: 'The file needs a header row and at least one scenario.',
    scenariosUnknownColumn: (column: string) => `The column “${column}” is not a chance or decision node of this network.`,
    scenariosUnknownState: (row: number, node: string, value: string) => `Row ${row}: ${node} has no state “${value}”.`,
    scenariosMoreProblems: (n: number) => `…and ${n} more.`,
    scenariosTooMany: (rows: number, max: number) => `The file has ${rows.toLocaleString('en-US')} scenarios; at most ${max.toLocaleString('en-US')} run at once. Split it into smaller files.`,
    scenariosFileTooLarge: (megabytes: number) => `The file is larger than ${megabytes} MB, so it was not read.`,
    scenariosTooBig: 'These scenarios are too large to send at once. Use fewer rows or fewer target nodes.',
    evidenceLoad: 'Load evidence…',
    evidenceSave: 'Save evidence',
    evidenceLoaded: (n: number, skipped: string[], more = 0) =>
      `Loaded ${n} ${n === 1 ? 'finding' : 'findings'}.${skipped.length ? ` Skipped: ${skipped.join(', ')}${more > 0 ? ` …and ${more} more` : ''}.` : ''}`,
    evidenceSaved: (skipped: string[]) => `Only observed states fit the evidence file; left out: ${skipped.join(', ')}.`,
    treeTab: 'Junction tree',
    treeHint: 'Compiles the network and shows its junction tree and the compilation log, as the desktop does. Click a clique to ring its nodes.',
    treeRun: 'Compile and show',
    treeSummary: (cliques: number, separators: number) => `${cliques} ${cliques === 1 ? 'clique' : 'cliques'}, ${separators} ${separators === 1 ? 'separator' : 'separators'}.`,
    treeClique: (index: number, nodes: string, entries: number) => `Clique ${index}: ${nodes} (${entries} entries)`,
    treeSeparator: 'Separator: the nodes this clique shares with the one above',
    treeLog: 'Compilation log',
    treeLogTruncated: 'The log is cut here; it lists every table value of a large network.',
    analysisRunning: 'Working…',
    analysisFailed: (error: string) => `The service could not answer: ${error}`,
    analysisOutdated: 'The network changed since this ran.',
    analysisRerun: 'Run again',
    impactHint: 'Why a probability moved: each finding’s share of the change, and the paths it takes.',
    impactNoTarget: 'Every chance node has evidence, so there is nothing to explain.',
    impactTarget: 'Target',
    impactState: 'State',
    impactRun: 'Explain',
    impactHeadline: (target: string, state: string, withAll: string, prior: string) =>
      `P(${target} = ${state} | evidence) = ${withAll}, prior ${prior}.`,
    impactNoEvidence: 'There is no evidence, so nothing moved it.',
    impactFinding: 'Finding',
    impactWithout: 'Without it',
    impactChange: 'Change',
    impactSeparated: 'd-separated: no effect',
    percentagePoints: (value: string) => `${value} pp`,
    separationHint: 'Which nodes are independent given the observed ones, from the graph alone. Mark X, and optionally Y and the given nodes Z.',
    nodeHeading: 'Node',
    separationRole: (role: 'x' | 'y' | 'z') => (role === 'x' ? 'The nodes asked about' : role === 'y' ? 'The nodes to test against X' : 'The observed (given) nodes'),
    separationRoleOf: (node: string, role: 'x' | 'y' | 'z') => `${node} in ${role.toUpperCase()}`,
    separationRun: 'Test',
    separationNeedsX: 'Mark at least one node as X.',
    separationYes: (x: string, y: string, z: string) => `${x} and ${y} are d-separated${z ? ` given ${z}` : ''}.`,
    separationNo: (x: string, y: string, z: string) => `${x} and ${y} are not d-separated${z ? ` given ${z}` : ''}.`,
    separationFromX: (x: string) => `Nodes d-separated from ${x}:`,
    separationNone: 'None.',
    checkHint: 'Looks for tables left at their defaults, rows that don’t sum to 1, unnamed states, isolated nodes and more. Changes nothing.',
    checkRun: 'Check network',
    checkClean: 'No problems found.',
    checkFound: (count: number) => (count === 1 ? '1 problem found.' : `${count} problems found.`),
    checkCompiles: 'It compiles.',
    checkDoesNotCompile: 'It does not compile.',
    problemKind: (kind: string) =>
      ({
        default_table: 'Table never filled in',
        uniform_table: 'Uniform table',
        rows_not_summing: 'Rows that don’t sum to 1',
        unnamed_state: 'States without names',
        isolated_node: 'Isolated node',
        large_table: 'Very large table',
        does_not_compile: 'Does not compile',
        duplicate_rows: 'Parent with no effect',
        extreme_probability: 'Probability near 0 or 1',
        unreachable_nodes: 'Disconnected part',
        large_clique: 'Very large clique',
      })[kind] ?? kind,
    checkMore: (count: number) => `${count} more not listed.`,
    evaluationTab: 'Evaluation',
    evaluationHint: 'How well observing some nodes would identify the target’s true state, as the desktop’s Evaluate network. Pick the target, mark the evidence nodes, and optionally a condition and a cost per node. Changes nothing.',
    evaluationTarget: 'Target',
    evaluationEvidence: 'Evidence',
    evaluationCondition: 'Condition',
    evaluationCost: 'Cost',
    evaluationEvidenceOf: (node: string) => `${node} is evidence`,
    evaluationConditionOf: (node: string) => `Condition on ${node}`,
    evaluationCostOf: (node: string) => `Cost of observing ${node}`,
    evaluationNoCondition: '—',
    evaluationMethod: 'Method',
    evaluationApproximate: 'Approximate (sampling)',
    evaluationExact: 'Exact',
    evaluationSampleSize: 'Trials',
    evaluationSeed: 'Seed (optional)',
    evaluationRun: 'Evaluate',
    evaluationProblem: (problem) =>
      ({
        target: 'Pick a target.',
        evidence: 'Mark at least one evidence node.',
        sampleSize: 'Trials must be a whole number from 1 to 1,000,000.',
        seed: 'The seed must be a whole number.',
        cost: 'A cost must be a number, 0 or more.',
      })[problem],
    evaluationPcc: (pcc: string) => `Probability of correct classification (PCC): ${pcc}`,
    evaluationStandardError: (error: string) => `Standard error ${error}.`,
    evaluationExactNote: 'Exact: no sampling error.',
    evaluationUnsampled: (states: string) => `Never sampled: ${states}. Their columns are zeros; use more trials.`,
    evaluationMatrix: 'Confusion matrix',
    evaluationMatrixHint: 'Each column is a true state of the target; each row, the state the evidence points to.',
    evaluationPointsTo: (state: string) => `Points to ${state}`,
    evaluationTrue: (state: string) => `True: ${state}`,
    evaluationRanking: 'Evidence nodes, most useful first',
    evaluationPccWithout: 'PCC without it',
    evaluationImprovement: 'Marginal improvement',
    evaluationPccAlone: 'PCC alone',
    evaluationCostRate: 'Cost rate',
    undo: 'Undo',
    redo: 'Redo',
    undoHint: 'Undo (⌘Z / Ctrl+Z)',
    redoHint: 'Redo (⇧⌘Z / Ctrl+Y)',
    undoReset: "That edit can't be undone here, so undo starts again after it.",
    keptContinuous: (node: string) => `Nothing was deleted: ${node} is a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.`,
    keptParent: (node: string, child: string) => `Nothing was deleted: ${node} is a parent of ${child}, a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.`,
    keptArc: (from: string, to: string) => `Nothing was deleted: the arc from ${from} to ${to} belongs to a continuous node, and this page only shows those. You can delete it in the UnBBayes desktop app.`,
    noArcContinuous: (node: string) => `No arc was added: ${node} is a continuous node, and this page only shows those. You can add it in the UnBBayes desktop app.`,
    statesContinuousChild: (node: string, child: string) => `The states weren't changed: ${node} is a parent of ${child}, a continuous node, and this page only shows those. You can change them in the UnBBayes desktop app.`,
    deleteForGood: "Delete the selection? There is too much here to undo in one step, so this can't be undone. To keep a copy, cancel and export the network first.",
    cutForGood: 'Cut the selection? There is too much here to undo in one step, and it may also be too much to paste back, so you could lose it. To keep a copy, cancel and export the network first.',
    notMade: (kind, count, change, needed) => {
      const what = count > 1
        ? `${count} changes were too large to make here in one step, so they weren't made. Make them in smaller steps, or use the UnBBayes desktop app.`
        : kind === 'undo'
          ? "That is too large to undo in one step, so it wasn't undone. Undo starts again from here."
          : "That change is too large to make here in one step, so it wasn't made. Make it in smaller steps, or use the UnBBayes desktop app.";
      const it = count > 1 ? 'them' : 'it';
      const later = needed === 0 ? '' : needed === 1 ? ` 1 later change needed ${it} and wasn't made either.` : ` ${needed} later changes needed ${it} and weren't made either.`;
      return `${change ? `Not made: ${change}. ` : ''}${what}${later}`;
    },
    readTooLarge: 'That is too large to send at once.',
    undoChanged: (node: string) => `Can't take this back: ${node} was changed by someone else since. Edit it by hand instead.`,
    updating: 'Updating beliefs…',
    probabilityOfEvidence: (p: number) => `P(evidence) = ${formatProbability(p, 'en')}`,
    likelihoodOfEvidence: (p: number) => `Likelihood of the evidence = ${formatProbability(p, 'en')}`,
    beliefsError: (message: string) => `Beliefs could not be computed: ${message}`,
    beliefsNeedDesktop: 'Beliefs for a network with continuous nodes need the UnBBayes desktop app. This editor shows the network and its continuous nodes read-only.',
    newNetwork: 'New network',
    newNetworkName: 'Untitled',
    openFile: 'Open a file…',
    openFileHint: (size) => `Opens a .net (Hugin), .dne (Netica) or .xml (XMLBIF) file of up to ${size} as a new network.`,
    working: 'Working…',
    unsupportedFile: (name: string) => `${name} is not a .net, .net.gz, .dne or .xml file.`,
    fileTooLarge: 'The file is too large: the service takes files of up to 5 MB.',
    creatingTooFast: (seconds) =>
      `Too many networks started from here in the last minute. Try again ${seconds ? `in ${seconds} s` : 'in a moment'}.`,
    serviceRefused: (message: string, hint: string | null) => `The service refused it: ${message}${hint ? ` ${hint}` : ''}`,
    importWarnings: (fileName: string) => `${fileName} was opened, with these warnings:`,
    fileWarning: (warning) => warning.message,
    openNetwork: 'Open the network',
    homeHeading: 'Bayesian networks, in the browser',
    homeLead: 'Build a network, enter evidence and read the beliefs. Same engine and same files as UnBBayes for desktop.',
    newNetworkHint: 'Start from an empty canvas',
    openFileFormats: '.net or .net.gz (Hugin), .xml (XMLBIF) or .dne (Netica)',
    dropFile: 'Drop a file here',
    dropFileHint: 'or anywhere on this page',
    examplesHeading: 'Examples',
    example: (id) =>
      ({
        asia: { title: 'Chest clinic (Asia)', about: 'diagnosis' },
        sprinkler: { title: 'Sprinkler', about: 'first steps' },
        oil: { title: 'Oil wildcatter', about: 'influence diagram' },
        alarm: { title: 'Alarm', about: 'monitoring' },
      })[id],
    nodeCount: (n: number) => (n === 1 ? '1 node' : `${n} nodes`),
    networksHeading: 'Networks on this server',
    networksEmpty: 'No networks yet. Start one above, or open an example.',
    recentNetworksHeading: 'Your recent networks (this browser)',
    recentNetworksNote: 'Kept in this browser only: another browser or device will not show them.',
    recentNetworksEmpty:
      'Nothing here yet. Start a network above, or open an example. This list is kept in this browser only.',
    deleteNetwork: 'Delete',
    deleteNetworkConfirm: (name, days) =>
      `Delete “${name}”? Anyone editing it is disconnected. ${days > 0 ? `You can restore it for ${days} ${days === 1 ? 'day' : 'days'}.` : "It can't be undone."}`,
    deleteNetworkFailed: 'The network could not be deleted. Try again.',
    deleteExampleCopy: "This is an example's copy that you have not edited, so it can't be deleted. Change something in it first, or just leave it.",
    networkDeletedRow: (name, days) =>
      `“${name}” was deleted.${days > 0 ? ` You can restore it for ${days} ${days === 1 ? 'day' : 'days'}.` : ''}`,
    restoreNetwork: 'Restore',
    restoreFailed: 'The network could not be restored. It may have been removed for good.',
    networkDeleted: 'This network was deleted.',
    deletedBackToStart: 'Back to the start page',
    networksUnavailable: 'The list of networks could not be read.',
    untitled: 'Untitled',
    editCount: (n: number) => (n === 1 ? '1 edit' : `${n} edits`),
    changedAgo: (when: string, now: Date = new Date()) => relativeTime(when, now, 'en-US'),
    exportNet: 'Export .net',
    exportXml: 'Export .xml',
    exportNetGz: 'Export .net.gz',
    exportDne: 'Export .dne (Netica)',
    exportHint: 'Downloads the network as the service has it, without evidence.',
    switchToDark: 'Dark theme',
    switchToLight: 'Light theme',
    toolsLabel: 'Tools',
    toolSelect: 'Select (V)',
    toolChance: 'Chance node (N): click the canvas to place it',
    zoomIn: 'Zoom in',
    zoomOut: 'Zoom out',
    fitView: 'Fit the network on screen',
    exportMenu: 'Export',
    fileMenu: 'File',
    renameNetwork: 'Rename network',
    renameNetworkHint: 'Click to rename (F2). Enter keeps the name, Esc cancels.',
    networkNameLabel: 'Network name',
    backToStart: 'UnBBayes start page: new network, open a file, examples',
    dropToOpen: 'Drop a file to open it as a new network',
    userGuide: 'User guide',
    userGuideUrl: 'https://unbbayes.org/unbbayes/user-guide/web-editor/',
    privacyNote:
      'This site counts page views with GoatCounter, which uses no cookies. The hosting sets one technical cookie. Your recent networks, the keys to edit the ones you created, and your display settings are kept in this browser only.',
    privacyLinkText: 'What it counts and stores',
    privacyUrl: 'https://unbbayes.org/unbbayes/user-guide/web-editor/#privacy',
    sizeSummary: (nodes: number, arcs: number) => `${nodes} ${nodes === 1 ? 'node' : 'nodes'} · ${arcs} ${arcs === 1 ? 'arc' : 'arcs'}`,
    dismiss: 'Dismiss',
    viewLabel: 'Node view',
    viewBeliefs: 'Beliefs',
    viewCompact: 'Compact',
    minimapLabel: 'Overview of the network',
    autoLayout: 'Auto layout (L)',
    layoutStep: 'Auto layout',
    layoutFailed: (message: string) => `The layout failed: ${message}`,
  },
  pt: {
    account: accountMessages.pt,
    tokens: tokenMessages.pt,
    privacy: privacyMessages.pt,
    gallery: galleryMessages.pt,
    title: 'UnBBayes',
    subtitle: 'Redes bayesianas no navegador',
    checking: 'Conectando ao serviço…',
    connected: (actions: number) => `Conectado ao serviço: ${actions} ações disponíveis.`,
    versions: (web, core) => `UnBBayes Web ${web} · núcleo ${core}`,
    unreachable: 'Não foi possível acessar o serviço. Inicie-o com mvn spring-boot:run em web/server.',
    canvasLabel: 'Área de edição da rede',
    canvasHint: 'Clique duas vezes para adicionar um nó. Arraste da parte de baixo de um nó até outro para adicionar um arco. Selecione e pressione Delete para remover.',
    newNodeBase: 'No',
    newNodeStates: ['sim', 'não'],
    statusConnecting: 'Conectando…',
    statusReady: 'Conectado',
    statusSaving: 'Salvando alterações…',
    statusNotSaved: 'Conectando… alterações ainda não salvas',
    statusClosed: 'Desconectado',
    cycle: (from: string, to: string) => `Um arco de ${from} para ${to} criaria um ciclo.`,
    rejected: (action: string, message: string) => `O serviço recusou ${action}: ${message}`,
    deleteStep: 'Remover',
    moveStep: 'Mover nós',
    colourHeading: 'Cor',
    colourLabel: 'Cor do nó',
    colourApply: 'Aplicar cor',
    colourDefault: 'Cor padrão',
    arrangeMenu: 'Organizar',
    arrangeHint: 'Alinhar ou distribuir os nós selecionados (selecione dois ou mais)',
    arrangeStep: 'Organizar nós',
    alignLeft: 'Alinhar à esquerda',
    alignCenter: 'Alinhar centros',
    alignRight: 'Alinhar à direita',
    alignTop: 'Alinhar no topo',
    alignMiddle: 'Alinhar no meio',
    alignBottom: 'Alinhar na base',
    distributeHorizontally: 'Distribuir horizontalmente',
    distributeVertically: 'Distribuir verticalmente',
    panelLabel: (node: string) => `Nó ${node}`,
    nameLabel: 'Nome',
    saveDetails: 'Salvar',
    descriptionLabel: 'Descrição',
    nodeKind: (type: string) => ({ chance: 'Nó de probabilidade', decision: 'Nó de decisão', utility: 'Nó de utilidade', continuous: 'Nó contínuo' })[type] ?? type,
    stateMoveHint: 'Arraste, ou pressione Alt com uma seta, para mover este estado.',
    revert: 'Reverter',
    reorderKeepsTables: 'A nova ordem mantém cada probabilidade com o seu estado, nesta tabela e nas dos filhos.',
    reorderNeedsTables: 'Os estados podem ser reordenados quando todas as tabelas daqui e dos filhos estiverem carregadas, e só se todos os filhos forem nós de probabilidade.',
    invalidName: 'Use apenas letras, dígitos e _, começando com letra ou _, com até 64 caracteres.',
    statesHeading: 'Estados',
    stateLabel: (n: number) => `Estado ${n}`,
    removeState: (state: string) => `Remover o estado ${state}`,
    addState: 'Adicionar estado',
    applyStates: 'Aplicar estados',
    newStateBase: 'estado',
    statesTooFew: 'Um nó precisa de pelo menos dois estados.',
    statesEmpty: 'Um estado precisa de um nome.',
    statesInvalid: 'Nomes de estado têm até 64 caracteres, sem aspas duplas e sem espaços no início ou no fim.',
    statesDuplicate: 'Cada estado precisa de um nome diferente.',
    statesResetTable: 'Adicionar ou remover estados redimensiona esta tabela e as tabelas dos filhos; defina-as de novo depois.',
    explanationHeading: 'Explicação',
    explanationToggle: 'Nó de explicação',
    explanationText: 'Texto da explicação',
    explanationPhrases: 'Frases',
    explanationNoPhrases: 'Nenhuma frase ainda. Uma frase diz o que a evidência em outro nó significa para este.',
    explanationAddPhrase: 'Adicionar frase',
    explanationEvidenceNode: 'Nó de evidência',
    explanationType: 'Tipo de evidência',
    explanationRemovePhrase: (node: string) => `Remover a frase de ${node}`,
    explanationPhraseText: (node: string) => `Frase de ${node}`,
    explanationDuplicate: (node: string) => `Duas frases citam ${node}; mantenha uma.`,
    explanationSave: 'Salvar explicação',
    folderLabel: 'Pasta',
    folderTopLevel: 'Nível principal (digite Pasta / Subpasta para criar uma)',
    folderMove: 'Mover para a pasta',
    folderTaken: (name: string) => `"${name}" é o nome ou a descrição de um nó; escolha outro nome de pasta.`,
    evidenceTypeName: (type: string) =>
      ({ trigger: 'Gatilho', necessary: 'Necessária', complementary: 'Complementar', exclusive: 'Exclusiva', na: 'Não se aplica' })[type] ?? type,
    tableHeading: 'Tabela de probabilidades',
    utilityTableHeading: 'Tabela de utilidades',
    decisionNoTable: 'Uma decisão não tem tabela: suas opções são escolhidas, e as utilidades esperadas mostram a melhor.',
    distributionHeading: 'Distribuição',
    distributionReadOnly: 'Este nó é contínuo. O editor web o mostra, mas ainda não o altera; edite-o no aplicativo desktop.',
    distributionFormula: (parents: string[]) => (parents.length === 0 ? '~ N(média, variância)' : `~ ${parents.map((p, i) => `k${i + 1} * ${p}`).join(' + ')} + N(média, variância)`),
    distributionGiven: (given: string) => `Dado ${given}`,
    distributionNoParents: 'Sempre',
    distributionMean: 'Média',
    distributionVariance: 'Variância',
    distributionConstant: (parent: string) => `Multiplicador de ${parent}`,
    utilityDefault: 'Todas as utilidades ainda são 0: digite o retorno de cada combinação.',
    utilityDefaultRead: 'Todas as utilidades ainda são 0.',
    utilityHeading: 'Utilidade',
    utilityCellLabel: (row: number) => `Utilidade, linha ${row}`,
    utilityMustBeNumber: 'Cada utilidade deve ser um número (valores negativos são aceitos).',
    optionsHeading: 'Opções',
    toolDecision: 'Nó de decisão (D): clique no canvas para colocá-lo',
    toolUtility: 'Nó de utilidade (U): clique no canvas para colocá-lo',
    newDecisionBase: 'Decisao',
    newUtilityBase: 'Utilidade',
    utilityNoChildren: (name: string) => `${name} é um nó de utilidade: arcos podem entrar nele, não sair.`,
    expectedUtilityOf: (node: string, option: string, value: string) => `Utilidade esperada de ${node} = ${option}: ${value}`,
    bestOption: 'melhor',
    impossibleOption: 'impossível',
    impossibleOptionOf: (node: string, option: string) => `${node} = ${option} é impossível com estas evidências e por isso não tem utilidade esperada.`,
    missingUtilities: (node: string, { decide, enter, remove }: MissingUtilities) =>
      remove.length === 0
        ? `Ainda não há utilidades esperadas para ${node}. Esta rede é grande demais para calculá-las enquanto ${decide} estiver em aberto, por isso decida ${decide} primeiro.`
        : `Ainda não há utilidades esperadas para ${node}. Decida ${decide}, ${enter.length > 2 ? `adicione evidências em tudo o que se sabe em ${decide}` : `adicione uma evidência em ${enter.join(' e ')}`} ou ${remove.length > 2 ? `remova as evidências que dependem de ${decide}` : `remova a evidência de ${remove.join(' e ')}`}.`,
    missingUtilityOf: (node: string, option: string) => `Utilidade esperada de ${node} = ${option}: ainda desconhecida.`,
    noBestOption: (node: string, evidence: string[]) =>
      `Sem melhor opção para ${node}: ${evidence.length > 2 ? 'parte das evidências depende' : `a evidência de ${evidence.join(' e ')} depende`} desta decisão. Os números respondem a um "e se". Eles não dizem qual opção escolher.`,
    notChosenOption: (node: string, chosen: string) => `Não escolhida: você decidiu ${node} = ${chosen}.`,
    noExpectedUtilities: (error: string) => `Ainda sem utilidades esperadas: ${error}`,
    tableLoading: 'Carregando a tabela…',
    tableDefault: 'Esta ainda é a tabela padrão: todas as linhas são uniformes.',
    cellLabel: (state: string, row: number) => `P(${state}), linha ${row}`,
    cellGivenLabel: (state: string, given: string) => (given ? `P(${state} | ${given})` : `P(${state})`),
    probabilityHeading: 'Probabilidade',
    tableLayout: 'Disposição da tabela',
    layoutStatesAsRows: 'Estados nas linhas',
    layoutStatesAsColumns: 'Estados nas colunas',
    tableFunctions: 'Funções da tabela',
    uniform: 'Uniforme',
    uniformHint: 'Torna cada coluna uniforme.',
    normalizeTable: 'Normalizar tabela',
    normalizeTableHint: 'Divide cada coluna pela sua soma.',
    fillZeros: 'Zeros → uniforme',
    fillZerosHint: 'Divide o que falta para cada coluna somar 1 igualmente entre as suas células zeradas.',
    columnsMustSumToOne: 'Cada coluna precisa somar 1 antes de aplicar a tabela.',
    sumHeading: 'Soma',
    normalize: 'Normalizar',
    normalizeRow: (row: number) => `Normalizar a linha ${row}`,
    applyTable: 'Aplicar tabela',
    resetTable: 'Desfazer',
    rowsMustSumToOne: 'Cada linha precisa somar 1 para aplicar a tabela.',
    observe: (node: string, state: string) => `Observar ${node} = ${state}`,
    clearFinding: (node: string, state: string) => `${node} = ${state} está observado. Clique para limpar.`,
    ruledOut: (node: string, state: string) => `${node} = ${state} está descartado. Clique para observá-lo.`,
    ruleOutHint: '(Alt+clique: descartar)',
    leftPanelLabel: 'Evidências e nós',
    evidenceTab: 'Evidências',
    nodesTab: 'Nós',
    filterNodes: 'Filtrar nós',
    noEvidence: 'Sem evidências',
    clearAll: 'Limpar tudo',
    evidenceHint: 'Clique num estado para observá-lo, Alt+clique para descartá-lo; clique de novo para limpar.',
    noMatch: 'Nenhum nó corresponde ao filtro.',
    evidenceOrder: 'Ordem',
    orderGraph: 'Posição no grafo',
    orderAlphabetical: 'Alfabética',
    orderEvidenceFirst: 'Evidências primeiro',
    orderFile: 'Ordem do arquivo',
    showLeftPanel: 'Mostrar o painel de evidências',
    hideLeftPanel: 'Ocultar o painel de evidências',
    softEvidence: 'evidência suave',
    clearEvidence: 'Limpar evidências',
    softEvidenceOpen: 'Evidência suave…',
    softEvidenceFor: (node: string) => `Evidência suave em ${node}…`,
    softEvidenceTitle: (node: string) => `Evidência suave: ${node}`,
    softEvidenceHint: 'Dê um peso a cada estado: quão provável é o que você viu se o nó estiver nesse estado. Só as proporções importam.',
    conditionalOpen: 'Verossimilhança condicional…',
    conditionalTitle: (node: string) => `Verossimilhança condicional: ${node}`,
    conditionalHint: 'Escolha os nós de que a evidência depende e dê a cada estado um peso para cada combinação dos estados deles. Eles precisam estar num mesmo clique com o nó, como os pais dele.',
    conditionalGiven: 'Dado',
    conditionalNeedsGiven: 'Escolha pelo menos um nó para condicionar.',
    conditionalWeightLabel: (node: string, state: string, given: string) => `Peso de ${node} = ${state} dado ${given}`,
    findingConditional: (given: string) => `Verossimilhança condicional dado ${given}`,
    softModeLabel: 'Tipo de evidência suave',
    softModeLikelihood: 'Verossimilhança (pesos)',
    softModeJeffrey: 'Probabilidades-alvo (regra de Jeffrey)',
    softEvidenceHintJeffrey: 'Dê a cada estado a probabilidade que ele deve ter, dadas as outras evidências. Os valores são normalizados.',
    targetHeading: 'Alvo',
    findingJeffrey: (targets: string) => `Evidência suave, probabilidades-alvo (${targets})`,
    stateHeading: 'Estado',
    weightHeading: 'Peso',
    shareHeading: 'Proporção',
    weightLabel: (node: string, state: string) => `Peso de ${node} = ${state}`,
    weightsInvalid: 'Cada peso deve ser um número maior ou igual a 0.',
    weightsAllZero: 'Pelo menos um peso deve ser maior que 0.',
    applyEvidence: 'Aplicar',
    clearNodeEvidence: 'Limpar',
    cancel: 'Cancelar',
    evidenceHeading: 'Evidência',
    findingNone: 'Nenhuma evidência neste nó.',
    findingObserved: (state: string) => `Observado: ${state}`,
    findingRuledOut: (state: string) => `Descartado: ${state}`,
    findingSoft: (weights: string) => `Evidência suave (${weights})`,
    paletteLabel: 'Paleta de comandos',
    exportSvg: 'Exportar imagem (.svg)',
    exportPng: 'Exportar imagem (.png)',
    imageFailed: (error: string) => `Não foi possível gerar a imagem: ${error}`,
    printNetwork: 'Imprimir rede…',
    printTable: 'Imprimir tabela…',
    printFailed: (error: string) => `Não foi possível imprimir a rede: ${error}`,
    cutStep: 'Recortar',
    pasteStep: 'Colar',
    pasteTooLarge: 'É muito para colar de uma vez: cole menos nós ou abra a rede como arquivo.',
    nodesNotCopied: 'Os nós desta cópia não podem ser copiados.',
    copyNotPrinted: 'Esta cópia não pode ser impressa.',
    shortcutCopy: 'Copiar os nós selecionados e os arcos entre eles',
    shortcutCut: 'Recortar os nós selecionados',
    shortcutPaste: 'Colar nós, com seus arcos e tabelas',
    paletteOpen: 'Buscar',
    palettePlaceholder: 'Encontre um nó ou um comando…',
    paletteNothing: 'Nenhum nó ou comando corresponde.',
    paletteFooter: '↑↓ para mover · Enter para executar · Esc para fechar',
    shortcutsTitle: 'Atalhos de teclado',
    shortcutFind: 'Encontrar um nó (a paleta de comandos)',
    shortcutFilter: 'Filtrar os nós no painel de evidências',
    shortcutSelectAll: 'Selecionar todos os nós',
    shortcutDelete: 'Remover a seleção',
    shortcutMove: 'Mover os nós selecionados',
    shortcutMoveFar: 'Movê-los mais longe',
    shortcutEscape: 'Voltar à ferramenta de seleção; fechar um diálogo',
    shortcutRuleOut: 'Descartar um estado',
    close: 'Fechar',
    helpMenu: 'Ajuda',
    moreMenu: 'Mais',
    cmdGoTo: 'Ir para o nó',
    cmdEditTable: 'Editar o nó e a tabela',
    cmdClearNode: 'Limpar a evidência dele',
    cmdImpact: 'Impacto das evidências nele',
    cmdSeparation: 'O que é d-separado dele',
    cmdBeliefsView: 'Mostrar as crenças nos nós',
    cmdCompactView: 'Mostrar nós compactos',
    analysisLabel: 'Análise',
    showAnalysis: 'Mostrar o painel de análise',
    hideAnalysis: 'Ocultar o painel de análise',
    impactTab: 'Impacto da evidência',
    separationTab: 'Independência',
    checkTab: 'Verificar',
    scenariosTab: 'Cenários',
    scenariosHint: 'Carregue um CSV de casos (cabeçalho com os nomes dos nós, um estado por célula, ? para desconhecido; separado por tabulação, vírgula ou ponto e vírgula). Cada linha roda sozinha, sem a evidência da rede.',
    scenariosLoad: 'Carregar CSV…',
    scenariosLoaded: (file: string, rows: number) => `${file}: ${rows} ${rows === 1 ? 'cenário' : 'cenários'}`,
    scenariosTargets: 'Mostrar as probabilidades de',
    scenariosRun: 'Rodar cenários',
    scenariosDownload: 'Baixar resultados',
    scenariosImpossible: 'impossível',
    scenariosNoRows: 'O arquivo precisa de uma linha de cabeçalho e de pelo menos um cenário.',
    scenariosUnknownColumn: (column: string) => `A coluna “${column}” não é um nó de chance ou de decisão desta rede.`,
    scenariosUnknownState: (row: number, node: string, value: string) => `Linha ${row}: ${node} não tem o estado “${value}”.`,
    scenariosMoreProblems: (n: number) => `…e mais ${n}.`,
    scenariosTooMany: (rows: number, max: number) => `O arquivo tem ${rows.toLocaleString('pt-BR')} cenários; no máximo ${max.toLocaleString('pt-BR')} rodam de uma vez. Divida-o em arquivos menores.`,
    scenariosFileTooLarge: (megabytes: number) => `O arquivo tem mais de ${megabytes} MB, então não foi lido.`,
    scenariosTooBig: 'Estes cenários são grandes demais para enviar de uma vez. Use menos linhas ou menos nós-alvo.',
    evidenceLoad: 'Carregar evidências…',
    evidenceSave: 'Salvar evidências',
    evidenceLoaded: (n: number, skipped: string[], more = 0) =>
      `${n} ${n === 1 ? 'evidência carregada' : 'evidências carregadas'}.${skipped.length ? ` Ignoradas: ${skipped.join(', ')}${more > 0 ? ` …e mais ${more}` : ''}.` : ''}`,
    evidenceSaved: (skipped: string[]) => `Só estados observados cabem no arquivo de evidências; ficaram de fora: ${skipped.join(', ')}.`,
    treeTab: 'Árvore de junção',
    treeHint: 'Compila a rede e mostra a árvore de junção e o log de compilação, como no desktop. Clique num clique para destacar os nós dele.',
    treeRun: 'Compilar e mostrar',
    treeSummary: (cliques: number, separators: number) => `${cliques} ${cliques === 1 ? 'clique' : 'cliques'}, ${separators} ${separators === 1 ? 'separador' : 'separadores'}.`,
    treeClique: (index: number, nodes: string, entries: number) => `Clique ${index}: ${nodes} (${entries} entradas)`,
    treeSeparator: 'Separador: os nós que este clique compartilha com o de cima',
    treeLog: 'Log de compilação',
    treeLogTruncated: 'O log foi cortado aqui; ele lista todos os valores das tabelas de uma rede grande.',
    analysisRunning: 'Calculando…',
    analysisFailed: (error: string) => `O serviço não conseguiu responder: ${error}`,
    analysisOutdated: 'A rede mudou depois desta análise.',
    analysisRerun: 'Rodar de novo',
    impactHint: 'Por que uma probabilidade mudou: a parte de cada achado na mudança e os caminhos que ele percorre.',
    impactNoTarget: 'Todo nó de chance tem evidência, então não há o que explicar.',
    impactTarget: 'Alvo',
    impactState: 'Estado',
    impactRun: 'Explicar',
    impactHeadline: (target: string, state: string, withAll: string, prior: string) =>
      `P(${target} = ${state} | evidências) = ${withAll}, a priori ${prior}.`,
    impactNoEvidence: 'Não há evidências, então nada a mudou.',
    impactFinding: 'Achado',
    impactWithout: 'Sem ele',
    impactChange: 'Mudança',
    impactSeparated: 'd-separado: sem efeito',
    percentagePoints: (value: string) => `${value} p.p.`,
    separationHint: 'Quais nós são independentes dados os observados, só pelo grafo. Marque X e, se quiser, Y e os nós dados Z.',
    nodeHeading: 'Nó',
    separationRole: (role: 'x' | 'y' | 'z') => (role === 'x' ? 'Os nós perguntados' : role === 'y' ? 'Os nós a testar contra X' : 'Os nós observados (dados)'),
    separationRoleOf: (node: string, role: 'x' | 'y' | 'z') => `${node} em ${role.toUpperCase()}`,
    separationRun: 'Testar',
    separationNeedsX: 'Marque pelo menos um nó como X.',
    separationYes: (x: string, y: string, z: string) => `${x} e ${y} são d-separados${z ? ` dado ${z}` : ''}.`,
    separationNo: (x: string, y: string, z: string) => `${x} e ${y} não são d-separados${z ? ` dado ${z}` : ''}.`,
    separationFromX: (x: string) => `Nós d-separados de ${x}:`,
    separationNone: 'Nenhum.',
    checkHint: 'Procura tabelas deixadas no padrão, linhas que não somam 1, estados sem nome, nós isolados e mais. Não muda nada.',
    checkRun: 'Verificar a rede',
    checkClean: 'Nenhum problema encontrado.',
    checkFound: (count: number) => (count === 1 ? '1 problema encontrado.' : `${count} problemas encontrados.`),
    checkCompiles: 'Ela compila.',
    checkDoesNotCompile: 'Ela não compila.',
    problemKind: (kind: string) =>
      ({
        default_table: 'Tabela nunca preenchida',
        uniform_table: 'Tabela uniforme',
        rows_not_summing: 'Linhas que não somam 1',
        unnamed_state: 'Estados sem nome',
        isolated_node: 'Nó isolado',
        large_table: 'Tabela muito grande',
        does_not_compile: 'Não compila',
        duplicate_rows: 'Pai sem efeito',
        extreme_probability: 'Probabilidade perto de 0 ou 1',
        unreachable_nodes: 'Parte desconectada',
        large_clique: 'Clique muito grande',
      })[kind] ?? kind,
    checkMore: (count: number) => `Mais ${count} não listados.`,
    evaluationTab: 'Avaliação',
    evaluationHint: 'Quão bem observar alguns nós identificaria o estado verdadeiro do alvo, como o Avaliar rede do desktop. Escolha o alvo, marque os nós de evidência e, se quiser, uma condição e um custo por nó. Não muda nada.',
    evaluationTarget: 'Alvo',
    evaluationEvidence: 'Evidência',
    evaluationCondition: 'Condição',
    evaluationCost: 'Custo',
    evaluationEvidenceOf: (node: string) => `${node} é evidência`,
    evaluationConditionOf: (node: string) => `Condição em ${node}`,
    evaluationCostOf: (node: string) => `Custo de observar ${node}`,
    evaluationNoCondition: '—',
    evaluationMethod: 'Método',
    evaluationApproximate: 'Aproximado (amostragem)',
    evaluationExact: 'Exato',
    evaluationSampleSize: 'Amostras',
    evaluationSeed: 'Semente (opcional)',
    evaluationRun: 'Avaliar',
    evaluationProblem: (problem) =>
      ({
        target: 'Escolha um alvo.',
        evidence: 'Marque pelo menos um nó de evidência.',
        sampleSize: 'Amostras deve ser um número inteiro de 1 a 1.000.000.',
        seed: 'A semente deve ser um número inteiro.',
        cost: 'Um custo deve ser um número, 0 ou mais.',
      })[problem],
    evaluationPcc: (pcc: string) => `Probabilidade de classificação correta (PCC): ${pcc}`,
    evaluationStandardError: (error: string) => `Erro padrão ${error}.`,
    evaluationExactNote: 'Exato: sem erro de amostragem.',
    evaluationUnsampled: (states: string) => `Nunca amostrados: ${states}. As colunas deles são zeros; use mais amostras.`,
    evaluationMatrix: 'Matriz de confusão',
    evaluationMatrixHint: 'Cada coluna é um estado verdadeiro do alvo; cada linha, o estado para o qual a evidência aponta.',
    evaluationPointsTo: (state: string) => `Aponta ${state}`,
    evaluationTrue: (state: string) => `Verdadeiro: ${state}`,
    evaluationRanking: 'Nós de evidência, mais úteis primeiro',
    evaluationPccWithout: 'PCC sem ele',
    evaluationImprovement: 'Melhora marginal',
    evaluationPccAlone: 'PCC sozinho',
    evaluationCostRate: 'Taxa de custo',
    undo: 'Desfazer',
    redo: 'Refazer',
    undoHint: 'Desfazer (⌘Z / Ctrl+Z)',
    redoHint: 'Refazer (⇧⌘Z / Ctrl+Y)',
    undoReset: 'Essa edição não pode ser desfeita aqui; o desfazer recomeça a partir dela.',
    keptContinuous: (node: string) => `Nada foi removido: ${node} é um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.`,
    keptParent: (node: string, child: string) => `Nada foi removido: ${node} é pai de ${child}, um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.`,
    keptArc: (from: string, to: string) => `Nada foi removido: o arco de ${from} para ${to} pertence a um nó contínuo, e esta página só mostra esses nós. Você pode removê-lo no aplicativo UnBBayes para computador.`,
    noArcContinuous: (node: string) => `Nenhum arco foi criado: ${node} é um nó contínuo, e esta página só mostra esses nós. Você pode criá-lo no aplicativo UnBBayes para computador.`,
    statesContinuousChild: (node: string, child: string) => `Os estados não foram alterados: ${node} é pai de ${child}, um nó contínuo, e esta página só mostra esses nós. Você pode alterá-los no aplicativo UnBBayes para computador.`,
    deleteForGood: 'Remover a seleção? Há coisas demais aqui para desfazer de uma vez, então não será possível desfazer. Para guardar uma cópia, cancele e exporte a rede antes.',
    cutForGood: 'Recortar a seleção? Há coisas demais aqui para desfazer de uma vez, e talvez também para colar de volta, então você pode perder tudo isso. Para guardar uma cópia, cancele e exporte a rede antes.',
    notMade: (kind, count, change, needed) => {
      const what = count > 1
        ? `${count} alterações eram grandes demais para serem feitas aqui de uma vez, então não foram feitas. Faça-as em partes menores ou use o aplicativo UnBBayes para computador.`
        : kind === 'undo'
          ? 'Isso é grande demais para desfazer de uma vez, então não foi desfeito. O desfazer recomeça a partir daqui.'
          : 'Essa alteração é grande demais para ser feita aqui de uma vez, então não foi feita. Faça-a em partes menores ou use o aplicativo UnBBayes para computador.';
      const it = count > 1 ? 'delas' : kind === 'undo' ? 'disso' : 'dela';
      const later = needed === 0 ? '' : needed === 1 ? ` 1 alteração posterior dependia ${it} e também não foi feita.` : ` ${needed} alterações posteriores dependiam ${it} e também não foram feitas.`;
      return `${change ? `Não foi feita: ${change}. ` : ''}${what}${later}`;
    },
    readTooLarge: 'Isso é grande demais para enviar de uma vez.',
    undoChanged: (node: string) => `Não é possível desfazer: ${node} foi alterado por outra pessoa depois. Edite-o à mão.`,
    updating: 'Atualizando crenças…',
    probabilityOfEvidence: (p: number) => `P(evidência) = ${formatProbability(p, 'pt')}`,
    likelihoodOfEvidence: (p: number) => `Verossimilhança da evidência = ${formatProbability(p, 'pt')}`,
    beliefsError: (message: string) => `Não foi possível calcular as crenças: ${message}`,
    beliefsNeedDesktop: 'As crenças de uma rede com nós contínuos precisam do aplicativo UnBBayes para computador. Este editor mostra a rede e seus nós contínuos somente para leitura.',
    newNetwork: 'Nova rede',
    // create_network takes the same names as rename_network (#1296), so the default can have a space and an accent
    newNetworkName: 'Sem título',
    openFile: 'Abrir um arquivo…',
    openFileHint: (size) => `Abre um arquivo .net (Hugin), .dne (Netica) ou .xml (XMLBIF) de até ${size} como uma nova rede.`,
    working: 'Processando…',
    unsupportedFile: (name: string) => `${name} não é um arquivo .net, .net.gz, .dne ou .xml.`,
    fileTooLarge: 'O arquivo é grande demais: o serviço aceita arquivos de até 5 MB.',
    creatingTooFast: (seconds) =>
      `Muitas redes iniciadas daqui no último minuto. Tente de novo ${seconds ? `em ${seconds} s` : 'daqui a pouco'}.`,
    serviceRefused: (message: string, hint: string | null) => `O serviço recusou: ${message}${hint ? ` ${hint}` : ''}`,
    importWarnings: (fileName: string) => `${fileName} foi aberto, com estes avisos:`,
    fileWarning: (warning) => warning.messagePt ?? warning.message,
    openNetwork: 'Abrir a rede',
    homeHeading: 'Redes bayesianas, no navegador',
    homeLead: 'Monte uma rede, informe evidências e leia as crenças. O mesmo motor e os mesmos arquivos do UnBBayes para desktop.',
    newNetworkHint: 'Comece com uma tela vazia',
    openFileFormats: '.net ou .net.gz (Hugin), .xml (XMLBIF) ou .dne (Netica)',
    dropFile: 'Solte um arquivo aqui',
    dropFileHint: 'ou em qualquer lugar desta página',
    examplesHeading: 'Exemplos',
    example: (id) =>
      ({
        asia: { title: 'Clínica de tórax (Asia)', about: 'diagnóstico' },
        sprinkler: { title: 'Irrigador', about: 'primeiros passos' },
        oil: { title: 'Prospecção de petróleo', about: 'diagrama de influência' },
        alarm: { title: 'Alarm', about: 'monitoramento' },
      })[id],
    nodeCount: (n: number) => (n === 1 ? '1 nó' : `${n} nós`),
    networksHeading: 'Redes neste servidor',
    networksEmpty: 'Ainda não há redes. Comece uma acima ou abra um exemplo.',
    recentNetworksHeading: 'Suas redes recentes (neste navegador)',
    recentNetworksNote: 'Guardadas só neste navegador: outro navegador ou aparelho não as mostra.',
    recentNetworksEmpty:
      'Ainda não há nada aqui. Comece uma rede acima ou abra um exemplo. Esta lista fica só neste navegador.',
    deleteNetwork: 'Excluir',
    deleteNetworkConfirm: (name, days) =>
      `Excluir “${name}”? Quem a estiver editando é desconectado. ${days > 0 ? `Você pode restaurá-la por ${days} ${days === 1 ? 'dia' : 'dias'}.` : 'Não dá para desfazer.'}`,
    deleteNetworkFailed: 'Não foi possível excluir a rede. Tente de novo.',
    deleteExampleCopy: 'Esta é a cópia de um exemplo que você não editou, então não pode ser apagada. Mude algo nela primeiro, ou deixe como está.',
    networkDeletedRow: (name, days) =>
      `“${name}” foi excluída.${days > 0 ? ` Você pode restaurá-la por ${days} ${days === 1 ? 'dia' : 'dias'}.` : ''}`,
    restoreNetwork: 'Restaurar',
    restoreFailed: 'Não foi possível restaurar a rede. Ela pode ter sido removida de vez.',
    networkDeleted: 'Esta rede foi excluída.',
    deletedBackToStart: 'Voltar à página inicial',
    networksUnavailable: 'Não foi possível ler a lista de redes.',
    untitled: 'Sem título',
    editCount: (n: number) => (n === 1 ? '1 edição' : `${n} edições`),
    changedAgo: (when: string, now: Date = new Date()) => relativeTime(when, now, 'pt-BR'),
    exportNet: 'Exportar .net',
    exportXml: 'Exportar .xml',
    exportNetGz: 'Exportar .net.gz',
    exportDne: 'Exportar .dne (Netica)',
    exportHint: 'Baixa a rede como está no serviço, sem as evidências.',
    switchToDark: 'Tema escuro',
    switchToLight: 'Tema claro',
    toolsLabel: 'Ferramentas',
    toolSelect: 'Selecionar (V)',
    toolChance: 'Nó de chance (N): clique no canvas para colocá-lo',
    zoomIn: 'Aproximar',
    zoomOut: 'Afastar',
    fitView: 'Ajustar a rede à tela',
    exportMenu: 'Exportar',
    fileMenu: 'Arquivo',
    renameNetwork: 'Renomear a rede',
    renameNetworkHint: 'Clique para renomear (F2). Enter mantém o nome, Esc cancela.',
    networkNameLabel: 'Nome da rede',
    backToStart: 'Página inicial do UnBBayes: nova rede, abrir um arquivo, exemplos',
    dropToOpen: 'Solte um arquivo para abri-lo como uma nova rede',
    userGuide: 'Guia do usuário',
    userGuideUrl: 'https://unbbayes.org/unbbayes/pt/editor-web/',
    privacyNote:
      'Este site conta visualizações de página com o GoatCounter, que não usa cookies. A hospedagem define um cookie técnico. Suas redes recentes, as chaves para editar as que você criou e as suas preferências de exibição ficam guardadas só neste navegador.',
    privacyLinkText: 'O que ele conta e guarda',
    privacyUrl: 'https://unbbayes.org/unbbayes/pt/editor-web/#privacidade',
    sizeSummary: (nodes: number, arcs: number) => `${nodes} ${nodes === 1 ? 'nó' : 'nós'} · ${arcs} ${arcs === 1 ? 'arco' : 'arcos'}`,
    dismiss: 'Fechar',
    viewLabel: 'Exibição dos nós',
    viewBeliefs: 'Crenças',
    viewCompact: 'Compacta',
    minimapLabel: 'Visão geral da rede',
    autoLayout: 'Organizar automaticamente (L)',
    layoutStep: 'Organizar automaticamente',
    layoutFailed: (message: string) => `Não foi possível organizar a rede: ${message}`,
  },
};

/** The locale for a browser language such as "pt-BR"; English unless it is Portuguese. */
export function localeFor(language: string | undefined): Locale {
  return language?.toLowerCase().startsWith('pt') ? 'pt' : 'en';
}

export function messagesFor(locale: Locale): Messages {
  return messages[locale];
}
