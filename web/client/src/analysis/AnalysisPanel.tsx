// The analysis panel (issue #907): the desktop's analysis tools over the action layer's read-only
// actions. Evidence impact explains why a probability moved (evidence_impact), Independence asks
// whether nodes are d-separated (d_separated), and Check lists the network's problems
// (check_network), and Evaluation is the desktop's Evaluate network (evaluate, #968). Node names in the results find the node on the canvas, and the nodes a result
// is about are highlighted there. A result says so when the network changed after it was run.

import { useEffect, useRef, useState } from 'react';

import type { Messages } from '../i18n';
import { TOO_LARGE_TO_SEND, type NetworkStore } from '../protocol/store';
import type { NetworkDoc } from '../protocol/types';
import { Icon } from '../shell/Icon';
import { Tip } from '../shell/Tip';
import { waits } from '../shell/waiting';
import { download } from '../canvas/exportImage';
import { MAX_FILE_BYTES, parseScenarioCsv, resultsCsv, type ScenarioFile, type ScenariosData } from './scenarios';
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
import { chanceNodes, evaluationArgs, initialSetup, type EvaluationResult, type EvaluationSetup } from './evaluation';
import './analysis.css';

export type AnalysisTab = 'impact' | 'separation' | 'check' | 'scenarios' | 'tree' | 'evaluation';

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
  /** Another panel has its place (#3745). */
  waiting?: boolean;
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

function useRead<T>(store: NetworkStore, doc: NetworkDoc, messages: Messages) {
  const [run, setRun] = useState<Run<T> | null>(null);
  const start = (action: string, args: Record<string, unknown> | null) => {
    const version = doc.version;
    setRun({ version, outcome: null });
    void store.read(action, args).then((answer) => {
      const tooLarge = answer.error?.code === TOO_LARGE_TO_SEND;
      const why = action === 'query_scenarios' ? messages.scenariosTooBig : messages.readTooLarge;
      setRun({ version, outcome: tooLarge ? { ok: false, error: why } : outcome<T>(answer) });
    });
  };
  return { run, start, clear: () => setRun(null), outdated: run !== null && run.version !== doc.version };
}

export function AnalysisPanel({ store, doc, messages, enabled, onFind, onHighlight, onClose, focus, waiting = false }: AnalysisPanelProps) {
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
    ['evaluation', messages.evaluationTab],
    ['scenarios', messages.scenariosTab],
    ['tree', messages.treeTab],
  ];
  return (
    <aside className="analysis-panel" aria-label={messages.analysisLabel} {...waits(waiting)}>
      <div className="evidence-tabs" role="tablist" aria-label={messages.analysisLabel}>
        {tabs.map(([id, label]) => (
          <button key={id} type="button" role="tab" aria-selected={tab === id} onClick={() => { setTab(id); onHighlight([]); }}>
            {label}
          </button>
        ))}
        <span className="ub-spacer" />
        <Tip label={messages.hideAnalysis}>
          <button type="button" className="ub-icon-button panel-close" aria-label={messages.hideAnalysis} onClick={onClose}>
          <Icon name="scan-eye" />
        </button>
        </Tip>
      </div>
      <div role="tabpanel" aria-label={tabs.find(([id]) => id === tab)![1]} className="analysis-body">
        {tab === 'impact' && <ImpactTab key={key} node={node} store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'separation' && <SeparationTab key={key} node={node} store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'evaluation' && <EvaluationTab key={key} node={node} store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'check' && <CheckTab store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'scenarios' && <ScenariosTab store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
        {tab === 'tree' && <TreeTab store={store} doc={doc} messages={messages} enabled={enabled} onFind={onFind} onHighlight={onHighlight} />}
      </div>
    </aside>
  );
}

