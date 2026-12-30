// The network canvas (issue #795, phase 2 slice 4 of #764). It draws the store's view of the
// network with React Flow and turns gestures into ops sent through NetworkStore.edit, so they
// show at once and roll back if the service refuses them. Clicking a state enters evidence (#798).

import '@xyflow/react/style.css';
import './canvas.css';

import {
  Background,
  BackgroundVariant,
  MiniMap,
  ReactFlow,
  ReactFlowProvider,
  useNodesInitialized,
  useReactFlow,
  type Connection,
  type Edge as FlowEdge,
  type EdgeChangeset,
  type NodeChangeset,
  type OnBeforeDelete,
  type OnDelete,
  type Viewport,
} from '@xyflow/react';
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState, type MouseEvent } from 'react';

import { IMPORT_EXTENSIONS, exportUrl, homeUrl, ownerToken, restoreNetwork } from '../api';
import { forgetUnopenable, noteOpened, recentNetworks } from '../home/recent';
import { GalleryDialog } from '../gallery/GalleryDialog';
import { openedUrl } from '../api';
import { defaultStartDeps, hasFiles, startFromFile, startNew, type StartDeps } from './startActions';
import { layoutNetwork, type Layouter } from '../layout/runLayout';
import type { Messages } from '../i18n';
import { EvidencePanel } from '../evidence/EvidencePanel';
import { capped, evidenceFileText, parseEvidenceFile } from '../evidence/evidenceFile';
import { MAX_FILE_BYTES, MAX_PROBLEMS } from '../analysis/scenarios';
import { SoftEvidenceDialog } from '../evidence/SoftEvidenceDialog';
import { ConditionalLikelihoodDialog } from '../evidence/ConditionalLikelihoodDialog';
import { isSoft } from '../evidence/softEvidence';
import { NodePanel } from '../panel/NodePanel';
import '../shell/shell.css';

import { Icon } from '../shell/Icon';
import { useAccount } from '../account/AccountProvider';
import { GuestBanner } from '../account/GuestBanner';
import { ShareDialog } from '../account/ShareDialog';
import { ShareNote } from '../account/ShareNote';
import { GivenStrip } from '../account/GivenStrip';
import { SharedStrip } from '../account/SharedStrip';
import { NoteBeside } from '../account/NoteBeside';
import { START_PAGE } from '../account/account';
import type { ModelShown } from '../gallery/model';
import { ModelStrip } from '../gallery/ModelStrip';
import { AboutPanel } from '../gallery/AboutPanel';
import { OnlyWatchChip, OnlyWatchNote, ViewOnlyChip, ViewOnlyNote, onlyExplains, whyViewOnly } from '../account/ViewOnly';
import { AccountError } from '../account/account';
import type { May } from '../account/messages';
import { someoneCanEdit, switchEditing } from '../account/sharing';
import { LegacyBanner, useEndedLegacy } from '../account/LegacyBanner';
import { Ask } from '../account/Ask';
import { changeName } from '../account/messages';
import { DroppedEdits, EndedStrip, FullStrip } from '../account/SessionStrips';
import { ROOMY, WIDE, onPhone, useWindow } from '../shell/MoreMenu';
import { StatusBar, ToolRail, TopBar } from '../shell/Shell';
import { Tip } from '../shell/Tip';
import { ServiceVersions } from '../shell/Versions';
import type { NetworkStore } from '../protocol/store';
import { BeliefNode, HighlightContext, NodeViewContext, type NodeView } from './BeliefNode';
import { AnalysisPanel, type AnalysisFocus, type AnalysisTab } from '../analysis/AnalysisPanel';
import { CommandPalette } from '../palette/CommandPalette';
import { ShortcutsDialog } from '../palette/ShortcutsDialog';
import { keys, type Command } from '../palette/commands';
import { EvidenceContext, type EvidenceHandler } from './evidence';
import { ALIGNMENTS, DISTRIBUTIONS, arrange, minimumFor, type Arrangement } from './align';
import { NO_SPREAD, cappedSpread, cardSize, fromView, spreadFor, type Spread } from './spread';
import * as Menu from '@radix-ui/react-dropdown-menu';
import {
  asOne,
  clearAllOp,
  deleteOps,
  evidenceOp,
  freeName,
  moveOps,
  toFlowEdges,
  toFlowNodes,
  utilitiesNote,
  wouldCycle,
  type BeliefFlowNode,
  type CanvasOp,
} from './graph';
import { isContinuous, whyNotDeleted } from './continuous';
import { moveInSight } from './inSight';
import { useScrollEnds } from './useScrollEnds';
import { useNetwork } from './useNetwork';
import { useExpectedUtilities } from './useExpectedUtilities';
import { copyNodes, isOversizedClip, parseClip, pasteOps } from './clipboard';
import { download, imageFileName, renderImage, type ImageFormat } from './exportImage';
import { inLightTheme, networkHtml, printHtml, tableHtml } from '../print/print';

const nodeTypes = { belief: BeliefNode };
const deleteKeys = ['Backspace', 'Delete'];
/**
 * The core keeps a node's x and y as its centre (as the desktop draws it), so React Flow places
 * nodes by their centre too: a drop's position and a double-click point are centres.
 */
export const nodeOrigin: [number, number] = [0.5, 0.5];

/** The rail's tools: select, or place a node of one type (#908). */
type Tool = 'select' | NodeType;
type NodeType = 'chance' | 'decision' | 'utility';
const PLACING: readonly NodeType[] = ['chance', 'decision', 'utility'];

const VIEW_KEY = 'unbbayes.nodeView';

function loadView(): NodeView {
  try {
    return localStorage.getItem(VIEW_KEY) === 'compact' ? 'compact' : 'beliefs';
  } catch {
    return 'beliefs';
  }
}

function saveView(view: NodeView) {
  try {
    localStorage.setItem(VIEW_KEY, view);
  } catch {
    // storage blocked: the view still changes, it is just not kept
  }
}

export interface CanvasProps {
  store: NetworkStore;
  messages: Messages;
  /** Zoom to fit the network when it first shows (default true; tests turn it off for a 1:1 view). */
  fitView?: boolean;
  /** For tests: how the Auto layout button computes positions (default: ELK in a worker). */
  layouter?: Layouter;
  /** For tests: how New network and Open a file reach the service and the next page (#1256). */
  start?: Partial<StartDeps>;
  /** Set on a gallery model's page (#1339): the store then shows a model that nobody can change. */
  model?: ModelShown;
}

export function Canvas(props: CanvasProps) {
  return (
    <ReactFlowProvider>
      <Flow {...props} />
    </ReactFlowProvider>
  );
}

/**
 * The free edge that Fit leaves on each side (#3638). With the unit: since React Flow 13 a bare number means pixels, and 0.15
 * was no margin at all.
 */
const FIT_MARGIN = '7%';
/** How far one can zoom out, and Fit too: 76 cards side by side need 0.03 on a phone. React Flow's own limit is 0.5. */
const MIN_ZOOM = 0.02;

/** The ring around the chosen card, in pixels: it belongs to what has to be in sight (#3745). */
const RING = 3;

/** The button that closes the panel in sight. */
const PANEL_CLOSE = '.editor-body > aside:not([data-waiting]) .panel-close';

const LEFT_PANEL_KEY = 'unbbayes.leftPanel';

/**
 * The evidence panel is open unless it was closed (kept per browser). On a phone it would leave a strip of the network, so there
 * it starts closed, whatever was kept (#3658).
 */
function loadLeftPanel(): boolean {
  if (onPhone()) {
    return false;
  }
  try {
    return localStorage.getItem(LEFT_PANEL_KEY) !== 'closed';
  } catch {
    return true;
  }
}

/** Keeps the choice for the next time, but not one made on a phone: it would change what a wide window starts with (#3658). */
function saveLeftPanel(open: boolean) {
  if (onPhone()) {
    return;
  }
  try {
    localStorage.setItem(LEFT_PANEL_KEY, open ? 'open' : 'closed');
  } catch {
    // private mode: the choice lasts until the page closes
  }
}

