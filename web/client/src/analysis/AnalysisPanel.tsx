// The analysis panel (issue #907): the desktop's analysis tools over the action layer's read-only
// actions. Evidence impact explains why a probability moved (evidence_impact), Independence asks
// whether nodes are d-separated (d_separated), and Check lists the network's problems
// (check_network). Node names in the results find the node on the canvas, and the nodes a result
// is about are highlighted there. A result says so when the network changed after it was run.

import { useEffect, useState } from 'react';

import type { Messages } from '../i18n';
import type { NetworkStore } from '../protocol/store';
import type { NetworkDoc } from '../protocol/types';
import { Icon } from '../shell/Icon';
import { treeRows, type JunctionTreeData } from './junctionTree';
import {
  findingText,
  impactTargets,
  initialRoles,
  outcome,
  percent,
  points,
  separationArgs,
  type CheckResult,
  type ImpactResult,
  type Outcome,
  type Role,
  type SeparationResult,
} from './analysis';
import './analysis.css';

export type AnalysisTab = 'impact' | 'separation' | 'check' | 'tree';

export interface AnalysisPanelProps {
  store: NetworkStore;
  doc: NetworkDoc;
  messages: Messages;
  /** False while reads can't be sent (disconnected). */
  enabled: boolean;
  /** Selects a node and brings it into view. */
  onFind: (node: string) => void;
  /** The nodes to highlight on the canvas (empty for none). */
  onHighlight: (nodes: string[]) => void;
  onClose: () => void;
  /** What to show, e.g. from the command palette: a tab and the node to ask about; a new seq applies it again. */
  focus?: AnalysisFocus;
}

export interface AnalysisFocus {
  tab: AnalysisTab;
  node?: string;
  seq: number;
}

/** A result, the network version it was computed at, and whether it is still running. */
interface Run<T> {
  version: number;
  outcome: Outcome<T> | null;
}

function useRead<T>(store: NetworkStore, doc: NetworkDoc) {
  const [run, setRun] = useState<Run<T> | null>(null);
  const start = (action: string, args: Record<string, unknown> | null) => {
    const version = doc.version;
    setRun({ version, outcome: null });
    void store.read(action, args).then((answer) => setRun({ version, outcome: outcome<T>(answer) }));
  };
  return { run, start, clear: () => setRun(null), outdated: run !== null && run.version !== doc.version };
}