type TabProps = Omit<AnalysisPanelProps, 'onClose' | 'focus' | 'waiting'> & { node?: string };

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
  const read = useRead<ImpactResult>(store, doc, messages);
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
  const read = useRead<SeparationResult>(store, doc, messages);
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
  const read = useRead<CheckResult>(store, doc, messages);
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
 * Evidence scenarios from a CSV (#962): one row per case, each run alone with query_scenarios,
 * with the posteriors of the chosen nodes per row and a CSV of the results to download.
 */
function ScenariosTab({ store, doc, messages, enabled }: TabProps) {
  const read = useRead<ScenariosData>(store, doc, messages);
  const picker = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<{ name: string; parsed: ScenarioFile } | null>(null);
  const chance = doc.nodes.filter((n) => n.type === 'chance').map((n) => n.name);
  const [targets, setTargets] = useState<string[]>([]);
  const chosen = targets.filter((t) => chance.includes(t));
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  const args = file ? { scenarios: file.parsed.scenarios, targets: chosen } : null;
  // an op over the socket's message limit would close it (and be sent again on reconnect)
  const tooBig = args !== null && store.tooLarge({ action: 'query_scenarios', args });
  const runnable = enabled && file !== null && file.parsed.problemCount === 0 && file.parsed.scenarios.length > 0 && chosen.length > 0 && !tooBig;
  const run = () => args && !tooBig && read.start('query_scenarios', args);

  const load = async (picked: File) => {
    const texts = {
      unknownColumn: messages.scenariosUnknownColumn,
      unknownState: messages.scenariosUnknownState,
      noRows: messages.scenariosNoRows,
      tooMany: messages.scenariosTooMany,
    };
    const parsed: ScenarioFile =
      picked.size > MAX_FILE_BYTES
        ? { columns: [], scenarios: [], problems: [messages.scenariosFileTooLarge(MAX_FILE_BYTES / 1_000_000)], problemCount: 1 }
        : parseScenarioCsv(await picked.text(), doc, texts);
    setFile({ name: picked.name, parsed });
    read.clear();
    // until chosen, report the nodes the file has no column for
    setTargets((t) => (t.length > 0 ? t : chance.filter((n) => !parsed.columns.includes(n))));
  };

  return (
    <>
      <p className="ub-hint">{messages.scenariosHint}</p>
      <div className="panel-row">
        <button type="button" className="ub-button" onClick={() => picker.current?.click()}>
          <Icon name="folder-open" size={14} />
          {messages.scenariosLoad}
        </button>
        {file && <span className="ub-hint">{messages.scenariosLoaded(file.name, file.parsed.scenarios.length)}</span>}
        <input
          ref={picker}
          type="file"
          hidden
          accept=".csv,.txt,.tsv"
          aria-label={messages.scenariosLoad}
          onChange={(event) => {
            const picked = event.target.files?.[0];
            event.target.value = '';
            if (picked) {
              void load(picked);
            }
          }}
        />
      </div>
      {file && file.parsed.problemCount > 0 && (
        <ul className="panel-problem" role="alert">
          {file.parsed.problems.slice(0, 5).map((p, i) => (
            <li key={i}>{p}</li>
          ))}
          {file.parsed.problemCount > 5 && <li>{messages.scenariosMoreProblems(file.parsed.problemCount - 5)}</li>}
        </ul>
      )}
      {tooBig && file && file.parsed.problemCount === 0 && (
        <p className="panel-problem" role="alert">
          {messages.scenariosTooBig}
        </p>
      )}
      <fieldset className="scenario-targets">
        <legend>{messages.scenariosTargets}</legend>
        {chance.map((n) => (
          <label key={n}>
            <input
              type="checkbox"
              checked={chosen.includes(n)}
              onChange={(e) => setTargets((t) => (e.target.checked ? [...t.filter((x) => chance.includes(x)), n] : t.filter((x) => x !== n)))}
            />
            {n}
          </label>
        ))}
      </fieldset>
      <div className="panel-row">
        <button type="button" className="ub-button primary" disabled={!runnable} onClick={run}>
          {messages.scenariosRun}
        </button>
        <button
          type="button"
          className="ub-button"
          disabled={!result || !file}
          onClick={() => result && file && download(new Blob([resultsCsv(file.parsed, result, messages.scenariosImpossible)], { type: 'text/csv' }), `${doc.name ?? 'network'}-scenarios.csv`)}
        >
          <Icon name="save" size={14} />
          {messages.scenariosDownload}
        </button>
      </div>
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && file && (
        <div className="analysis-result scenario-results">
          <table className="analysis-table">
            <thead>
              <tr>
                <th scope="col">#</th>
                {result.targets.flatMap((t) => t.states.map((s) => <th key={`${t.node}=${s}`} scope="col">{`P(${t.node}=${s})`}</th>))}
              </tr>
            </thead>
            <tbody>
              {result.scenarios.map((row, i) => {
                const byNode = new Map((row.posteriors ?? []).map((p) => [p.node, p.probabilities]));
                const evidence = Object.entries(file.parsed.scenarios[i] ?? {}).map(([n, s]) => `${n} = ${s}`).join(', ');
                return (
                  <tr key={i}>
                    <th scope="row" title={evidence || messages.noEvidence}>{i + 1}</th>
                    {row.error !== undefined
                      ? <td colSpan={result.targets.reduce((a, t) => a + t.states.length, 0)}>{messages.scenariosImpossible}</td>
                      : result.targets.flatMap((t) => (byNode.get(t.node) ?? []).map((p, s) => <td key={`${t.node}-${s}`}>{percent(p)}</td>))}
                  </tr>
                );
              })}
            </tbody>
          </table>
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
  const read = useRead<JunctionTreeData>(store, doc, messages);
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

function EvaluationTab({ store, doc, messages, enabled, onFind, onHighlight, node: asked }: TabProps) {
  const [setup, setSetup] = useState<EvaluationSetup>(() => initialSetup(doc, asked));
  const read = useRead<EvaluationResult>(store, doc, messages);
  const built = evaluationArgs(doc, setup);
  const change = (next: Partial<EvaluationSetup>) => {
    setSetup((s) => ({ ...s, ...next }));
    read.clear();
  };
  const run = () => {
    if ('args' in built) {
      read.start('evaluate', built.args);
    }
  };
  const result = read.run?.outcome?.ok ? read.run.outcome.data : null;
  useEffect(() => {
    onHighlight(result ? [result.target, ...result.evidence.map((e) => e.node)] : []);
  }, [result, onHighlight]);
  const chance = chanceNodes(doc);
  const others = doc.nodes.filter((n) => n.type === 'chance' && n.name !== setup.target);

  return (
    <>
      <p className="ub-hint">{messages.evaluationHint}</p>
      <form
        className="evaluation-form"
        onSubmit={(e) => {
          e.preventDefault();
          run();
        }}
      >
        <label className="panel-row">
          <span>{messages.evaluationTarget}</span>
          <select value={setup.target} onChange={(e) => change({ target: e.target.value, evidence: { ...setup.evidence, [e.target.value]: false }, conditions: { ...setup.conditions, [e.target.value]: '' } })}>
            {chance.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
        <table className="analysis-table analysis-roles">
          <thead>
            <tr>
              <th scope="col">{messages.nodeHeading}</th>
              <th scope="col">{messages.evaluationEvidence}</th>
              <th scope="col">{messages.evaluationCondition}</th>
              <th scope="col">{messages.evaluationCost}</th>
            </tr>
          </thead>
          <tbody>
            {others.map((n) => {
              const isEvidence = !!setup.evidence[n.name];
              return (
                <tr key={n.name}>
                  <th scope="row">{n.name}</th>
                  <td>
                    <input
                      type="checkbox"
                      aria-label={messages.evaluationEvidenceOf(n.name)}
                      checked={isEvidence}
                      onChange={(e) => change({ evidence: { ...setup.evidence, [n.name]: e.target.checked } })}
                    />
                  </td>
                  <td>
                    <select
                      aria-label={messages.evaluationConditionOf(n.name)}
                      value={isEvidence || setup.method === 'exact' ? '' : (setup.conditions[n.name] ?? '')}
                      disabled={isEvidence || setup.method === 'exact'}
                      onChange={(e) => change({ conditions: { ...setup.conditions, [n.name]: e.target.value } })}
                    >
                      <option value="">{messages.evaluationNoCondition}</option>
                      {n.states.map((state) => (
                        <option key={state} value={state}>
                          {state}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <input
                      type="number"
                      min={0}
                      step="any"
                      className="evaluation-cost"
                      aria-label={messages.evaluationCostOf(n.name)}
                      value={setup.costs[n.name] ?? ''}
                      placeholder="0"
                      disabled={!isEvidence}
                      onChange={(e) => change({ costs: { ...setup.costs, [n.name]: e.target.value } })}
                    />
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
        <div className="panel-row evaluation-options">
          <label>
            <span>{messages.evaluationMethod}</span>
            <select value={setup.method} onChange={(e) => change({ method: e.target.value as EvaluationSetup['method'] })}>
              <option value="approximate">{messages.evaluationApproximate}</option>
              <option value="exact">{messages.evaluationExact}</option>
            </select>
          </label>
          {setup.method === 'approximate' && (
            <>
              <label>
                <span>{messages.evaluationSampleSize}</span>
                <input type="number" min={1} max={1000000} step={1} value={setup.sampleSize} onChange={(e) => change({ sampleSize: e.target.value })} />
              </label>
              <label>
                <span>{messages.evaluationSeed}</span>
                <input type="number" step={1} value={setup.seed} onChange={(e) => change({ seed: e.target.value })} />
              </label>
            </>
          )}
        </div>
        <div className="panel-row">
          <button type="submit" className="ub-button primary" disabled={!enabled || !('args' in built)}>
            {messages.evaluationRun}
          </button>
          {'problem' in built && <span className="ub-hint">{messages.evaluationProblem(built.problem)}</span>}
        </div>
      </form>
      <Status run={read.run} outdated={read.outdated} messages={messages} onRerun={run} />
      {result && (
        <div className="analysis-result">
          <p className="analysis-headline">{messages.evaluationPcc(percent(result.pcc))}</p>
          <p className="ub-hint">
            {result.method === 'exact'
              ? messages.evaluationExactNote
              : result.standardError != null && messages.evaluationStandardError(percent(result.standardError))}
          </p>
          {result.unsampledStates && result.unsampledStates.length > 0 && (
            <p role="alert" className="panel-problem">
              {messages.evaluationUnsampled(result.unsampledStates.join(', '))}
            </p>
          )}
          <table className="analysis-table evaluation-matrix">
            <caption>
              {messages.evaluationMatrix}
              <span className="ub-hint"> {messages.evaluationMatrixHint}</span>
            </caption>
            <thead>
              <tr>
                <td />
                {result.states.map((state) => (
                  <th key={state} scope="col">
                    {messages.evaluationTrue(state)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {result.confusionMatrix.map((row, i) => (
                <tr key={i}>
                  <th scope="row">{messages.evaluationPointsTo(result.states[i])}</th>
                  {row.map((value, j) => (
                    <td key={j} className={i === j ? 'evaluation-diagonal' : undefined}>
                      {percent(value)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
          <table className="analysis-table">
            <caption>{messages.evaluationRanking}</caption>
            <thead>
              <tr>
                <th scope="col">{messages.nodeHeading}</th>
                <th scope="col">{messages.evaluationPccWithout}</th>
                <th scope="col">{messages.evaluationImprovement}</th>
                <th scope="col">{messages.evaluationPccAlone}</th>
                <th scope="col">{messages.evaluationCost}</th>
                <th scope="col">{messages.evaluationCostRate}</th>
              </tr>
            </thead>
            <tbody>
              {result.evidence.map((row) => (
                <tr key={row.node}>
                  <th scope="row">
                    <NodeLink name={row.node} onFind={onFind} />
                  </th>
                  <td>{percent(row.marginalPcc)}</td>
                  <td>{messages.percentagePoints(points(row.marginalImprovement))}</td>
                  <td>{percent(row.individualPcc)}</td>
                  <td>{row.cost}</td>
                  <td>{Number(row.costRate.toPrecision(4))}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