function Flow({ store, messages: said, fitView = true, layouter, start, model }: CanvasProps) {
  const { doc, beliefs, stale, status, deleted, rejection, history, canRename: mayRename, guest, legacy, linkEnds, shared, given, viewOnly, onlyOwnerEdits, watching, ended, full, waiting, late, keptMade, signInEnded, dropped, notMade, teacher } = useNetwork(store);
  // a homework's teacher (#3892) is told why they may only look, wherever a viewer is told
  const messages = useMemo(() => (teacher ? { ...said, account: { ...said.account, viewOnlyWhy: said.account.teacherWhy } } : said), [said, teacher]);
  const { state: signIn, account, metLimit, refused, refresh, notify, explain: explainFailure, openSignIn, shareWanted, wantShare } = useAccount();
  const accountId = account?.signedIn ? account.id : undefined;
  useEffect(() => {
    if (accountId) {
      store.signedInAs(accountId);
    } else if (signIn === 'off' || (signIn === 'on' && account)) {
      store.signedInAs(null);
    }
  }, [store, accountId, signIn, account]);
  useEffect(() => {
    if (keptMade > 0) {
      notify({ text: messages.account.keptMade });
    }
  }, [keptMade, notify, messages]);
  useEffect(() => {
    if (ended || signInEnded) {
      void refresh(); // the top bar still shows who was signed in
    }
  }, [ended, signInEnded, refresh]);
  const endedLegacy = useEndedLegacy(store.networkId); // never of a model: this browser keeps no token for one
  // with sign-in on, only its maker's browser may rename a network made before accounts (#2972)
  const canEdit = status !== 'closed' && !viewOnly;
  const canRename = canEdit && mayRename;
  /** What the person tried to use though they may only view the network: the reason shows beside it (#1349). */
  const [explained, setExplained] = useState<HTMLElement | null>(null);
  const explain = viewOnly && status !== 'closed' ? setExplained : undefined;
  const blocked = explain && onlyExplains(explain);
  // the owner gave this person another role: the server ends the connection, and the next one says which. Or the owner
  // switched editing off or on for everybody (#3888), which somebody with `Can view` doesn't notice
  const role = useRef<May | null>(null);
  useEffect(() => {
    if (status !== 'ready') {
      return;
    }
    const before = role.current;
    const now = !shared ? null : watching ? 'watch' : viewOnly ? 'view' : 'edit';
    role.current = now;
    if (before && now && now !== before) {
      const { nowViewer, nowWatching, editsAgain, nowEditor } = messages.account;
      if (now === 'edit') {
        notify({ text: before === 'watch' ? editsAgain : nowEditor });
      } else if (now === 'view' || before === 'edit') {
        notify({ text: now === 'view' ? nowViewer : nowWatching, window: 'now' });
      }
      setExplained(null);
    }
  }, [status, shared, viewOnly, watching, notify, messages]);
  // `Share` (#1349): the owner's dialog, signing in first for a guest, or why this person can't, beside the button
  const [sharing, setSharing] = useState(false);
  const [noShare, setNoShare] = useState<HTMLElement | null>(null);
  const [claiming, setClaiming] = useState(false);
  const own = !shared && !legacy && !guest && !!account?.signedIn;
  const { fetcher: startFetcher = fetch } = start ?? {};
  /** Class mode (#3888): lets nobody but the owner edit, or everybody again who could before. */
  const switchTo = useCallback(
    async (onlyOwner: boolean) => {
      const heard = store.editingHeard;
      await switchEditing(store.networkId, onlyOwner, startFetcher);
      store.editingSwitched(onlyOwner, heard);
    },
    [store, startFetcher],
  );
  /** The same from the chip and from Search, which say below what came of it. */
  const switchAndSay = useCallback(
    async (onlyOwner: boolean) => {
      const words = messages.account;
      try {
        await switchTo(onlyOwner);
      } catch (error) {
        if (error instanceof AccountError) {
          explainFailure(error);
        } else {
          notify({ text: words.unreachable, problem: true });
        }
        return;
      }
      notify({ text: onlyOwner ? words.nowOnlyWatch : (await someoneCanEdit(store.networkId, startFetcher)) ? words.nowEditAgain : words.nowNobodyEdits });
    },
    [messages, switchTo, explainFailure, notify, store, startFetcher],
  );
  /** The owner's chip, while its text is open. */
  const [chipOpen, setChipOpen] = useState<HTMLElement | null>(null);
  useEffect(() => {
    if (!onlyOwnerEdits) {
      setChipOpen(null); // the chip is gone, perhaps because of another window
    }
  }, [onlyOwnerEdits]);
  const share = useCallback(
    (button: HTMLElement) => {
      if (shared || legacy) {
        setNoShare(button);
      } else if (own) {
        setSharing(true);
      } else {
        wantShare(true);
        openSignIn({ kind: 'share' });
      }
    },
    [shared, legacy, own, wantShare, openSignIn],
  );
  useEffect(() => {
    if (shareWanted && own && status === 'ready') {
      wantShare(false);
      setSharing(true);
    }
  }, [shareWanted, own, status, wantShare]);
  // whose the network is comes with the first `ready`; the button stays through a lost connection
  const known = useRef(false);
  known.current ||= status === 'ready';
  const canAskToShare = signIn === 'on' && !!account && !!doc && known.current && status !== 'closed';
  const expected = useExpectedUtilities(store, doc, status !== 'closed');
  const utilitiesText = doc && expected.utilities ? utilitiesNote(doc, expected.utilities, messages) : null;
  const flow = useReactFlow();
  useScrollEnds();
  const [nodes, setNodes] = useState<BeliefFlowNode[]>([]);
  const [edges, setEdges] = useState<FlowEdge[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  // New network and Open a file… (#1256): the way back to the start of things from inside a network
  const filePicker = useRef<HTMLInputElement>(null);
  // the network's name is edited in place in the top bar (#1262); F2, the palette and a click start it
  const [renaming, setRenaming] = useState(false);
  const [dropping, setDropping] = useState(false);
  const [gallery, setGallery] = useState(false);
  const startDeps = useMemo<StartDeps>(() => ({ ...defaultStartDeps, refused, ...start }), [start, refused]);
  const newNetwork = useCallback(() => {
    void startNew(messages, startDeps).then((problem) => problem && setNotice(problem));
  }, [messages, startDeps]);
  const openFileAsNew = useCallback(
    (file: File) => {
      void startFromFile(file, messages, startDeps).then((problem) => problem && setNotice(problem));
    },
    [messages, startDeps],
  );
  /** A node just renamed from the panel: select it under its new name once it shows. */
  const renamed = useRef<string | null>(null);
  /** Nodes just pasted (#909): select them once they show. */
  const pastedNames = useRef<string[] | null>(null);
  /** How many times the clipboard was pasted since the last copy, to place each paste further. */
  const pastes = useRef(0);
  /** The rail's tool: with a node type, the next click on the empty canvas places such a node. */
  const [tool, setTool] = useState<Tool>('select');
  const [view, setView] = useState<NodeView>(loadView);
  const [leftPanel, setLeftPanel] = useState<boolean>(loadLeftPanel);
  /** The analysis panel (#907) and the nodes its result is about. */
  const [analysis, setAnalysis] = useState(false);
  const [analysisFocus, setAnalysisFocus] = useState<AnalysisFocus | undefined>(undefined);

  // The side panels (#3745). Below WIDE one is in sight at a time, and the others that are open wait for it to close. At the right
  // the analysis goes before the panel of the chosen node, at every width.
  const narrow = !useWindow(WIDE, true);
  const phone = !useWindow(ROOMY, true);
  /** The side whose panel was opened last: it is the one in sight when there is room for one. */
  const [front, setFront] = useState<'left' | 'right'>('left');
  /** Whether a node is being dragged: until the finger is lifted no panel opens or closes, or the canvas would change its size under it. */
  const [held, setHeld] = useState(false);
  useEffect(() => {
    // in the next frame, after React Flow has ended the drag; the first finger counts, as it is the one that holds the node
    const lifted = (event: PointerEvent) => event.isPrimary && requestAnimationFrame(() => setHeld(false));
    window.addEventListener('pointerup', lifted, true);
    window.addEventListener('pointercancel', lifted, true);
    return () => {
      window.removeEventListener('pointerup', lifted, true);
      window.removeEventListener('pointercancel', lifted, true);
    };
  }, []);
  // a model's page shows whose it is at first, where there is room (design §1)
  const [about, setAbout] = useState(() => model !== undefined && window.innerWidth >= 1100);
  const selected = nodes.filter((n) => n.selected);
  const panelsNow = { left: leftPanel, analysis: analysis && doc !== null, node: selected.length === 1 ? selected[0].id : null, front };
  const settled = useRef(panelsNow);
  if (!held || !narrow) {
    settled.current = panelsNow;
  }
  const open = settled.current;
  const [nodeBefore, setNodeBefore] = useState<string | null>(null);
  if (nodeBefore !== open.node) {
    setNodeBefore(open.node);
    if (open.node !== null) {
      setFront('right');
    }
  }
  // a selected node takes the place of "About this model", which comes back after it
  const rightOpen = open.analysis ? 'analysis' : open.node !== null ? 'node' : about && model ? 'about' : null;
  const leftShown = open.left && !(narrow && rightOpen !== null && open.front === 'right');
  const rightShown = narrow && leftShown ? null : rightOpen;
  const onePanel = narrow && doc !== null && (leftShown || rightShown !== null);

  /** What takes the focus once the panels have changed: the first of these selectors that can. */
  const [focusNext, setFocusNext] = useState<{ to: string[]; ifLost?: boolean } | null>(null);
  useEffect(() => {
    // after the command palette, which gives the focus back when it closes
    if (focusNext && !(focusNext.ifLost && document.activeElement !== document.body)) {
      focusNext.to.some((selector) => {
        const target = document.querySelector<HTMLElement>(selector);
        target?.focus({ preventScroll: true });
        return target !== null && document.activeElement === target;
      });
    }
  }, [focusNext]);
  /** Moves the focus below WIDE; a wide window leaves it where it is, as its panels don't take each other's place. */
  const focusOn = useCallback((to: string[], ifLost = false) => {
    if (narrow) {
      setFocusNext({ to, ifLost });
    }
  }, [narrow]);
  // A panel that starts to wait can't keep the focus, for example when the window gets narrower: it goes to the panel that took its
  // place. A layout effect, as the browser drops the focus of a hidden element a moment later. A command of the search has it still
  // to give back, so those that change the panels say it themselves.
  useLayoutEffect(() => {
    if (document.activeElement?.closest('[data-waiting]')) {
      focusOn([PANEL_CLOSE]);
    }
  }, [narrow, leftShown, rightShown, focusOn]);

  /** Opens the evidence panel, or closes it if it is in sight. Bringing one back that waits isn't a choice to remember. */
  const toggleLeftPanel = useCallback(() => {
    if (leftShown) {
      setLeftPanel(false);
      saveLeftPanel(false);
      focusOn(['[data-tool="left-panel"]']);
      return;
    }
    setFront('left');
    if (!leftPanel) {
      setLeftPanel(true);
      saveLeftPanel(true);
    }
  }, [leftShown, leftPanel, focusOn]);
  const toggleAnalysis = useCallback(() => {
    if (rightShown === 'analysis') {
      setAnalysis(false);
      focusOn(['[data-tool="analysis"]']);
    } else {
      setAnalysis(true);
      setFront('right');
    }
  }, [rightShown, focusOn]);
  const openAnalysis = useCallback((tab: AnalysisTab, node?: string) => {
    setAnalysis(true);
    setFront('right');
    setAnalysisFocus((f) => ({ tab, node, seq: (f?.seq ?? 0) + 1 }));
    focusOn([PANEL_CLOSE], true); // the focus may have been in the panel that waits now
  }, [focusOn]);
  /** Whether the node was chosen in the list of the evidence panel, where closing its panel goes back to. */
  const fromList = useRef(false);
  /** A click or a key chose a node on the canvas: its panel comes into sight, also for a node that is chosen already. */
  const chosenOnCanvas = useCallback(() => {
    fromList.current = false;
    setFront('right');
  }, []);
  const closeNode = useCallback(() => {
    setNodes((ns) => ns.map((n) => (n.selected ? { ...n, selected: false } : n)));
    setEdges((es) => es.map((e) => (e.selected ? { ...e, selected: false } : e)));
    const name = JSON.stringify(open.node);
    focusOn([...(fromList.current ? [`.evidence-outline [data-node=${name}]`] : []), `.react-flow__node[data-id=${name}]`]);
  }, [open.node, focusOn]);
  const toggleAbout = () => {
    if (rightShown === 'about') {
      setAbout(false);
      return;
    }
    setAbout(true);
    setFront('right');
    if (open.node !== null) {
      closeNode();
    }
  };
  const chooseView = useCallback((next: NodeView) => {
    setView(next);
    saveView(next);
  }, []);
  /**
   * How the file's positions are scaled so the cards of this view do not overlap (#1257): undefined
   * until the first document arrives, null when no scaling is needed. A view change, not an edit.
   */
  const [spread, setSpread] = useState<Spread | null | undefined>(undefined);

  // the store is the source of truth; local state only adds selection and drags in progress
  // this browser's own networks, for the start page: a public server lists only its gallery (#1332)
  const openedId = doc?.networkId;
  const openedName = doc?.name ?? null;
  /** The account this page was opened with: what `ready` says about the network is for it. */
  const openedAs = useRef<string | undefined>(undefined);
  useEffect(() => {
    openedAs.current ??= accountId;
    if (openedAs.current !== accountId && (accountId || !signInEnded)) {
      return; // the sign-in ended or is another's, but the connection is still the first one's: its networks are not noted
    }
    // once `ready` has said whose it is, and the server who is signed in: that decides whether it is noted (#1349)
    // a model is not one of the person's networks
    if (!model && openedId && status === 'ready' && signIn !== 'unknown' && (signIn === 'off' || account)) {
      noteOpened(openedId, openedName, accountId ?? null, legacy ? 'legacy' : shared && !shared.member && !teacher ? 'link' : 'own'); // a student's copy is not noted here (#3892)
    }
  }, [openedId, openedName, status, signIn, account, accountId, legacy, shared, teacher, signInEnded]);
  // one that does not open any more leaves the list (§6); while signed out of it, signing in again may open it
  const gone = signIn === 'on' && (deleted || (ended !== null && ended !== 'signed-out'));
  useEffect(() => {
    if (gone) {
      forgetUnopenable(store.networkId);
    }
  }, [gone, store]);

  useEffect(() => {
    if (doc && spread === undefined) {
      return; // wait for the spread of the first document, so the cards never show stacked (#1257)
    }
    if (doc) {
      // nodes to select once they show: pasted ones (#909), or one just renamed. Read here, not
      // in the updater, which StrictMode runs twice.
      const has = (name: string) => doc.nodes.some((n) => n.name === name);
      let select: string[] | null = null;
      let only = false;
      if (pastedNames.current && pastedNames.current.every(has)) {
        select = pastedNames.current;
        only = true;
        pastedNames.current = null;
      } else if (renamed.current && has(renamed.current)) {
        select = [renamed.current];
        renamed.current = null;
      }
      setNodes((previous) => {
        const next = toFlowNodes(doc, beliefs, stale, previous, expected.utilities, spread);
        if (select === null) {
          return next;
        }
        // a paste selects just the copies; a rename keeps the selection and adds the new name
        return next.map((n) => (select.includes(n.id) ? { ...n, selected: true } : only && n.selected ? { ...n, selected: false } : n));
      });
      setEdges((previous) => toFlowEdges(doc, previous));
    }
    // also when a change was not made: the canvas may have moved or removed something already (#3670)
  }, [doc, beliefs, stale, expected.utilities, spread, notMade]);

  // the account changes while the page is open, which is no reason to say a refusal again
  const offerSignIn = useRef(metLimit);
  offerSignIn.current = metLimit;
  useEffect(() => {
    // for a limit that signing in lifts, a dialog says so (#1348)
    if (rejection && !offerSignIn.current(rejection.error.guestLimit)) {
      setNotice(messages.rejected(rejection.action, rejection.error.message));
    }
  }, [rejection, messages]);
  // once when the network becomes too large for a guest, not again for every edit after that
  const beliefsLimit = beliefs?.error?.guestLimit;
  useEffect(() => {
    offerSignIn.current(beliefsLimit);
  }, [beliefsLimit]);

  const send = useCallback(
    (op: CanvasOp | null, told = false) => {
      if (op) {
        setNotice(null);
        void store.edit(op.action, op.args, told);
      }
    },
    [store],
  );

  /** The nodes that the pointer is dragging now. */
  const draggedNow = useRef(new Set<string>());
  /** Those it was dragging when the owner switched editing off, until the pointer lets go: they don't move any more (#3888). */
  const stopped = useRef(new Set<string>());
  const latest = useRef({ doc, beliefs, stale, utilities: expected.utilities, spread });
  latest.current = { doc, beliefs, stale, utilities: expected.utilities, spread };
  useEffect(() => {
    if (!viewOnly) {
      return;
    }
    const moving = draggedNow.current.size > 0 || document.querySelector('.react-flow__connection') !== null;
    draggedNow.current.forEach((id) => stopped.current.add(id));
    draggedNow.current.clear();
    // the next touch is a new move, even if the end of this one was never heard
    window.addEventListener('pointerdown', () => stopped.current.clear(), { capture: true, once: true });
    // React Flow ends an arc that is being drawn, and a drag with the mouse, only when the button goes up
    if (moving) {
      document.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, view: window }));
    }
    // the network looks as it is on the server
    const now = latest.current;
    if (now.doc && now.spread !== undefined) {
      const { doc: shownDoc, spread: shownSpread } = now;
      setNodes((all) => toFlowNodes(shownDoc, now.beliefs, now.stale, all.map((n) => (n.dragging ? { ...n, dragging: false } : n)), now.utilities, shownSpread));
    }
  }, [viewOnly]);
  const onNodesChange = useCallback(
    (changes: NodeChangeset<BeliefFlowNode>) => {
      if (changes.getByType('select').some((change) => change.selected)) {
        fromList.current = false;
      }
      for (const change of [...changes.getByType('position')]) {
        if (store.viewOnly || stopped.current.has(change.id)) {
          changes.remove(change);
          if (change.dragging === false) {
            stopped.current.delete(change.id);
          }
        }
      }
      setNodes((n) => changes.applyTo(n));
      // Every move that ends says so here, with `dragging: false`: a drag, one that a second finger cut short, for which
      // onNodeDragStop isn't called, and each press of an arrow key, which has no other event (#4038).
      const ended: { id: string; position: { x: number; y: number } }[] = [];
      let byKey = true;
      for (const change of changes.getByType('position')) {
        if (change.dragging) {
          draggedNow.current.add(change.id);
        } else if (change.dragging === false && change.position) {
          byKey = !draggedNow.current.delete(change.id) && byKey;
          ended.push({ id: change.id, position: change.position });
        }
      }
      const now = ended.length > 0 ? store.view() : null;
      if (now) {
        // the canvas shows the spread positions: the file keeps the unspread ones (#1257)
        const inFile = ended.map((d) => ({ id: d.id, position: spread ? fromView(spread, d.position) : d.position }));
        const move = asOne(moveOps(now, inFile), messages.moveStep);
        if (move && byKey) {
          setNotice(null);
          store.nudge(move.action, move.args);
        } else {
          send(move);
        }
      }
    },
    [store, spread, messages, send],
  );
  const onEdgesChange = useCallback((changes: EdgeChangeset<FlowEdge>) => setEdges((e) => changes.applyTo(e)), []);

  const isValidConnection = useCallback(
    (c: FlowEdge | Connection) => !!doc && !!c.source && !!c.target && !wouldCycle(doc, c.source, c.target),
    [doc],
  );

  const onConnect = useCallback(
    (c: Connection) => {
      if (!doc || !c.source || !c.target) {
        return;
      }
      const continuous = [c.source, c.target].find((name) => isContinuous(doc, name));
      if (continuous !== undefined) {
        setNotice(messages.noArcContinuous(continuous));
        return;
      }
      if (doc.nodes.find((n) => n.name === c.source)?.type === 'utility') {
        setNotice(messages.utilityNoChildren(c.source));
        return;
      }
      if (wouldCycle(doc, c.source, c.target)) {
        setNotice(messages.cycle(c.source, c.target));
        return;
      }
      if (!doc.edges.some((e) => e.from === c.source && e.to === c.target)) {
        send({ action: 'add_edge', args: { from: c.source, to: c.target } });
      }
    },
    [doc, messages, send],
  );

  // how high the notices are, so that on a phone the last row of a panel can be scrolled above them (shell.css)
  const notices = useRef<HTMLDivElement>(null);
  const canvasArea = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const root = document.documentElement;
    const measure = () => root.style.setProperty('--ub-notices', `${notices.current?.offsetHeight ?? 0}px`);
    measure();
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(measure);
    if (notices.current) {
      observer?.observe(notices.current);
    }
    return () => {
      observer?.disconnect();
      root.style.removeProperty('--ub-notices');
    };
  }, []);

  /** The question before a delete or cut that can't be undone, while it is open (#3670). */
  const [losing, setLosing] = useState<{ cut: boolean; answer: (yes: boolean) => void } | null>(null);
  /** Whether the person agreed to the delete that comes next. */
  const agreed = useRef(false);
  /** Whether to go on: at once if it can be undone, else as the person answers. */
  const askFirst = useCallback(
    (op: CanvasOp | null, cut: boolean) => {
      // a yes to an earlier question whose delete never ran says nothing about this one (#3791)
      agreed.current = false;
      return op && store.undoTooLarge(op.action, op.args)
        ? new Promise<boolean>((resolve) => {
            setLosing({
              cut,
              answer: (yes) => {
                setLosing(null);
                agreed.current = yes;
                resolve(yes);
              },
            });
          })
        : null;
    },
    [store],
  );
  useEffect(() => {
    if (losing && !canEdit) {
      losing.answer(false);
    }
  }, [losing, canEdit]);
  /** Deletes what is still there: somebody else may have changed the network while the question was open. */
  const deleteNow = useCallback(
    (names: string[], cut: { from: string; to: string }[], step: string) => {
      const now = store.view();
      const ops = deleteOps(
        names.filter((name) => now?.nodes.some((n) => n.name === name)),
        cut.filter((e) => now?.edges.some((x) => x.from === e.from && x.to === e.to)),
      );
      send(asOne(ops, step), agreed.current);
      agreed.current = false;
    },
    [store, send],
  );

  /** Says why nothing is deleted if a continuous node forbids one of these ops (#3742); false if none does. */
  const forbidden = useCallback(
    (ops: CanvasOp[]) => {
      const now = store.view();
      const why = now && whyNotDeleted(now, ops, messages);
      if (why) {
        setNotice(why);
      }
      return !!why;
    },
    [store, messages],
  );

  // before the canvas takes the nodes away, so that Cancel leaves them and the selection as they were
  const onBeforeDelete: OnBeforeDelete<BeliefFlowNode, FlowEdge> = useCallback(
    async ({ nodes: gone, edges: cut }) => {
      const ops = deleteOps(gone.map((n) => n.id), cut.map((e) => ({ from: e.source, to: e.target })));
      return !forbidden(ops) && ((await askFirst(asOne(ops, messages.deleteStep), false)) ?? true);
    },
    [askFirst, forbidden, messages],
  );
  const onDelete: OnDelete<BeliefFlowNode, FlowEdge> = useCallback(
    ({ nodes: gone, edges: cut }) => {
      deleteNow(gone.map((n) => n.id), cut.map((e) => ({ from: e.source, to: e.target })), messages.deleteStep);
    },
    [messages, deleteNow],
  );

  const addNodeAt = useCallback(
    (clientX: number, clientY: number, type: NodeType = 'chance') => {
      if (!doc) {
        return;
      }
      const at = flow.screenToFlowPosition({ x: clientX, y: clientY });
      const position = spread ? fromView(spread, at) : { x: Math.round(at.x), y: Math.round(at.y) };
      // a decision's options start as the chance node's states; a utility node has none (#908)
      const args =
        type === 'utility'
          ? { name: freeName(doc, messages.newUtilityBase), type, ...position }
          : type === 'decision'
            ? { name: freeName(doc, messages.newDecisionBase), type, states: messages.newNodeStates, ...position }
            : { name: freeName(doc, messages.newNodeBase), states: messages.newNodeStates, ...position };
      placedHere.current = true;
      send({ action: 'add_node', args });
    },
    [doc, flow, messages, send, spread],
  );

  const onDoubleClick = useCallback(
    (event: MouseEvent<HTMLDivElement>) => {
      // only on empty canvas: not on a node, an arc, a handle or the controls
      const target = event.target as Element;
      if (!doc || !target.closest?.('.react-flow') || target.closest('.react-flow__node, .react-flow__edge, .react-flow__handle, .react-flow__panel')) {
        return;
      }
      addNodeAt(event.clientX, event.clientY);
    },
    [doc, addNodeAt],
  );

  const onPaneClick = useCallback(
    (event: MouseEvent) => {
      if (tool !== 'select') {
        if (canEdit) {
          addNodeAt(event.clientX, event.clientY, tool);
        }
        setTool('select');
      }
    },
    [tool, canEdit, addNodeAt],
  );

  // the chance tool needs a network and a connection, as its rail button does
  const canPlace = !!doc && canEdit;

  const undo = useCallback(
    (again: boolean) => {
      if (!canEdit) {
        return;
      }
      setNotice(null);
      const problem = again ? store.redo() : store.undo();
      if (problem?.kind === 'changed') {
        setNotice(messages.undoChanged(problem.node));
      }
    },
    [store, messages, canEdit],
  );

  // an edit that can't be taken back emptied the undo stack: say so once
  const resets = useRef(history.resets);
  useEffect(() => {
    if (history.resets !== resets.current) {
      resets.current = history.resets;
      setNotice(messages.undoReset);
    }
  }, [history.resets, messages]);

  const [layingOut, setLayingOut] = useState(false);
  /** The view that the last fit gave, until then null: somebody who moved the canvas since then keeps their view. */
  const fitted = useRef<Viewport | null>(null);
  const latestDoc = useRef(doc);
  latestDoc.current = doc;
  /** Whether the network was empty when it opened, until its first nodes have arrived; null before the first document. */
  const emptyAtOpen = useRef<boolean | null>(null);
  if (doc && emptyAtOpen.current === null) {
    emptyAtOpen.current = doc.nodes.length === 0;
  }
  /** This person placed a node with a click or a tool: it is where they put it, and the view must not move (#3783). */
  const placedHere = useRef(false);
  /**
   * Brings the whole network on screen, in the next frame, when the cards are where they belong. A network with no nodes is
   * left alone: React Flow would keep the fit waiting and run it on the first node added, which jumps the view (#3783). That
   * is also why the canvas doesn't use React Flow's own `fitView` prop.
   */
  const fit = useCallback(
    (duration = 0) => {
      requestAnimationFrame(() => {
        if (!latestDoc.current?.nodes.length) {
          return;
        }
        void flow.fitView({ padding: FIT_MARGIN, duration }).then(() => {
          fitted.current = flow.getViewport();
        });
      });
    },
    [flow],
  );
  // The evidence panel takes its place from the canvas, on a phone nearly all of it. It appears with the first document and is
  // then shown or hidden: a network that was fitted is fitted again, a frame later, when the canvas has its new width.
  // Not when the panel of a node or the analysis comes or goes there: then the zoom stays, and the chosen node in sight (#3745).
  const panelShown = doc === null ? null : narrow && rightShown ? 'right' : leftShown ? 'left' : null;
  const panelWas = useRef<typeof panelShown>(null);
  useEffect(() => {
    if (panelWas.current === panelShown) {
      return;
    }
    const byNode = panelShown === 'right' || panelWas.current === 'right';
    panelWas.current = panelShown;
    if (byNode) {
      return;
    }
    const now = flow.getViewport();
    const last = fitted.current;
    if (fitView && (last === null || (last.x === now.x && last.y === now.y && last.zoom === now.zoom))) {
      requestAnimationFrame(() => fit());
    }
  }, [panelShown, fitView, fit, flow]);

  /** Lays the network out with ELK and sends it as one step (#903), then fits it on screen. */
  const autoLayout = useCallback(async () => {
    if (!doc || layingOut) {
      return;
    }
    setLayingOut(true);
    try {
      const measured = new Map(flow.getNodes().map((n) => [n.id, n.measured]));
      const op = await layoutNetwork(
        doc.nodes.map((n) => ({ name: n.name, x: n.x, y: n.y, width: measured.get(n.name)?.width ?? cardSize(n, view).width, height: measured.get(n.name)?.height ?? cardSize(n, view).height })),
        doc.edges,
        layouter,
      );
      if (op) {
        send({ action: op.action, args: { ...op.args, name: messages.layoutStep } });
        setSpread(null); // the layout's positions are made for the cards: no scaling on top (#1257)
        fit(200);
      }
    } catch (error) {
      setNotice(messages.layoutFailed(error instanceof Error ? error.message : String(error)));
    } finally {
      setLayingOut(false);
    }
  }, [doc, fit, flow, layingOut, layouter, messages, send, view]);

  // The spread (#1257): when the first document arrives, and when the view changes (cards grow from
  // compact to beliefs), scale the file's positions about their centre until the cards clear each
  // other. If even the capped factor leaves overlaps, lay the network out (once per change) when
  // editing is allowed, else show the capped spread. Then fit the network on screen.
  const spreadView = useRef<NodeView | null>(null);
  const [fellBack, setFellBack] = useState(false);
  useEffect(() => {
    const current = latestDoc.current;
    if (!current || spreadView.current === view) {
      return;
    }
    const first = spreadView.current === null;
    let next = spreadFor(current.nodes, view);
    if (next === null && status === 'connecting' && first) {
      return; // the layout is an edit, and only `ready` says whether this browser may make one (#1349)
    }
    spreadView.current = view;
    if (next === null) {
      if (canEdit && !fellBack) {
        setFellBack(true);
        void autoLayout();
        next = NO_SPREAD; // the layout moves the nodes themselves
      } else {
        next = cappedSpread(current.nodes);
      }
    }
    setSpread(next === NO_SPREAD || next.factor === 1 ? null : next);
    if (!first) {
      fit(200);
    } else if (fitView) {
      fit(); // the first fit, once the cards are spread
    }
  }, [doc, view, status, canEdit, fellBack, autoLayout, fit, fitView]);

  // The first nodes of a network that opened empty (#3783): pasted, or added by somebody else or by a script. When some
  // of them aren't on screen, bring the network into view. Nodes that are all in sight leave the view as it is.
  const measuredAll = useNodesInitialized();
  useEffect(() => {
    if (!emptyAtOpen.current || !measuredAll || !doc?.nodes.length) {
      return;
    }
    emptyAtOpen.current = false;
    const area = canvasArea.current?.getBoundingClientRect();
    if (!fitView || placedHere.current || !area) {
      return;
    }
    const { x, y, zoom } = flow.getViewport();
    const all = flow.getNodesBounds(flow.getNodes());
    const left = all.x * zoom + x;
    const top = all.y * zoom + y;
    if (left < 0 || top < 0 || left + all.width * zoom > area.width || top + all.height * zoom > area.height) {
      fit(200);
    }
  }, [measuredAll, doc, fitView, fit, flow]);

  const clearEvidence = useCallback(() => {
    if (doc && canEdit) {
      send(clearAllOp(doc));
    }
  }, [doc, canEdit, send]);
  /** Ctrl+L: the evidence panel's filter, opening the panel if needed (#905). */
  const filterNodes = useCallback(() => {
    setFront('left');
    if (!leftPanel) {
      setLeftPanel(true);
      saveLeftPanel(true);
    }
    requestAnimationFrame(() => document.querySelector<HTMLInputElement>('.evidence-filter')?.focus());
  }, [leftPanel]);

  // ⌘P prints the network (#958); set once printNetwork exists, further down
  const printRef = useRef<() => void>(() => {});

  // V, N, D and U pick the tool, L lays out, Escape goes back to select; ⌘Z / Ctrl+Z undo,
  // ⇧⌘Z / Ctrl+Y redo. Not while typing, where the field keeps its own undo.
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const key = event.key.toLowerCase();
      const mod = (event.metaKey || event.ctrlKey) && !event.altKey;
      // ⌘K opens the palette from anywhere, even a field
      if (mod && key === 'k') {
        event.preventDefault();
        setPalette(true);
        return;
      }
      if (target?.closest?.('input, textarea, select, [contenteditable="true"], [role="dialog"]')) {
        return;
      }
      // the desktop's shortcuts (#905): find, filter, clear evidence, select all
      if (mod && !event.shiftKey && (key === 'f' || key === 'l' || key === 'r' || key === 'a' || key === 'p')) {
        event.preventDefault();
        if (key === 'p') {
          printRef.current();
        } else if (key === 'f') {
          setPalette(true);
        } else if (key === 'l') {
          filterNodes();
        } else if (key === 'r') {
          clearEvidence();
        } else {
          setNodes((ns) => ns.map((n) => (n.selected ? n : { ...n, selected: true })));
        }
        return;
      }
      if (event.key === 'F2' && !mod && !event.shiftKey && !event.altKey) {
        event.preventDefault();
        if (canRename) {
          setRenaming(true);
        }
        return;
      }
      if (event.key === '?' && !mod) {
        event.preventDefault();
        setShortcuts(true);
        return;
      }
      if ((event.metaKey || event.ctrlKey) && !event.altKey && (key === 'z' || (key === 'y' && event.ctrlKey))) {
        event.preventDefault();
        undo(key === 'y' || event.shiftKey);
        return;
      }
      if (event.metaKey || event.ctrlKey || event.altKey) {
        return;
      }
      if (key === 'v' || key === 'escape') {
        setTool('select');
      } else if (key === 'n' && canPlace) {
        setTool('chance');
      } else if (key === 'd' && canPlace) {
        setTool('decision');
      } else if (key === 'u' && canPlace) {
        setTool('utility');
      } else if (key === 'l' && canPlace) {
        void autoLayout();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [canPlace, undo, autoLayout, filterNodes, clearEvidence, status, canRename]);

  /** Enters the findings of an evidence file (#962), as the desktop's EvidenceIO reads it. */
  const loadEvidence = useCallback(
    async (file: File) => {
      if (!doc) {
        return;
      }
      if (file.size > MAX_FILE_BYTES) {
        setNotice(messages.scenariosFileTooLarge(MAX_FILE_BYTES / 1_000_000));
        return;
      }
      const parsed = parseEvidenceFile(await file.text(), doc);
      const count = Object.keys(parsed.evidence).length;
      if (count > 0) {
        send({ action: 'set_evidence', args: { evidence: parsed.evidence } });
      }
      const { shown, more } = capped([...parsed.unknownNodes, ...parsed.unknownStates], MAX_PROBLEMS);
      setNotice(messages.evidenceLoaded(count, shown, more));
    },
    [doc, messages, send],
  );
  /** Saves the observed states as an evidence file the desktop can load (#962). */
  const saveEvidence = useCallback(() => {
    if (!doc) {
      return;
    }
    const { text, skipped } = evidenceFileText(doc);
    download(new Blob([text], { type: 'text/plain' }), `${doc.name ?? 'network'}-evidence.txt`);
    if (skipped.length > 0) {
      setNotice(messages.evidenceSaved(skipped));
    }
  }, [doc, messages]);
  /** Aligns or distributes the selected nodes as one step (#964). */
  const arrangeSelection = useCallback(
    (arrangement: Arrangement) => {
      if (!doc) {
        return;
      }
      const boxes = flow
        .getNodes()
        .filter((n) => n.selected)
        .map((n) => ({ id: n.id, x: n.position.x, y: n.position.y, width: n.measured?.width ?? 0, height: n.measured?.height ?? 0 }));
      // the boxes are on the canvas, spread; the moves are in the file's positions (#1257)
      const moves = arrange(boxes, arrangement).map((m) => ({ id: m.id, position: spread ? fromView(spread, m.position) : m.position }));
      send(asOne(moveOps(doc, moves), messages.arrangeStep));
    },
    [doc, flow, messages, send, spread],
  );
  const arrangeLabels = useMemo<Record<Arrangement, string>>(() => ({
    left: messages.alignLeft,
    center: messages.alignCenter,
    right: messages.alignRight,
    top: messages.alignTop,
    middle: messages.alignMiddle,
    bottom: messages.alignBottom,
    distributeHorizontally: messages.distributeHorizontally,
    distributeVertically: messages.distributeVertically,
  }), [messages]);
  const onRenamed = useCallback((name: string) => {
    renamed.current = name;
  }, []);

  const onState = useCallback(
    (node: string, state: string, ruleOut = false) => {
      if (doc) {
        send(evidenceOp(doc, node, state, ruleOut));
      }
    },
    [doc, send],
  );

  /** The node whose soft evidence dialog is open (#906). */
  const [softNode, setSoftNode] = useState<string | null>(null);
  const softTarget = softNode ? doc?.nodes.find((n) => n.name === softNode) : undefined;
  const [conditionalNode, setConditionalNode] = useState<string | null>(null);
  const conditionalTarget = conditionalNode ? doc?.nodes.find((n) => n.name === conditionalNode) : undefined;

  /** The command palette and the shortcuts dialog (#905). */
  const [palette, setPalette] = useState(false);
  const [shortcuts, setShortcuts] = useState(false);
  const [highlight, setHighlight] = useState<ReadonlySet<string>>(new Set());
  const onHighlight = useCallback((names: string[]) => {
    setHighlight((current) => (names.length === 0 && current.size === 0 ? current : new Set(names)));
  }, []);

  const evidence: EvidenceHandler = useMemo(
    () => ({ onState, onSoft: explain ? undefined : setSoftNode, explain, why: whyViewOnly(messages, watching), enabled: status !== 'closed', messages }),
    [onState, explain, watching, status, messages],
  );

  const clearAll = doc ? clearAllOp(doc) : null;

  /** The node that findNode was asked for last. */
  const [asked, setAsked] = useState<{ node: string } | null>(null);
  /** Selects a node and brings it to the middle of the view (the Nodes outline, #900), and its panel into sight. */
  const findNode = useCallback(
    (name: string) => {
      fromList.current = false;
      setNodes((ns) => ns.map((n) => (n.selected === (n.id === name) ? n : { ...n, selected: n.id === name })));
      setFront('right');
      setAsked({ node: name });
      const node = flow.getNode(name);
      if (node && !narrow) {
        void flow.setCenter(node.position.x, node.position.y, { zoom: Math.max(flow.getZoom(), 0.8), duration: 200 });
      }
    },
    [flow, narrow],
  );
  /** The same from the list or from Search, whose place the panel takes: it gets the focus too. */
  const findAndOpen = useCallback(
    (name: string) => {
      findNode(name);
      focusOn([PANEL_CLOSE]);
    },
    [findNode, focusOn],
  );
  const findInList = useCallback(
    (name: string) => {
      findAndOpen(name);
      fromList.current = true;
    },
    [findAndOpen],
  );

  /** Moves the canvas until the whole card of a node is in sight, as little as it can or from the middle of the room (#3745). */
  const showCard = useCallback(
    (name: string, middle: boolean) => {
      const area = canvasArea.current?.getBoundingClientRect();
      const node = flow.getNode(name);
      const inDoc = latest.current.doc?.nodes.find((n) => n.name === name);
      if (!area?.width || !node || !inDoc) {
        return;
      }
      const now = flow.getViewport();
      const zoom = middle ? Math.max(now.zoom, 0.8) : now.zoom;
      const x = middle ? area.width / 2 - node.position.x * zoom : now.x;
      const y = middle ? area.height / 2 - node.position.y * zoom : now.y;
      const size = cardSize(inDoc, view); // for a card so new that it isn't measured yet
      const halfWidth = ((node.measured?.width ?? size.width) * zoom) / 2 + RING;
      const halfHeight = ((node.measured?.height ?? size.height) * zoom) / 2 + RING;
      const centre = { x: x + node.position.x * zoom, y: y + node.position.y * zoom };
      const cover = (selector: string) => {
        const box = canvasArea.current?.querySelector(selector)?.getBoundingClientRect();
        return box?.width ? { left: box.left - area.left, right: box.right - area.left, top: box.top - area.top, bottom: box.bottom - area.top } : null;
      };
      const move = moveInSight(
        { left: centre.x - halfWidth, right: centre.x + halfWidth, top: centre.y - halfHeight, bottom: centre.y + halfHeight },
        { left: 0, top: 0, right: area.width, bottom: area.height },
{ top: cover('.ub-view-switch'), corner: cover('.react-flow__minimap') },
      );
      if (middle || move.x !== 0 || move.y !== 0) {
        void flow.setViewport({ x: x + move.x, y: y + move.y, zoom }, { duration: 200 });
      }
    },
    [flow, view],
  );
  const showCardNow = useRef(showCard);
  showCardNow.current = showCard;
  // after the panel has taken its room, so that the canvas has the size it keeps; also when a phone is turned
  const answered = useRef(asked);
  useEffect(() => {
    const middle = asked !== answered.current && asked?.node === open.node;
    answered.current = asked;
    if (narrow && rightShown !== null && open.node !== null) {
      showCardNow.current(open.node, middle);
    }
  }, [asked, narrow, phone, rightShown, open.node]);
  // what the beliefs say about the evidence, only when they are for the network shown. A network with no nodes
  // has no beliefs to compute, and that is how every network starts, so it is not a problem to report (#1881).
  const beliefsFailed = !stale && doc && doc.nodes.length > 0 && beliefs?.error ? beliefs.error : null;
  // The web editor only shows a continuous node (#1206) and has no algorithm that computes beliefs for one, so the
  // core's "go to the Global Options" advice is one nobody here can follow (#2423). Say what is true instead, as a
  // note rather than an alert: the visitor did nothing wrong.
  const needsDesktop = !!beliefsFailed && !!doc && doc.nodes.some((n) => n.type === 'continuous');
  // a model's strip says it instead, with the button to try again (design §7)
  const beliefsError = beliefsFailed && !needsDesktop && !model
      ? (beliefsFailed.guestLimit && account?.guest
          ? messages.account.limit[beliefsFailed.guestLimit](account.guest)
          : messages.beliefsError(beliefsFailed.message))
      : null;
  const pEvidence =
    !stale && doc && Object.keys(doc.evidence).length > 0 && typeof beliefs?.probabilityOfEvidence === 'number'
      ? // with soft evidence the weights are not probabilities, so the number is a likelihood (#906)
        Object.values(doc.evidence).some((f) => isSoft(f))
        ? messages.likelihoodOfEvidence(beliefs.probabilityOfEvidence)
        : messages.probabilityOfEvidence(beliefs.probabilityOfEvidence)
      : null;

  // for the teacher of a homework what changes the copy isn't there, rather than grey (#3892, design §6)
  const undoAndRedo = teacher ? null : (
    <>
      <Tip label={messages.undo} shortcut="Mod+Z">
        <button
          type="button"
          className="ub-icon-button"
          aria-label={messages.undo}
          disabled={!blocked && (!canEdit || !history.undoReady)}
          onClick={() => undo(false)}
          {...blocked}
        >
          <Icon name="undo-2" />
        </button>
      </Tip>
      <Tip label={messages.redo} shortcut="Mod+Shift+Z">
        <button
          type="button"
          className="ub-icon-button ub-flip"
          aria-label={messages.redo}
          disabled={!blocked && (!canEdit || !history.redoReady)}
          onClick={() => undo(true)}
          {...blocked}
        >
          <Icon name="undo-2" />
        </button>
      </Tip>
    </>
  );

  // copy, cut and paste of the selected nodes with the arcs between them (#909), through the
  // system clipboard; not while typing in a field or a dialog, which keep their own
  const selectedNames = useMemo(() => nodes.filter((n) => n.selected).map((n) => n.id), [nodes]);
  const copySelection = useCallback(
    (data: DataTransfer | null, cut: boolean) => {
      const clip = doc ? copyNodes(doc, selectedNames) : null;
      if (!clip || !data) {
        return false;
      }
      // a student's copy gives the teacher nothing to take away (#3892, design §6)
      if (teacher) {
        setNotice(messages.nodesNotCopied);
        return true; // the event is stopped, so nothing reaches the clipboard
      }
      data.setData('text/plain', JSON.stringify(clip));
      pastes.current = 0;
      if (cut && canEdit) {
        const names = clip.nodes.map((n) => n.name);
        const ops = deleteOps(names, []);
        if (forbidden(ops)) {
          return true; // the nodes are on the clipboard, as after Copy
        }
        const cutNow = () => deleteNow(names, [], messages.cutStep);
        const answer = askFirst(asOne(ops, messages.cutStep), true);
        if (answer) {
          void answer.then((yes) => yes && cutNow());
        } else {
          cutNow();
        }
      }
      return true;
    },
    [doc, selectedNames, canEdit, deleteNow, askFirst, forbidden, messages, teacher],
  );
  const pasteClip = useCallback(
    (text: string | null | undefined) => {
      if (doc && isOversizedClip(text)) {
        setNotice(messages.pasteTooLarge);
        return true;
      }
      const clip = parseClip(text);
      if (!doc || !clip || !canEdit) {
        return false;
      }
      const pasted = pasteOps(doc, clip, { x: 40 * (pastes.current + 1), y: 40 * (pastes.current + 1) }, messages.pasteStep);
      if (pasted && store.tooLarge(pasted.op)) {
        setNotice(messages.pasteTooLarge);
        return true;
      }
      pastes.current += 1;
      if (pasted) {
        pastedNames.current = pasted.names;
        fromList.current = false;
        send(pasted.op);
      }
      return true;
    },
    [doc, canEdit, send, messages, store],
  );
  useEffect(() => {
    const inField = (event: Event) => (event.target as HTMLElement | null)?.closest?.('input, textarea, select, [contenteditable="true"], [role="dialog"], [role="alertdialog"]');
    // text selected on the page (in a panel, the status bar) is copied as text, not as nodes
    const selectingText = () => {
      const selection = window.getSelection();
      return !!selection && !selection.isCollapsed && selection.toString().length > 0;
    };
    const onCopy = (event: ClipboardEvent) => {
      if (!inField(event) && !selectingText() && copySelection(event.clipboardData, event.type === 'cut')) {
        event.preventDefault();
      }
    };
    const onPaste = (event: ClipboardEvent) => {
      if (!inField(event) && pasteClip(event.clipboardData?.getData('text/plain'))) {
        event.preventDefault();
      }
    };
    window.addEventListener('copy', onCopy);
    window.addEventListener('cut', onCopy);
    window.addEventListener('paste', onPaste);
    return () => {
      window.removeEventListener('copy', onCopy);
      window.removeEventListener('cut', onCopy);
      window.removeEventListener('paste', onPaste);
    };
  }, [copySelection, pasteClip]);

  /** Saves the canvas as SVG or PNG (#909). */
  const exportImage = useCallback(
    async (format: ImageFormat) => {
      const viewport = document.querySelector<HTMLElement>('.editor .react-flow__viewport');
      const shown = flow.getNodes();
      if (!doc || !viewport || shown.length === 0) {
        return;
      }
      try {
        download(await renderImage(viewport, flow.getNodesBounds(shown), format), imageFileName(doc.name ?? '', format));
      } catch (error) {
        setNotice(messages.imageFailed(error instanceof Error ? error.message : String(error)));
      }
    },
    [doc, flow, messages],
  );

  /** Prints the whole network, fitted to the page, in the light theme (#958). */
  const printNetwork = useCallback(async () => {
    const viewport = document.querySelector<HTMLElement>('.editor .react-flow__viewport');
    const shown = flow.getNodes();
    if (teacher) {
      setNotice(messages.copyNotPrinted);
      return;
    }
    if (!doc || !viewport || shown.length === 0) {
      return;
    }
    try {
      const bounds = flow.getNodesBounds(shown);
      const image = await inLightTheme(() => renderImage(viewport, bounds, 'svg', true));
      const url = URL.createObjectURL(image);
      await printHtml(networkHtml(doc.name ?? '', url), bounds.width > bounds.height, () => URL.revokeObjectURL(url));
    } catch (error) {
      setNotice(messages.printFailed(error instanceof Error ? error.message : String(error)));
    }
  }, [doc, flow, messages, teacher]);

  useEffect(() => {
    printRef.current = () => void printNetwork();
  }, [printNetwork]);

  /** Prints a chance node's table in the desktop's orientation (#958). */
  const printTable = useCallback(
    (name: string) => {
      const node = doc?.nodes.find((n) => n.name === name);
      const html = node && tableHtml(node, { probability: messages.probabilityHeading });
      if (html) {
        void printHtml(html, (node.table?.rows.length ?? 0) > 8);
      }
    },
    [doc, messages],
  );

  // what the command palette offers (#905): the editor's commands, then each node's
  const commands = useMemo<Command[]>(() => {
    if (!doc) {
      return [];
    }
    const editing = canEdit;
    const list: Command[] = [];
    const add = (id: string, label: string, run: () => void, shortcut?: string, when = true) => {
      if (when) {
        list.push({ id, label, node: null, shortcut, run });
      }
    };
    add('rename-network', messages.renameNetwork, () => setRenaming(true), 'F2', canRename);
    add('only-watch', onlyOwnerEdits ? messages.account.letEditAgain : messages.account.letOnlyWatch, () => void switchAndSay(!onlyOwnerEdits), undefined, own && status !== 'closed');
    add('new-network', messages.newNetwork, newNetwork);
    add('open-file', messages.openFile, () => filePicker.current?.click());
    add('open-gallery', messages.gallery.open, () => setGallery(true));
    add('layout', messages.autoLayout, () => void autoLayout(), 'L', editing && doc.nodes.length > 0);
    for (const a of [...ALIGNMENTS, ...DISTRIBUTIONS]) {
      add(`arrange-${a}`, arrangeLabels[a], () => arrangeSelection(a), undefined, editing && selected.length >= minimumFor(a));
    }
    add('clear-all', messages.clearEvidence, clearEvidence, 'Mod+R', editing && Object.keys(doc.evidence).length > 0);
    add('undo', messages.undo, () => undo(false), 'Mod+Z', editing && history.undoReady);
    add('redo', messages.redo, () => undo(true), 'Mod+Shift+Z', editing && history.redoReady);
    // the analyses ask the server about a network, and a model is not one yet (#3607)
    const analyses = !model;
    add('impact', messages.impactTab, () => openAnalysis('impact'), undefined, analyses);
    add('separation', messages.separationTab, () => openAnalysis('separation'), undefined, analyses);
    add('check', messages.checkRun, () => openAnalysis('check'), undefined, analyses);
    add('evaluation', messages.evaluationTab, () => openAnalysis('evaluation'), undefined, analyses && doc.nodes.some((n) => n.type === 'chance'));
    add('left-panel', leftShown ? messages.hideLeftPanel : messages.showLeftPanel, () => {
      toggleLeftPanel();
      if (!leftShown) {
        focusOn([PANEL_CLOSE], true); // as in openAnalysis
      }
    });
    add('filter', messages.shortcutFilter, filterNodes, 'Mod+L');
    add('view', view === 'beliefs' ? messages.cmdCompactView : messages.cmdBeliefsView, () => chooseView(view === 'beliefs' ? 'compact' : 'beliefs'));
    const keeps = !teacher && doc.nodes.length > 0; // the teacher of a homework takes nothing away (#3892)
    add('export-svg', messages.exportSvg, () => void exportImage('svg'), undefined, keeps);
    add('export-png', messages.exportPng, () => void exportImage('png'), undefined, keeps);
    add('print', messages.printNetwork, () => void printNetwork(), 'Mod+P', keeps);
    add('fit', messages.fitView, () => fit());
    add('shortcuts', messages.shortcutsTitle, () => setShortcuts(true), '?');
    add('guide', messages.userGuide, () => window.open(messages.userGuideUrl, '_blank', 'noreferrer'));
    for (const n of doc.nodes) {
      const description = n.description && n.description !== n.name ? n.description : undefined;
      const node = (id: string, label: string, run: () => void, when = true) => {
        if (when) {
          list.push({ id: `${id}:${n.name}`, label, node: n.name, description, run });
        }
      };
      const evidenceNode = n.type === 'chance' || n.type === 'decision';
      node('goto', messages.cmdGoTo, () => findAndOpen(n.name));
      node('edit', messages.cmdEditTable, () => {
        setAnalysis(false);
        findAndOpen(n.name);
      });
      node('soft', messages.softEvidenceOpen, () => setSoftNode(n.name), editing && evidenceNode);
      node('conditional', messages.conditionalOpen, () => setConditionalNode(n.name), editing && evidenceNode);
      node('clear', messages.cmdClearNode, () => send({ action: 'clear_evidence', args: { nodes: [n.name] } }), editing && doc.evidence[n.name] !== undefined);
      node('impact', messages.cmdImpact, () => openAnalysis('impact', n.name), analyses && n.type === 'chance' && doc.evidence[n.name] === undefined);
      node('separation', messages.cmdSeparation, () => openAnalysis('separation', n.name), analyses);
      node('print-table', messages.printTable, () => printTable(n.name), !teacher && n.type === 'chance' && !!n.table && n.table.rows.length > 0);
    }
    return list;
  }, [doc, canEdit, messages, newNetwork, history, leftShown, view, autoLayout, clearEvidence, undo, openAnalysis, toggleLeftPanel, focusOn, filterNodes, chooseView, fit, findAndOpen, send, selected.length, arrangeSelection, arrangeLabels, exportImage, printNetwork, printTable, canRename, own, onlyOwnerEdits, switchAndSay, status, model, teacher]);

  const statusText = status === 'ready' ? (late ? messages.statusSaving : messages.statusReady)
    : status === 'closed' ? messages.statusClosed : full ? messages.account.statusFull : late ? messages.statusNotSaved : messages.statusConnecting;

  const connected = status === 'ready';
  return (
    <div
      className={`editor${tool !== 'select' ? ' placing' : ''}${dropping ? ' dropping' : ''}`}
      data-drop-label={messages.dropToOpen}
      onDragOver={(event) => {
        // only a file: dragging a node or text keeps its own behaviour
        if (hasFiles(event.dataTransfer?.types)) {
          event.preventDefault();
          setDropping(true);
        }
      }}
      onDragLeave={(event) => {
        if (event.currentTarget === event.target) {
          setDropping(false);
        }
      }}
      onDrop={(event) => {
        setDropping(false);
        const file = event.dataTransfer?.files?.[0];
        if (file) {
          event.preventDefault();
          openFileAsNew(file);
        }
      }}
    >
      <input
        ref={filePicker}
        type="file"
        hidden
        accept={IMPORT_EXTENSIONS.join(',')}
        aria-label={messages.openFile}
        onChange={(event) => {
          const file = event.target.files?.[0];
          // so that choosing the same file again fires a change
          event.target.value = '';
          if (file) {
            openFileAsNew(file);
          }
        }}
      />
      {gallery && (
        <GalleryDialog
          messages={messages}
          fetcher={startDeps.fetcher}
          onClose={() => setGallery(false)}
          onOpened={(id, model) => location.assign(openedUrl(id, model?.id ?? null))}
        />
      )}
      <TopBar
        messages={messages}
        homeHref={model ? START_PAGE : homeUrl()}
        renaming={renaming}
        onRenaming={setRenaming}
        onRename={doc && canRename ? (name) => send({ action: 'rename_network', args: { name } }) : undefined}
        fileItems={[
          { label: messages.newNetwork, onSelect: newNetwork },
          { label: messages.openFile, onSelect: () => filePicker.current?.click() },
          { label: messages.gallery.open, onSelect: () => setGallery(true), opensDialog: true },
        ]}
        onShortcuts={() => setShortcuts(true)}
        title={doc?.name ?? messages.title}
        badge={doc && (explain ? <ViewOnlyChip messages={messages} watching={watching} explain={explain} /> : own && onlyOwnerEdits && status !== 'closed' && <OnlyWatchChip messages={messages} onOpen={setChipOpen} />)}
        exportHint={messages.exportHint}
        onShare={model ? model.copyLink : canAskToShare && !teacher ? share : undefined}
        shareLabel={model ? messages.gallery.copyLink : undefined}
        exports={
          doc && !teacher
            ? [
                // a model has no file of its own to download yet: a copy has
                ...(model
                  ? []
                  : (['net', 'net.gz', 'xml', 'dne'] as const).map((format) => ({
                      label: { net: messages.exportNet, 'net.gz': messages.exportNetGz, xml: messages.exportXml, dne: messages.exportDne }[format],
                      href: exportUrl(doc.networkId, format),
                    }))),
                { label: messages.exportSvg, onSelect: () => void exportImage('svg') },
                { label: messages.exportPng, onSelect: () => void exportImage('png') },
                { label: messages.printNetwork, onSelect: () => void printNetwork() },
              ]
            : undefined
        }
        commands={[
          [{ items: [{ label: messages.paletteOpen, onSelect: () => setPalette(true), disabled: !doc, opensDialog: true, shortcut: 'Mod+K' }] }],
          [
            {
              items: [
                ...(model ? [{ label: messages.gallery.aboutTitle, onSelect: toggleAbout }] : []),
                ...(teacher
                  ? []
                  : [
                      { label: messages.undo, onSelect: () => undo(false), disabled: !canEdit || !history.undoReady, explain, inBar: true },
                      { label: messages.redo, onSelect: () => undo(true), disabled: !canEdit || !history.redoReady, explain, inBar: true },
                      { label: messages.clearEvidence, onSelect: () => clearAll && send(clearAll), disabled: !clearAll || !canEdit, explain },
                      ...(explain ? [{ label: messages.arrangeMenu, explain }] : []),
                    ]),
              ],
            },
            ...(explain || teacher
              ? []
              : [
                  {
                    label: messages.arrangeMenu,
                    items: [...ALIGNMENTS, ...DISTRIBUTIONS].map((a) => ({
                      label: arrangeLabels[a],
                      onSelect: () => arrangeSelection(a),
                      disabled: !canEdit || selected.length < minimumFor(a),
                    })),
                  },
                ]),
          ],
        ]}
        quick={undoAndRedo}
        actions={
          <>
            <Tip label={messages.paletteLabel} shortcut="Mod+K">
              <button type="button" className="ub-button palette-open" disabled={!doc} onClick={() => setPalette(true)}>
                <Icon name="search" />
                {messages.paletteOpen}
                <kbd>{keys('Mod+K')}</kbd>
              </button>
            </Tip>
            {undoAndRedo}
            {model && (
              <button type="button" className="ub-button" aria-pressed={rightShown === 'about'} onClick={toggleAbout}>
                {messages.gallery.about}
              </button>
            )}
            {teacher ? null : blocked ? (
              <button type="button" className="ub-button" {...blocked}>
                <Icon name="align-start-vertical" />
                {messages.arrangeMenu}
                <span className="ub-caret" aria-hidden="true" />
              </button>
            ) : (
            <Menu.Root>
              <Tip label={messages.arrangeHint}>
                <Menu.Trigger className="ub-button" disabled={!canEdit || selected.length < 2}>
                  <Icon name="align-start-vertical" />
                  {messages.arrangeMenu}
                  <span className="ub-caret" aria-hidden="true" />
                </Menu.Trigger>
              </Tip>
              <Menu.Portal>
                <Menu.Content className="ub-menu" align="end" sideOffset={4}>
                  {ALIGNMENTS.map((a) => (
                    <Menu.Item key={a} className="ub-menu-item" onSelect={() => arrangeSelection(a)}>
                      {arrangeLabels[a]}
                    </Menu.Item>
                  ))}
                  <Menu.Separator className="ub-menu-separator" />
                  {DISTRIBUTIONS.map((a) => (
                    <Menu.Item key={a} className="ub-menu-item" disabled={selected.length < minimumFor(a)} onSelect={() => arrangeSelection(a)}>
                      {arrangeLabels[a]}
                    </Menu.Item>
                  ))}
                </Menu.Content>
              </Menu.Portal>
            </Menu.Root>
            )}
            {!teacher && (
              <button type="button" className="ub-button" disabled={!blocked && (!clearAll || !canEdit)} onClick={() => send(clearAll)} {...blocked}>
                <Icon name="bn-reset-evidence" />
                {messages.clearEvidence}
              </button>
            )}
          </>
        }
      />
      <ToolRail
        messages={messages}
        groups={[
          [
            { id: 'select', icon: 'mouse-pointer-2', label: messages.toolSelect, active: tool === 'select', onClick: () => setTool('select') },
            ...(teacher ? [] : PLACING).map((type) => ({
              id: type,
              icon: type === 'chance' ? 'bn-node-probabilistic' : `bn-node-${type}`,
              label: type === 'chance' ? messages.toolChance : type === 'decision' ? messages.toolDecision : messages.toolUtility,
              active: tool === type,
              disabled: !explain && !canPlace,
              explain,
              onClick: () => setTool(tool === type ? 'select' : type),
            })),
          ],
          [
            {
              id: 'left-panel',
              icon: 'columns-2',
              label: leftShown ? messages.hideLeftPanel : messages.showLeftPanel,
              active: leftShown,
              onClick: toggleLeftPanel,
            },
            {
              id: 'analysis',
              icon: 'scan-eye',
              label: rightShown === 'analysis' ? messages.hideAnalysis : messages.showAnalysis,
              active: rightShown === 'analysis',
              disabled: !doc,
              // the analyses ask the server about a network, and a model is not one yet (#3607)
              ...(model ? { disabled: false, explain } : {}),
              onClick: toggleAnalysis,
            },
            ...(teacher
              ? []
              : [{ id: 'layout', icon: 'list-tree' as const, label: messages.autoLayout, disabled: !explain && (!canPlace || layingOut || !doc?.nodes.length), explain, onClick: () => void autoLayout() }]),
          ],
          [
            { id: 'zoom-in', icon: 'plus', label: messages.zoomIn, onClick: () => void flow.zoomIn() },
            { id: 'zoom-out', icon: 'minus', label: messages.zoomOut, onClick: () => void flow.zoomOut() },
            { id: 'fit', icon: 'expand', label: messages.fitView, onClick: () => fit() },
          ],
        ]}
      />
      {ended && ended !== 'signed-out' && ended !== 'account-deleted' && endedLegacy ? (
        <LegacyBanner messages={messages} networkId={store.networkId} name={doc?.name ?? recentNetworks().find((n) => n.id === store.networkId)?.name ?? null} ends={endedLegacy.end} claimBy={endedLegacy.claimBy} asking={claiming} onAsking={setClaiming} onClaimed={() => undefined} />
      ) : ended ? (
        <EndedStrip messages={messages} ended={ended} kept={store.keptCount} lost={store.lostCount} />
      ) : full ? (
        <FullStrip messages={messages} full={full} signedIn={account?.signedIn === true} edits={waiting} />
      ) : legacy && !deleted ? (
        <LegacyBanner messages={messages} networkId={store.networkId} name={doc?.name ?? null} ends={linkEnds} asking={claiming} onAsking={setClaiming} onClaimed={() => store.reconnect()} />
      ) : given && !deleted ? (
        <GivenStrip messages={messages} onShare={() => setSharing(true)} onClose={() => store.closeGiven()} />
      ) : model ? (
        <ModelStrip messages={messages} model={model} />
      ) : shared && !deleted ? (
        <SharedStrip messages={messages} networkId={store.networkId} shared={shared} watching={watching} onJoined={() => store.reconnect()} />
      ) : (
        guest && <GuestBanner messages={messages} />
      )}
      <div className={`editor-body${onePanel ? ' one-panel' : ''}${phone ? ' phone' : ''}`}>
        {open.left && doc && (
          <EvidencePanel
            nodes={nodes}
            hierarchy={doc.hierarchy}
            evidence={evidence}
            messages={messages}
            pEvidence={pEvidence}
            onClearAll={clearAll && canEdit ? () => send(clearAll) : null}
            onLoadEvidence={canEdit ? (file) => void loadEvidence(file) : null}
            onSaveEvidence={Object.keys(doc.evidence).length > 0 ? saveEvidence : null}
            lookOnly={teacher}
            onFind={findInList}
            onClose={toggleLeftPanel}
            waiting={!leftShown}
          />
        )}
        <div className="canvas" ref={canvasArea} aria-label={messages.canvasLabel} onDoubleClick={onDoubleClick}>
          <HighlightContext value={highlight}>
          <NodeViewContext value={view}>
          <EvidenceContext value={evidence}>
            <ReactFlow<BeliefFlowNode, FlowEdge>
              nodes={nodes}
              edges={edges}
              nodeTypes={nodeTypes}
              onNodesChange={onNodesChange}
              onEdgesChange={onEdgesChange}
              onConnect={onConnect}
              isValidConnection={isValidConnection}
              onBeforeDelete={onBeforeDelete}
              onDelete={onDelete}
              onPaneClick={onPaneClick}
              onNodeDragStart={() => setHeld(true)}
              onNodeClick={chosenOnCanvas}
              onKeyDown={(event) => {
                // the keys with which React Flow chooses a node, on the card itself and not on a button in it
                if ((event.key === 'Enter' || event.key === ' ') && (event.target as Element).matches('.react-flow__node')) {
                  chosenOnCanvas();
                }
              }}
              deleteKeyCode={viewOnly ? null : deleteKeys}
              nodesDraggable={!viewOnly}
              nodeOrigin={nodeOrigin}
              zoomOnDoubleClick={false}
              nodesConnectable={canEdit}
              minZoom={MIN_ZOOM}
              proOptions={{ hideAttribution: true }}
            >
              <Background variant={BackgroundVariant.Dots} gap={20} size={1.5} />
              <MiniMap
                ariaLabel={messages.minimapLabel}
                pannable
                zoomable
                nodeBorderRadius={3}
                style={{ width: 150, height: 96 }}
                nodeColor={(n) => ((n as BeliefFlowNode).data.finding !== null ? 'var(--ub-evidence)' : 'var(--ub-node-border)')}
              />
            </ReactFlow>
          </EvidenceContext>
          </NodeViewContext>
          </HighlightContext>
          <div className="ub-view-switch" role="group" aria-label={messages.viewLabel}>
            <button type="button" aria-pressed={view === 'beliefs'} onClick={() => chooseView('beliefs')}>
              {messages.viewBeliefs}
            </button>
            <button type="button" aria-pressed={view === 'compact'} onClick={() => chooseView('compact')}>
              {messages.viewCompact}
            </button>
          </div>
          <div className="ub-notices" ref={notices}>
          <DroppedEdits messages={messages} edits={dropped} closed={!canEdit} onClose={() => store.dismissDropped()} />
          {deleted && (
            <div role="alert" className="ub-notice">
              <Icon name="triangle-alert" />
              <span>{messages.networkDeleted}</span>
              {ownerToken(store.networkId) && (
                // this browser made it: it can bring it back while the server keeps it (#1283)
                <button
                  type="button"
                  onClick={() =>
                    void restoreNetwork(store.networkId).then(
                      () => window.location.reload(),
                      () => setNotice(messages.restoreFailed),
                    )
                  }
                >
                  {messages.restoreNetwork}
                </button>
              )}
              <a href={homeUrl()}>{messages.deletedBackToStart}</a>
            </div>
          )}
          {needsDesktop && !deleted && !notice && (
            <div role="status" className="ub-notice ub-note">
              <Icon name="info" />
              <span>{messages.beliefsNeedDesktop}</span>
            </div>
          )}
          {(notice ?? (deleted ? null : beliefsError)) && (
            <div role="alert" className="ub-notice">
              <Icon name="triangle-alert" />
              <span>{notice ?? beliefsError}</span>
              {notice && (
                <Tip label={messages.dismiss}>
                  <button type="button" className="ub-icon-button" aria-label={messages.dismiss} onClick={() => setNotice(null)}>
                    <Icon name="minus" />
                  </button>
                </Tip>
              )}
            </div>
          )}
          {notMade && (
            // in a box of its own, which no other message replaces and only the person closes (#3670)
            <div role="alert" className="ub-notice">
              <Icon name="triangle-alert" />
              <span>{messages.notMade(notMade.kind, notMade.count, notMade.change && changeName(notMade.change, messages.account.edits), notMade.needed)}</span>
              <Tip label={messages.dismiss}>
                <button type="button" className="ub-icon-button" aria-label={messages.dismiss} onClick={() => store.dismissNotMade()}>
                  <Icon name="minus" />
                </button>
              </Tip>
            </div>
          )}
          </div>
        </div>
        {open.analysis && doc && (
          <AnalysisPanel
            store={store}
            doc={doc}
            messages={messages}
            enabled={status !== 'closed'}
            onFind={findNode}
            onHighlight={onHighlight}
            onClose={toggleAnalysis}
            focus={analysisFocus}
            waiting={rightShown !== 'analysis'}
          />
        )}
        {model && rightShown === 'about' && <AboutPanel messages={messages} about={model.about} onClose={() => setAbout(false)} />}
        {open.node !== null && (
          // it waits behind the analysis, so that what was typed in it is still there afterwards
          <NodePanel
            store={store}
            messages={messages}
            node={open.node}
            onRenamed={onRenamed}
            onNotice={setNotice}
            onSoftEvidence={canEdit ? setSoftNode : undefined}
            onConditional={canEdit ? setConditionalNode : undefined}
            lookOnly={teacher}
            onClose={narrow ? closeNode : undefined}
            waiting={rightShown !== 'node'}
          />
        )}
        {palette && <CommandPalette commands={commands} messages={messages} onClose={() => setPalette(false)} />}
        {shortcuts && <ShortcutsDialog messages={messages} onClose={() => setShortcuts(false)} />}
        {/* an open one stays while this person may not edit, with what they typed (#3888) */}
        {softTarget && doc && status !== 'closed' && (
          <SoftEvidenceDialog
            key={softTarget.name}
            node={softTarget.name}
            states={softTarget.states}
            finding={doc.evidence[softTarget.name] ?? null}
            messages={messages}
            onSend={send}
            locked={!canEdit}
            onClose={() => setSoftNode(null)}
          />
        )}
        {conditionalTarget && doc && status !== 'closed' && (
          <ConditionalLikelihoodDialog
            key={conditionalTarget.name}
            doc={doc}
            node={conditionalTarget}
            messages={messages}
            onSend={send}
            locked={!canEdit}
            onClose={() => setConditionalNode(null)}
          />
        )}
      </div>
      {losing && (
        <Ask
          text={losing.cut ? messages.cutForGood : messages.deleteForGood}
          yes={losing.cut ? messages.cutStep : messages.deleteStep}
          no={messages.cancel}
          onYes={() => losing.answer(true)}
          onNo={() => losing.answer(false)}
        />
      )}
      {sharing && account && !ended && !deleted && (
        <ShareDialog messages={messages} networkId={store.networkId} name={doc?.name ?? null} account={account} onlyOwnerEdits={onlyOwnerEdits} onSwitch={switchTo} onClose={() => setSharing(false)} fetcher={startDeps.fetcher} />
      )}
      {noShare && (shared || legacy) && (
        <ShareNote messages={messages} networkId={store.networkId} shared={shared} linkEnds={linkEnds} beside={noShare} onClaim={() => setClaiming(true)} onClose={() => setNoShare(null)} />
      )}
      {model && explain && explained && (
        <NoteBeside
          label={messages.account.viewOnly}
          text={messages.gallery.modelWhy}
          beside={explained}
          // with a changed copy there is something to choose, so it asks first (design §2)
          button={
            model.own && !model.own.untouched
              ? { label: messages.gallery.openCopyAsk, busy: false, run: () => { setExplained(null); model.ask(); } }
              : { label: messages.gallery.openModelCopy, busy: model.copying, run: model.openCopy }
          }
          onClose={() => setExplained(null)}
        />
      )}
      {!model && explain && explained && <ViewOnlyNote messages={messages} networkId={store.networkId} name={doc?.name ?? null} watching={watching} beside={explained} teacher={teacher} onClose={() => setExplained(null)} fetcher={startDeps.fetcher} />}
      {chipOpen && own && onlyOwnerEdits && <OnlyWatchNote messages={messages} beside={chipOpen} onSwitchOff={() => {
        // the chip goes away, so the focus goes to what stands for the same dialog
        document.querySelector<HTMLElement>('.share-open')?.focus();
        void switchAndSay(false);
      }} onClose={() => setChipOpen(null)} />}
      <StatusBar
        connection={model ? messages.gallery.modelStatus(model.version) : statusText}
        connected={connected && !late}
        items={[
          doc ? messages.sizeSummary(doc.nodes.length, doc.edges.length) : null,
          pEvidence,
          stale && doc && connected && !late ? <span className="editor-updating">{messages.updating}</span> : null,
        ]}
        // the beliefs' notice already says why the network doesn't compile
        note={expected.error ? !beliefsError && messages.noExpectedUtilities(expected.error) : utilitiesText}
        trailing={
          <>
            <ServiceVersions messages={messages} />
            {doc && !viewOnly && <span className="ub-hint">{messages.canvasHint}</span>}
          </>
        }
      />
    </div>
  );
}