export function AnalysisPanel({ store, doc, messages, enabled, onFind, onHighlight, onClose, focus }: AnalysisPanelProps) {
  const [tab, setTab] = useState<AnalysisTab>(focus?.tab ?? 'impact');
  useEffect(() => {
    if (focus) {
      setTab(focus.tab);
    }
  }, [focus]);
  // a focus remounts its tab, so the node it names is picked
  const node = focus && focus.tab === tab ? focus.node : undefined;
  const key = `${tab}-${focus?.seq ?? 0}`;
  // nothing stays highlighted once the panel closes
  useEffect(() => () => onHighlight([]), [onHighlight]);
  const tabs: [AnalysisTab, string][] = [
    ['impact', messages.impactTab],
    ['separation', messages.separationTab],
    ['check', messages.checkTab],
    ['tree', messages.treeTab],
  ];
  return (
    <aside className="analysis-panel" aria-label={messages.analysisLabel}>
      <div className="evidence-tabs" role="tablist" aria-label={messages.analysisLabel}>
        {tabs.map(([id, label]) => (
          <button key={id} type="button" role="tab" aria-selected={tab === id} onClick={() => { setTab(id); onHighlight([]); }}>
            {label}
          </button>
        ))}
        <span className="ub-spacer" />
        <button type="button" className="ub-icon-button" aria-label={messages.hideAnalysis} title={messages.hideAnalysis} onClick={onClose}>
          <Icon name="scan-eye" />
        </button>
      </div>
      <div role="tabpanel" aria-label={tabs.find(([id]) => id === tab)![1]} className="analysis-body">
        {tab === 'impact' && <ImpactTab key={key} node={node} store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'separation' && <SeparationTab key={key} node={node} store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'check' && <CheckTab store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'tree' && <TreeTab store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
      </div>
    </aside>
  );
}

type TabProps = Omit<AnalysisPanelProps, 'onClose' | 'focus'> & { node?: string };

function NodeLink({ name, onFind }: { name: string; onFind: (n: string) => void }) {
  return (
    <button type="button" className="analysis-node" onClick={() => onFind(name)}>
      {name}
    </button>
  );
}

function Status<T>({ run, outdated, messages, onRerun }: { run: Run<T> | null; outdated: boolean; messages: Messages; onRerun: () => void }) {
  if (run === null) {
    return null;
  }
  if (run.outcome === null) {
    return <p role="status" className="ub-hint">{messages.analysisRunning}</p>;
  }
  return (
    <>
      {!run.outcome.ok && (
        <p role="alert" className="panel-problem">
          {messages.analysisFailed(run.outcome.error)}
        </p>
      )}
      {outdated && (
        <p className="analysis-outdated" role="status">
          {messages.analysisOutdated}{' '}
          <button type="button" className="ub-button" onClick={onRerun}>
            {messages.analysisRerun}
          </button>
        </p>
      )}
    </>
  );
}

function ImpactTab({ store, doc, messages, enabled, onFind, onHighlight, node: asked }: TabProps) {
  const targets = impactTargets(doc);
  const [target, setTarget] = useState(asked && targets.includes(asked) ? asked : (targets[0] ?? ''));
  const node = doc.nodes.find((n) => n.name === target);
  const [state, setState] = useState(node?.states[0] ?? '');
  const read = useRead<ImpactResult>(store, doc);
  // a target that got evidence or went away is replaced by the first one left
  useEffect(() => {
    if (!targets.includes(target)) {
      setTarget(targets[0] ?? '');
    }
  }, [targets, target]);
  useEffect(() => {
    if (node && !node.states.includes(state)) {
      setState(node.states[0]);
    }
  }, [node, state]);
  const run = () => {
    if (target) {
      read.start('evidence_impact', { target, state });
    }
  };
  // asked about a node (from the command palette): answer at once
  useEffect(() => {
    if (asked && enabled && target === asked) {
      run();
    }
  }, []);
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  useEffect(() => {
    onHighlight(result ? [result.target, ...result.pathNodes] : []);
  }, [result, onHighlight]);

  return (
    <>
      <p className="ub-hint">{messages.impactHint}</p>
      {targets.length === 0 ? (
        <p>{messages.impactNoTarget}</p>
      ) : (
        <form
          className="analysis-form"
          onSubmit={(e) => {
            e.preventDefault();
            run();
          }}
        >
          <label>
            {messages.impactTarget}
            <select value={target} onChange={(e) => { setTarget(e.target.value); read.clear(); }}>
              {targets.map((t) => (
                <option key={t}>{t}</option>
              ))}
            </select>
          </label>
          <label>
            {messages.impactState}
            <select value={state} onChange={(e) => { setState(e.target.value); read.clear(); }}>
              {node?.states.map((s) => (
                <option key={s}>{s}</option>
              ))}
            </select>
          </label>
          <button type="submit" className="ub-button primary" disabled={!enabled || !target}>
            {messages.impactRun}
          </button>
        </form>
      )}
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && (
        <div className="analysis-result">
          <p className="analysis-headline">
            {messages.impactHeadline(result.target, result.state, percent(result.with), percent(result.prior))}
          </p>
          {result.impacts.length === 0 ? (
            <p>{messages.impactNoEvidence}</p>
          ) : (
            <table className="analysis-table">
              <thead>
                <tr>
                  <th scope="col">{messages.impactFinding}</th>
                  <th scope="col">{messages.impactWithout}</th>
                  <th scope="col">{messages.impactChange}</th>
                </tr>
              </thead>
              <tbody>
                {result.impacts.map((impact) => (
                  <tr key={impact.node} className={impact.node === result.biggest ? 'biggest' : undefined}>
                    <th scope="row">
                      <NodeLink name={impact.node} onFind={onFind} /> = {findingText(impact.finding, messages.softEvidence)}
                      <div className="analysis-paths">
                        {impact.dSeparated
                          ? messages.impactSeparated
                          : impact.paths.map((p) => p.text).join(' · ') + (impact.morePaths ? ' …' : '')}
                      </div>
                    </th>
                    <td>{percent(impact.without)}</td>
                    <td className={`analysis-change ${impact.direction}`}>{messages.percentagePoints(points(impact.difference))}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </>
  );
}

function SeparationTab({ store, doc, messages, enabled, onFind, onHighlight, node: asked }: TabProps) {
  const [roles, setRoles] = useState<Record<string, Role>>(() => ({ ...initialRoles(doc), ...(asked ? { [asked]: 'x' as Role } : {}) }));
  const args = separationArgs(doc, roles);
  const read = useRead<SeparationResult>(store, doc);
  const run = () => {
    if (args) {
      read.start('d_separated', args.y.length ? args : { x: args.x, z: args.z });
    }
  };
  useEffect(() => {
    if (asked && enabled) {
      run();
    }
  }, []);
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  useEffect(() => {
    onHighlight(result ? result.dSeparatedFromX : []);
  }, [result, onHighlight]);
  const roleNames: [Exclude<Role, ''>, string][] = [
    ['x', 'X'],
    ['y', 'Y'],
    ['z', 'Z'],
  ];

  return (
    <>
      <p className="ub-hint">{messages.separationHint}</p>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          run();
        }}
      >
        <table className="analysis-table analysis-roles">
          <thead>
            <tr>
              <th scope="col">{messages.nodeHeading}</th>
              {roleNames.map(([role, label]) => (
                <th key={role} scope="col" title={messages.separationRole(role)}>
                  {label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {doc.nodes.map((n) => (
              <tr key={n.name}>
                <th scope="row">{n.name}</th>
                {roleNames.map(([role]) => (
                  <td key={role}>
                    <input
                      type="checkbox"
                      aria-label={messages.separationRoleOf(n.name, role)}
                      checked={roles[n.name] === role}
                      onChange={(e) => {
                        setRoles((r) => ({ ...r, [n.name]: e.target.checked ? role : '' }));
                        read.clear();
                      }}
                    />
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
        <div className="panel-row">
          <button type="submit" className="ub-button primary" disabled={!enabled || !args}>
            {messages.separationRun}
          </button>
          {!args && <span className="ub-hint">{messages.separationNeedsX}</span>}
        </div>
      </form>
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && (
        <div className="analysis-result">
          {result.dSeparated !== null && (
            <p className="analysis-headline">
              {result.dSeparated
                ? messages.separationYes(result.x.join(', '), result.y.join(', '), result.z.join(', '))
                : messages.separationNo(result.x.join(', '), result.y.join(', '), result.z.join(', '))}
            </p>
          )}
          <p>{messages.separationFromX(result.x.join(', '))}</p>
          {result.dSeparatedFromX.length === 0 ? (
            <p className="ub-hint">{messages.separationNone}</p>
          ) : (
            <ul className="analysis-list">
              {result.dSeparatedFromX.map((name) => (
                <li key={name}>
                  <NodeLink name={name} onFind={onFind} />
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </>
  );
}

function CheckTab({ store, doc, messages, enabled, onFind, onHighlight }: TabProps) {
  const read = useRead<CheckResult>(store, doc);
  const run = () => read.start('check_network', null);
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  useEffect(() => {
    onHighlight(result ? result.problems.flatMap((p) => (p.node ? [p.node] : [])) : []);
  }, [result, onHighlight]);

  return (
    <>
      <p className="ub-hint">{messages.checkHint}</p>
      <div className="panel-row">
        <button type="button" className="ub-button primary" disabled={!enabled} onClick={run}>
          {messages.checkRun}
        </button>
      </div>
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && (
        <div className="analysis-result">
          <p className="analysis-headline">
            {result.count === 0 ? messages.checkClean : messages.checkFound(result.count)}
            {result.compiles !== null && ` ${result.compiles ? messages.checkCompiles : messages.checkDoesNotCompile}`}
          </p>
          <ul className="analysis-problems">
            {result.problems.map((p, i) => (
              <li key={i}>
                <div className="analysis-problem-head">
                  <Icon name="triangle-alert" size={14} />
                  <span>{messages.problemKind(p.kind)}</span>
                  {p.node && <NodeLink name={p.node} onFind={onFind} />}
                </div>
                <p>{p.problem}</p>
              </li>
            ))}
          </ul>
          {result.notListed > 0 && <p className="ub-hint">{messages.checkMore(result.notListed)}</p>}
        </div>
      )}
    </>
  );
}

/**
 * The junction tree and the desktop's compilation log (#965): the cliques as a tree, linked by
 * their separators; clicking a clique rings its nodes on the canvas.
 */
function TreeTab({ store, doc, messages, onHighlight }: TabProps) {
  const read = useRead<JunctionTreeData>(store, doc);
  const run = () => read.start('junction_tree', null);
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  const [picked, setPicked] = useState<number | null>(null);
  const rows = result ? treeRows(result) : [];
  useEffect(() => {
    const clique = result?.cliques.find((c) => c.index === picked);
    onHighlight(clique ? clique.nodes : []);
  }, [result, picked, onHighlight]);

  return (
    <>
      <p className="ub-hint">{messages.treeHint}</p>
      <div className="panel-row">
        <button type="button" className="ub-button primary" disabled={doc.nodes.length === 0} onClick={() => { setPicked(null); run(); }}>
          {messages.treeRun}
        </button>
      </div>
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && (
        <div className="analysis-result">
          <p className="analysis-headline">{messages.treeSummary(result.cliques.length, result.separators.length)}</p>
          <ul className="junction-tree" aria-label={messages.treeTab}>
            {rows.map(({ clique, depth, separator }) => (
              <li key={clique.index} style={{ paddingLeft: `${depth * 16}px` }}>
                {separator && <span className="junction-separator" title={messages.treeSeparator}>{`[${separator.nodes.join(', ')}]`}</span>}
                <button
                  type="button"
                  className="analysis-node"
                  aria-pressed={picked === clique.index}
                  onClick={() => setPicked((p) => (p === clique.index ? null : clique.index))}
                >
                  {messages.treeClique(clique.index, clique.nodes.join(', '), clique.entries)}
                </button>
              </li>
            ))}
          </ul>
          <details className="junction-log">
            <summary>{messages.treeLog}</summary>
            <pre>{result.log}</pre>
            {result.logTruncated && <p className="ub-hint">{messages.treeLogTruncated}</p>}
          </details>
        </div>
      )}
    </>
  );
}
