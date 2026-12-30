// The inspector for the selected node (issues #797 and #901): its name and description, its states
// (and for a chance node its explanation, #970)
// as chips (drag or Alt+arrow to reorder) and its probability table, in the desktop's layout
// (states as rows, parent combinations as columns) or one row per combination, with the desktop's
// table functions. Changes are drafts until applied; applying sends one op through
// NetworkStore.edit, so it shows at once and rolls back if the service refuses it.

import { createColumnHelper, tableFeatures, useTable } from '@tanstack/react-table';
import { useEffect, useMemo, useState } from 'react';

import type { Messages } from '../i18n';
import type { NetworkStore } from '../protocol/store';
import { EVIDENCE_TYPES } from '../protocol/types';
import type { ContinuousDistribution, EvidenceType, ExplanationPhrase, Finding, NetworkDoc, NetworkNode, NodeTable } from '../protocol/types';
import { likelihoodText } from '../evidence/softEvidence';
import { Icon } from '../shell/Icon';
import { continuousChild } from '../canvas/continuous';
import { useNetwork } from '../canvas/useNetwork';
import { whyViewOnly } from '../account/ViewOnly';
import {
  changed,
  descriptionOf,
  draftOf,
  draftStatesOf,
  fillZerosTable,
  isReorder,
  moveState,
  normalizeRow,
  normalizeTable,
  parentHeaders,
  renameOp,
  rowOk,
  rowSum,
  setCell,
  setCptOp,
  setUtilityOp,
  statesOps,
  statesProblem,
  uniformTable,
  utilityChanged,
  utilityValue,
  validName,
  type DraftRow,
  type DraftState,
  type StatesProblem,
} from './nodeEdit';
import { folderOf, folderPaths, inHierarchy, moveTo, parsePath } from '../protocol/hierarchy';
import { addPhrase, duplicatePhrase, evidenceNodes, explanationDraft, explanationOp, nextEvidenceNode, sameExplanation, type ExplanationDraft } from './explanation';
import { Tip } from '../shell/Tip';
import { waits } from '../shell/waiting';

/** How the table is laid out: the desktop's (states as rows) or one row per parent combination. */
export type CptLayout = 'desktop' | 'rows';
const LAYOUT_KEY = 'unbbayes.cptLayout';

function loadLayout(): CptLayout {
  try {
    return localStorage.getItem(LAYOUT_KEY) === 'rows' ? 'rows' : 'desktop';
  } catch {
    return 'desktop';
  }
}

function saveLayout(layout: CptLayout) {
  try {
    localStorage.setItem(LAYOUT_KEY, layout);
  } catch {
    // private mode: the choice lasts until the page closes
  }
}

export interface NodePanelProps {
  store: NetworkStore;
  messages: Messages;
  node: string;
  /** Called after a rename is sent, so the canvas can keep the node selected. */
  onRenamed?: (newName: string) => void;
  /** Called with a sentence for the notice box when the page doesn't send an edit (#3742). */
  onNotice?: (text: string) => void;
  /** Opens the soft evidence dialog for the node (#906); absent while edits can't be sent. */
  onSoftEvidence?: (node: string) => void;
  /** Opens the conditional likelihood dialog (#966). */
  onConditional?: (node: string) => void;
  /** Ends the choice of the node; set where the first line has the button for it (#3745). */
  onClose?: () => void;
  /** Another panel has its place (#3745). */
  waiting?: boolean;
  /** Only for looking, as a homework's teacher is: the node is text and plain tables, with nothing to type in (#3892). */
  lookOnly?: boolean;
}

export function NodePanel({ store, messages, node: name, onRenamed, onNotice, onSoftEvidence, onConditional, onClose, waiting = false, lookOnly = false }: NodePanelProps) {
  const { doc, status, viewOnly, watching } = useNetwork(store);
  const node = doc?.nodes.find((n) => n.name === name);
  if (!doc || !node) {
    return null;
  }
  // a new key per node, so drafts never leak from one node to another
  return <Panel key={node.name} store={store} messages={messages} doc={doc} node={node} closed={status === 'closed' || viewOnly} viewOnly={viewOnly} watching={watching} onRenamed={onRenamed} lookOnly={lookOnly} onNotice={onNotice} onSoftEvidence={onSoftEvidence} onConditional={onConditional} onClose={onClose} waiting={waiting} />;
}

function Panel({ store, messages, doc, node, closed, viewOnly, watching, onRenamed, onNotice, onSoftEvidence, onConditional, onClose, waiting, lookOnly }: { lookOnly: boolean; store: NetworkStore; messages: Messages; doc: NetworkDoc; node: NetworkNode; closed: boolean; viewOnly: boolean; watching: boolean; onRenamed?: (n: string) => void; onNotice?: (text: string) => void; onSoftEvidence?: (n: string) => void; onConditional?: (n: string) => void; onClose?: () => void; waiting: boolean }) {
  const send = (op: { action: string; args: Record<string, unknown> }) => void store.edit(op.action, op.args);
  return (
    <aside className="node-panel" aria-label={messages.panelLabel(node.name)} {...waits(waiting)}>
      <header className={`panel-head kind-${node.type}`}>
        <span className="belief-dot" aria-hidden="true" />
        <span className="panel-title">{node.name}</span>
        <span className="panel-kind">{messages.nodeKind(node.type)}</span>
        {onClose && (
          <Tip label={messages.close}>
            <button type="button" className="ub-icon-button panel-close" aria-label={messages.close} onClick={onClose}>
              <span aria-hidden="true">✕</span>
            </button>
          </Tip>
        )}
      </header>
      {viewOnly && <p className="panel-view-only">{whyViewOnly(messages, watching)}</p>}
      {/* no edit can be made any more: signed out, no access or deleted (#3075), or none may be made (#1349). What was typed stays, to copy it */}
      {lookOnly ? (
        <ReadingSections doc={doc} node={node} messages={messages} />
      ) : (
      <fieldset className="panel-fields" disabled={closed}>
      <DetailsSection node={node} messages={messages} onSave={(newName, description) => {
        const op = renameOp(node, newName, description);
        const made = !store.tooLarge(op);
        send(op);
        // a rename that is too large is not made, and the node stays selected under its old name (#3670)
        if (made && newName !== node.name) {
          onRenamed?.(newName);
        }
      }} />
      {inHierarchy(node) && <FolderSection doc={doc} node={node} messages={messages} onApply={send} />}
      <ColourSection node={node} messages={messages} onApply={(color) => send({ action: 'set_node_color', args: { name: node.name, color } })} />
      {node.type !== 'utility' && node.type !== 'continuous' && <StatesSection doc={doc} node={node} messages={messages} closed={closed} onApply={send} onNotice={onNotice} />}
      {(node.type === 'chance' || node.type === 'decision') && (
        <EvidenceSection finding={doc.evidence[node.name] ?? null} node={node} messages={messages} onSoftEvidence={onSoftEvidence} onConditional={onConditional} onClear={() => send({ action: 'clear_evidence', args: { nodes: [node.name] } })} />
      )}
      {node.type === 'chance' && <ExplanationSection doc={doc} node={node} messages={messages} onApply={send} />}
      </fieldset>
      )}
      {node.type === 'continuous' ? (
        <DistributionSection node={node} messages={messages} />
      ) : (
      <section>
        <h2>{node.type === 'utility' ? messages.utilityTableHeading : messages.tableHeading}</h2>
        {node.type === 'decision' ? (
          <p>{messages.decisionNoTable}</p>
        ) : !node.table ? (
          <p role="status">{messages.tableLoading}</p>
        ) : node.type === 'utility' ? (
          <fieldset className="panel-fields" disabled={closed && !lookOnly}>
            <UtilityTableSection lookOnly={lookOnly} node={node} table={node.table} messages={messages} onApply={(draft) => send(setUtilityOp(node.name, draft))} />
          </fieldset>
        ) : (
          <TableSection lookOnly={lookOnly} node={node} table={node.table} messages={messages} closed={closed} viewOnly={viewOnly} onApply={(draft) => send(setCptOp(node.name, draft))} />
        )}
      </section>
      )}
    </aside>
  );
}

/**
 * A continuous node's distribution, read-only (#1207): one block per combination of discrete
 * parents, with its mean, variance and a multiplier per continuous parent. Nothing here sends an
 * op; the service refuses edits to a continuous node (#1208).
 */
function DistributionSection({ node, messages }: { node: NetworkNode; messages: Messages }) {
  const distribution: ContinuousDistribution | undefined = node.distribution;
  return (
    <section aria-label={messages.distributionHeading}>
      <h2>{messages.distributionHeading}</h2>
      <p role="note">{messages.distributionReadOnly}</p>
      {distribution && (
        <>
          <p className="distribution-formula">{messages.distributionFormula(distribution.continuousParents)}</p>
          <dl className="distribution">
            {distribution.functions.map((f, i) => {
              const given = Object.entries(f.given).map(([parent, state]) => `${parent} = ${state}`).join(', ');
              return (
                <div key={i} className="distribution-function" data-testid="distribution-function">
                  <dt>{given === '' ? messages.distributionNoParents : messages.distributionGiven(given)}</dt>
                  <dd>
                    {messages.distributionMean}: <span className="distribution-mean">{f.mean}</span>; {messages.distributionVariance}: <span className="distribution-variance">{f.variance}</span>
                    {distribution.continuousParents.map((parent, c) => (
                      <span key={parent}>; {messages.distributionConstant(parent)}: <span className="distribution-constant">{f.constants[c]}</span></span>
                    ))}
                  </dd>
                </div>
              );
            })}
          </dl>
        </>
      )}
    </section>
  );
}

/** The node's finding in words, with the soft evidence dialog and Clear (#906). */
function EvidenceSection({ lookOnly = false, finding, node, messages, onSoftEvidence, onConditional, onClear }: { lookOnly?: boolean; finding: Finding | null; node: NetworkNode; messages: Messages; onSoftEvidence?: (n: string) => void; onConditional?: (n: string) => void; onClear: () => void }) {
  const text =
    finding === null
      ? messages.findingNone
      : typeof finding === 'string'
        ? messages.findingObserved(finding)
        : 'not' in finding
          ? messages.findingRuledOut(finding.not)
          : 'conditional' in finding
            ? messages.findingConditional(Object.keys(finding.conditional[0]?.given ?? {}).join(', '))
          : 'soft' in finding
            ? messages.findingJeffrey(likelihoodText(finding) ?? '')
            : messages.findingSoft(likelihoodText(finding) ?? '');
  return (
    <section>
      <h2>{messages.evidenceHeading}</h2>
      <p className="panel-finding">{text}</p>
      {!lookOnly && (
        <div className="panel-row">
          <button type="button" className="ub-button" disabled={!onSoftEvidence} onClick={() => onSoftEvidence?.(node.name)}>
            <Icon name="gauge" size={14} />
            {messages.softEvidenceOpen}
          </button>
          <button type="button" className="ub-button" disabled={!onConditional} onClick={() => onConditional?.(node.name)}>
            {messages.conditionalOpen}
          </button>
          <button type="button" className="ub-button" disabled={finding === null || !onSoftEvidence} onClick={onClear}>
            {messages.clearNodeEvidence}
          </button>
        </div>
      )}
    </section>
  );
}

/**
 * The node for somebody who only looks, as a homework's teacher does (#3892): its description, folder, states, evidence
 * and explanation as text. The head has the name and the canvas the colour.
 */
function ReadingSections({ doc, node, messages }: { doc: NetworkDoc; node: NetworkNode; messages: Messages }) {
  const description = descriptionOf(node);
  const folder = (folderOf(doc.hierarchy, node.name) ?? []).join(' / ');
  return (
    <>
      {((description !== '' && description !== node.name) || folder !== '') && (
        <section>
          <dl className="panel-reading">
            {description !== '' && description !== node.name && (
              <>
                <dt>{messages.descriptionLabel}</dt>
                <dd>{description}</dd>
              </>
            )}
            {folder !== '' && (
              <>
                <dt>{messages.folderLabel}</dt>
                <dd>{folder}</dd>
              </>
            )}
          </dl>
        </section>
      )}
      {node.type !== 'utility' && node.type !== 'continuous' && (
        <section>
          <h2>{node.type === 'decision' ? messages.optionsHeading : messages.statesHeading}</h2>
          <ol className="panel-states">
            {node.states.map((state) => (
              <li key={state}>{state}</li>
            ))}
          </ol>
        </section>
      )}
      {(node.type === 'chance' || node.type === 'decision') && (
        <EvidenceSection lookOnly finding={doc.evidence[node.name] ?? null} node={node} messages={messages} onClear={() => {}} />
      )}
      {node.explanation && (
        <section>
          <h2>{messages.explanationHeading}</h2>
          <p className="panel-typed">{node.explanation.description}</p>
          <ul className="explanation-phrases">
            {node.explanation.phrases.map((phrase) => (
              <li key={phrase.node} className="panel-typed">
                {phrase.node} ({messages.evidenceTypeName(phrase.type)}): {phrase.phrase}
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}

/** The folder of the hierarchy the node is in (#969): pick one, or type a new path such as "Patient / Body". */
function FolderSection({ doc, node, messages, onApply }: { doc: NetworkDoc; node: NetworkNode; messages: Messages; onApply: (op: { action: string; args: Record<string, unknown> }) => void }) {
  const current = (folderOf(doc.hierarchy, node.name) ?? []).join(' / ');
  const [text, setText] = useState(current);
  useEffect(() => setText(current), [current]);
  const path = parsePath(text);
  const taken = new Set(doc.nodes.flatMap((n) => [n.name, n.description ?? n.name]));
  const bad = path.find((part) => taken.has(part) || part.length > 64) ?? null;
  const dirty = path.join(' / ') !== current;
  const listId = `folders-${node.name}`;
  return (
    <section>
      <form
        className="panel-details"
        onSubmit={(event) => {
          event.preventDefault();
          if (dirty && bad === null) {
            onApply({ action: 'set_hierarchy', args: { hierarchy: moveTo(doc.hierarchy, node.name, path) } });
          }
        }}
      >
        <label>
          {messages.folderLabel}
          <input list={listId} value={text} placeholder={messages.folderTopLevel} onChange={(e) => setText(e.target.value)} aria-invalid={bad !== null} />
          <datalist id={listId}>
            {folderPaths(doc.hierarchy).map((p) => (
              <option key={p.join('/')} value={p.join(' / ')} />
            ))}
          </datalist>
        </label>
        <div className="panel-row">
          <button type="submit" disabled={!dirty || bad !== null}>
            {messages.folderMove}
          </button>
        </div>
      </form>
      {bad !== null && <p className="panel-problem">{messages.folderTaken(bad)}</p>}
    </section>
  );
}

/** Explanation node, text and phrases (#970), as the desktop's explanation properties. */
function ExplanationSection({ doc, node, messages, onApply }: { doc: NetworkDoc; node: NetworkNode; messages: Messages; onApply: (op: { action: string; args: Record<string, unknown> }) => void }) {
  const [draft, setDraft] = useState<ExplanationDraft>(() => explanationDraft(node));
  // a change on the service (by anyone) shows at once
  const current = JSON.stringify(explanationDraft(node));
  useEffect(() => setDraft(JSON.parse(current) as ExplanationDraft), [current]);
  const choices = evidenceNodes(doc, node);
  const duplicate = duplicatePhrase(draft);
  const dirty = !sameExplanation(node, draft);
  const setPhrase = (i: number, change: Partial<ExplanationPhrase>) => setDraft({ ...draft, phrases: draft.phrases.map((p, j) => (j === i ? { ...p, ...change } : p)) });
  return (
    <section>
      <h2>{messages.explanationHeading}</h2>
      <form
        className="panel-details"
        onSubmit={(event) => {
          event.preventDefault();
          if (dirty && duplicate === null) {
            onApply(explanationOp(node, draft));
          }
        }}
      >
        <label className="panel-check">
          <input type="checkbox" checked={draft.explanation} onChange={(e) => setDraft({ ...draft, explanation: e.target.checked })} />
          {messages.explanationToggle}
        </label>
        {draft.explanation && (
          <>
            <label>
              {messages.explanationText}
              <textarea rows={3} value={draft.description} onChange={(e) => setDraft({ ...draft, description: e.target.value })} />
            </label>
            <h3>{messages.explanationPhrases}</h3>
            {draft.phrases.length === 0 && <p className="panel-note">{messages.explanationNoPhrases}</p>}
            <ol className="explanation-phrases">
              {draft.phrases.map((phrase, i) => (
                <li key={i}>
                  <div className="panel-row">
                    <select aria-label={messages.explanationEvidenceNode} value={phrase.node} onChange={(e) => setPhrase(i, { node: e.target.value })}>
                      {(choices.includes(phrase.node) ? choices : [phrase.node, ...choices]).map((n) => (
                        <option key={n} value={n}>
                          {n}
                        </option>
                      ))}
                    </select>
                    <select aria-label={messages.explanationType} value={phrase.type} onChange={(e) => setPhrase(i, { type: e.target.value as EvidenceType })}>
                      {EVIDENCE_TYPES.map((t) => (
                        <option key={t} value={t}>
                          {messages.evidenceTypeName(t)}
                        </option>
                      ))}
                    </select>
                    <Tip label={messages.explanationRemovePhrase(phrase.node)}>
                      <button type="button" className="chip-remove" aria-label={messages.explanationRemovePhrase(phrase.node)} onClick={() => setDraft({ ...draft, phrases: draft.phrases.filter((_, j) => j !== i) })}>
                        ×
                      </button>
                    </Tip>
                  </div>
                  <textarea rows={2} aria-label={messages.explanationPhraseText(phrase.node)} value={phrase.phrase} onChange={(e) => setPhrase(i, { phrase: e.target.value })} />
                </li>
              ))}
            </ol>
            <div className="panel-row">
              <button type="button" className="ub-button" disabled={nextEvidenceNode(doc, node, draft) === null} onClick={() => setDraft(addPhrase(doc, node, draft))}>
                {messages.explanationAddPhrase}
              </button>
            </div>
          </>
        )}
        <div className="panel-row">
          <button type="submit" disabled={!dirty || duplicate !== null}>
            {messages.explanationSave}
          </button>
        </div>
      </form>
      {duplicate !== null && <p className="panel-problem">{messages.explanationDuplicate(duplicate)}</p>}
    </section>
  );
}

function DetailsSection({ node, messages, onSave }: { node: NetworkNode; messages: Messages; onSave: (name: string, description: string) => void }) {
  const [name, setName] = useState(node.name);
  const [description, setDescription] = useState(descriptionOf(node));
  // a description changed on the service (by anyone) shows at once
  const current = descriptionOf(node);
  useEffect(() => setDescription(current), [current]);
  const ok = validName(name);
  const dirty = name !== node.name || description !== current;
  return (
    <section>
      <form
        className="panel-details"
        onSubmit={(event) => {
          event.preventDefault();
          if (ok && dirty) {
            onSave(name, description);
          }
        }}
      >
        <label>
          {messages.nameLabel}
          <input value={name} onChange={(e) => setName(e.target.value)} aria-invalid={!ok} disabled={node.readOnly} />
        </label>
        <label>
          {messages.descriptionLabel}
          <textarea rows={2} value={description} placeholder={node.name} onChange={(e) => setDescription(e.target.value)} disabled={node.readOnly} />
        </label>
        <div className="panel-row">
          <button type="submit" disabled={!ok || !dirty || node.readOnly}>
            {messages.saveDetails}
          </button>
        </div>
      </form>
      {!ok && <p className="panel-problem">{messages.invalidName}</p>}
    </section>
  );
}

/** The desktop's colour for each node type, shown in the picker while a node has no colour of its own. */
const DESKTOP_COLOURS: Record<string, string> = { chance: '#ffff00', decision: '#ffc800', utility: '#00ffff' };

/** The node's colour (#964): a picker with Apply, and Default to go back to the type's colour. */
function ColourSection({ node, messages, onApply }: { node: NetworkNode; messages: Messages; onApply: (color: string | null) => void }) {
  const current = node.color ?? DESKTOP_COLOURS[node.type] ?? '#ffffff';
  const [draft, setDraft] = useState(current);
  // a colour changed on the service (by anyone, or by undo) shows at once
  useEffect(() => setDraft(current), [current]);
  return (
    <section>
      <h2>{messages.colourHeading}</h2>
      <div className="panel-row">
        <input type="color" aria-label={messages.colourLabel} value={draft} onChange={(e) => setDraft(e.target.value)} />
        <button type="button" className="ub-button" disabled={draft.toLowerCase() === current} onClick={() => onApply(draft.toLowerCase())}>
          {messages.colourApply}
        </button>
        <button type="button" className="ub-button" disabled={node.color === undefined} onClick={() => onApply(null)}>
          {messages.colourDefault}
        </button>
      </div>
    </section>
  );
}

function problemText(messages: Messages, problem: StatesProblem): string {
  switch (problem) {
    case 'tooFew':
      return messages.statesTooFew;
    case 'empty':
      return messages.statesEmpty;
    case 'invalid':
      return messages.statesInvalid;
    case 'duplicate':
      return messages.statesDuplicate;
  }
}

function StatesSection({ doc, node, messages, onApply, onNotice, closed }: { doc: NetworkDoc; node: NetworkNode; messages: Messages; closed: boolean; onApply: (op: { action: string; args: Record<string, unknown> }) => void; onNotice?: (text: string) => void }) {
  const [draft, setDraft] = useState<DraftState[]>(() => draftStatesOf(node.states));
  const [dragged, setDragged] = useState<number | null>(null);
  // the states changed on the service (by anyone): start again from them. Keyed by content,
  // since every op hands out new objects even where nothing changed.
  const statesKey = JSON.stringify(node.states);
  useEffect(() => setDraft(draftStatesOf(JSON.parse(statesKey) as string[])), [statesKey]);
  const names = draft.map((s) => s.name);
  const problem = statesProblem(names);
  const same = draft.length === node.states.length && draft.every((s, i) => s.from === i && s.name === node.states[i]);
  const op = problem === null && !same ? statesOps(doc, node, draft) : null;
  // the service refuses new states for a parent of a continuous node: say so, and keep what was typed (#3742)
  const fixedBy = continuousChild(doc, node.name);
  const canApply = fixedBy === null ? op !== null : problem === null && !same;
  const apply = () => {
    if (fixedBy !== null) {
      onNotice?.(messages.statesContinuousChild(node.name, fixedBy));
    } else if (op) {
      onApply(op);
    }
  };
  const reorder = fixedBy === null && isReorder(draft, node.states.length);
  const fresh = () => {
    for (let i = draft.length + 1; ; i++) {
      const candidate = `${messages.newStateBase}${i}`;
      if (!names.includes(candidate)) {
        return candidate;
      }
    }
  };
  const move = (from: number, to: number) => setDraft((d) => moveState(d, from, to));
  return (
    <section>
      <h2>{node.type === 'decision' ? messages.optionsHeading : messages.statesHeading}</h2>
      <ol className="state-chips">
        {draft.map((state, i) => (
          <li
            key={i}
            className={dragged === i ? 'state-chip dragging' : 'state-chip'}
            draggable={!closed}
            onDragStart={(e) => {
              setDragged(i);
              e.dataTransfer?.setData('text/plain', String(i));
            }}
            onDragOver={(e) => e.preventDefault()}
            onDrop={(e) => {
              e.preventDefault();
              if (dragged !== null) {
                move(dragged, i);
              }
              setDragged(null);
            }}
            onDragEnd={() => setDragged(null)}
          >
            <span className="chip-grip" aria-hidden="true">⠿</span>
            <input
              aria-label={messages.stateLabel(i + 1)}
              aria-description={messages.stateMoveHint}
              value={state.name}
              size={Math.max(3, state.name.length)}
              onChange={(e) => setDraft(draft.map((s, j) => (j === i ? { ...s, name: e.target.value } : s)))}
              onKeyDown={(e) => {
                if (e.altKey && (e.key === 'ArrowLeft' || e.key === 'ArrowUp')) {
                  e.preventDefault();
                  move(i, i - 1);
                } else if (e.altKey && (e.key === 'ArrowRight' || e.key === 'ArrowDown')) {
                  e.preventDefault();
                  move(i, i + 1);
                }
              }}
            />
            <Tip label={messages.removeState(state.name)}>
              <button type="button" className="chip-remove" aria-label={messages.removeState(state.name)} disabled={draft.length <= 2} onClick={() => setDraft(draft.filter((_, j) => j !== i))}>
                ×
              </button>
            </Tip>
          </li>
        ))}
      </ol>
      <div className="panel-row">
        <button type="button" onClick={() => setDraft([...draft, { name: fresh(), from: null }])}>
          {messages.addState}
        </button>
        <button type="button" disabled={!canApply} onClick={apply}>
          {messages.applyStates}
        </button>
        <button type="button" disabled={same} onClick={() => setDraft(draftStatesOf(node.states))}>
          {messages.revert}
        </button>
      </div>
      {problem && <p className="panel-problem">{problemText(messages, problem)}</p>}
      {problem === null && reorder && op === null && <p className="panel-note">{messages.reorderNeedsTables}</p>}
      {problem === null && reorder && op !== null && <p className="panel-note">{messages.reorderKeepsTables}</p>}
      {draft.length !== node.states.length && problem === null && <p className="panel-note">{messages.statesResetTable}</p>}
    </section>
  );
}

const features = tableFeatures({});
const column = createColumnHelper<typeof features, DraftRow>();

function TableSection({ lookOnly, node, table, messages, closed, viewOnly, onApply }: { lookOnly: boolean; node: NetworkNode; table: NodeTable; messages: Messages; closed: boolean; viewOnly: boolean; onApply: (draft: DraftRow[]) => void }) {
  const [draft, setDraft] = useState(() => draftOf(table));
  // a different table from the service (this client's or another's) replaces the draft; keyed
  // by content, so an unrelated op (which hands out new objects) keeps what is being typed
  const tableKey = JSON.stringify(table);
  useEffect(() => setDraft(draftOf(JSON.parse(tableKey) as NodeTable)), [tableKey]);

  const columns = useMemo(
    () =>
      column.columns([
        ...node.parents.map((parent) => column.display({ id: `parent:${parent}`, header: parent, cell: (c) => c.row.original.given[parent] })),
        ...node.states.map((state, j) =>
          column.display({
            id: `state:${j}`,
            header: state,
            cell: (c) => lookOnly ? c.row.original.cells[j] : (
              <input
                className="cpt-cell"
                inputMode="decimal"
                aria-label={messages.cellLabel(state, c.row.index + 1)}
                value={c.row.original.cells[j]}
                onChange={(e) => setDraft((d) => setCell(d, c.row.index, j, e.target.value))}
              />
            ),
          }),
        ),
        column.display({
          id: 'sum',
          header: messages.sumHeading,
          cell: (c) => {
            const sum = rowSum(c.row.original);
            return <span className={rowOk(c.row.original) ? 'cpt-sum ok' : 'cpt-sum bad'}>{sum === null ? '–' : sum.toFixed(4)}</span>;
          },
        }),
        ...(lookOnly ? [] : [column.display({
          id: 'normalize',
          header: '',
          cell: (c) => (
            <button type="button" aria-label={messages.normalizeRow(c.row.index + 1)} onClick={() => setDraft((d) => d.map((r, i) => (i === c.row.index ? normalizeRow(r) : r)))}>
              {messages.normalize}
            </button>
          ),
        })]),
      ]),
    // by content, for the same reason as above
    [JSON.stringify(node.parents), JSON.stringify(node.states), messages, lookOnly],
  );

  const grid = useTable<typeof features, DraftRow>({ features, columns, data: draft });
  const [layout, setLayout] = useState<CptLayout>(loadLayout);
  const allOk = draft.every(rowOk);
  const dirty = changed(draft, table);
  const choose = (next: CptLayout) => {
    setLayout(next);
    saveLayout(next);
  };

  return (
    <>
      {table.defaultTable && <p className="panel-note">{messages.tableDefault}</p>}
      {/* how this browser shows the table, not an edit: also for somebody who may only view the network (#1349) */}
      <fieldset className="panel-fields" disabled={closed && !viewOnly}>
      <div className="panel-row table-tools">
        <div className="segmented" role="group" aria-label={messages.tableLayout}>
          <button type="button" aria-pressed={layout === 'desktop'} onClick={() => choose('desktop')}>
            {messages.layoutStatesAsRows}
          </button>
          <button type="button" aria-pressed={layout === 'rows'} onClick={() => choose('rows')}>
            {messages.layoutStatesAsColumns}
          </button>
        </div>
      </div>
      </fieldset>
      <fieldset className="panel-fields" disabled={closed && !lookOnly}>
      {!lookOnly && (
      <div className="panel-row table-tools" role="group" aria-label={messages.tableFunctions}>
        <button type="button" title={messages.uniformHint} onClick={() => setDraft(uniformTable)}>
          {messages.uniform}
        </button>
        <button type="button" title={messages.normalizeTableHint} onClick={() => setDraft(normalizeTable)}>
          {messages.normalizeTable}
        </button>
        <button type="button" title={messages.fillZerosHint} onClick={() => setDraft(fillZerosTable)}>
          {messages.fillZeros}
        </button>
      </div>
      )}
      {/* without fields, a wide table scrolls with the keyboard only if its area takes the focus */}
      <div className="cpt-scroll" {...(lookOnly ? { tabIndex: 0, role: 'region', 'aria-label': messages.tableHeading } : {})}>
        {layout === 'desktop' ? (
          <DesktopTable lookOnly={lookOnly} node={node} draft={draft} messages={messages} setDraft={setDraft} />
        ) : (
          <table className="cpt">
            <thead>
              {grid.getHeaderGroups().map((group) => (
                <tr key={group.id}>
                  {group.headers.map((header) => (
                    <th key={header.id}>
                      <grid.FlexRender header={header} />
                    </th>
                  ))}
                </tr>
              ))}
            </thead>
            <tbody>
              {grid.getRowModel().rows.map((row) => (
                <tr key={row.id} className={rowOk(row.original) ? undefined : 'bad'}>
                  {row.getAllCells().map((cell) => (
                    <td key={cell.id}>
                      <grid.FlexRender cell={cell} />
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
      {!lookOnly && (
      <div className="panel-row">
        <button type="button" disabled={!allOk || !dirty} onClick={() => onApply(draft)}>
          {messages.applyTable}
        </button>
        <button type="button" disabled={!dirty} onClick={() => setDraft(draftOf(table))}>
          {messages.resetTable}
        </button>
      </div>
      )}
      {!allOk && <p className="panel-problem">{layout === 'desktop' ? messages.columnsMustSumToOne : messages.rowsMustSumToOne}</p>}
      </fieldset>
    </>
  );
}

/**
 * A utility node's table (#908): one row per combination of its parents' states, one utility
 * each, any finite number; no sums and no normalising.
 */
function UtilityTableSection({ lookOnly, node, table, messages, onApply }: { lookOnly: boolean; node: NetworkNode; table: NodeTable; messages: Messages; onApply: (draft: DraftRow[]) => void }) {
  const [draft, setDraft] = useState(() => draftOf(table));
  const tableKey = JSON.stringify(table);
  useEffect(() => setDraft(draftOf(JSON.parse(tableKey) as NodeTable)), [tableKey]);
  const allOk = draft.every((r) => utilityValue(r) !== null);
  const dirty = utilityChanged(draft, table);
  return (
    <>
      {table.defaultTable && <p className="panel-note">{lookOnly ? messages.utilityDefaultRead : messages.utilityDefault}</p>}
      <div className="cpt-scroll" {...(lookOnly ? { tabIndex: 0, role: 'region', 'aria-label': messages.utilityTableHeading } : {})}>
        <table className="cpt cpt-utility">
          <thead>
            <tr>
              {node.parents.map((parent) => (
                <th key={parent} scope="col">
                  {parent}
                </th>
              ))}
              <th scope="col">{messages.utilityHeading}</th>
            </tr>
          </thead>
          <tbody>
            {draft.map((row, i) => (
              <tr key={i} className={utilityValue(row) === null ? 'bad' : undefined}>
                {node.parents.map((parent) => (
                  <td key={parent}>{row.given[parent]}</td>
                ))}
                <td>
                  {lookOnly ? row.cells[0] : (
                    <input
                      className="cpt-cell"
                      inputMode="decimal"
                      aria-label={messages.utilityCellLabel(i + 1)}
                      value={row.cells[0]}
                      onChange={(e) => setDraft((d) => d.map((r, k) => (k === i ? { ...r, cells: [e.target.value], exact: [null] } : r)))}
                    />
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {!lookOnly && (
        <div className="panel-row">
          <button type="button" disabled={!allOk || !dirty} onClick={() => onApply(draft)}>
            {messages.applyTable}
          </button>
          <button type="button" disabled={!dirty} onClick={() => setDraft(draftOf(table))}>
            {messages.resetTable}
          </button>
        </div>
      )}
      {!allOk && <p className="panel-problem">{messages.utilityMustBeNumber}</p>}
    </>
  );
}

/**
 * The table as the desktop shows it: one header row per parent (neighbouring cells with the same
 * states merged), then one row per state with a column per parent combination, then the sums.
 */
function DesktopTable({ lookOnly, node, draft, messages, setDraft }: { lookOnly: boolean; node: NetworkNode; draft: DraftRow[]; messages: Messages; setDraft: (update: (d: DraftRow[]) => DraftRow[]) => void }) {
  const headers = parentHeaders(node.parents, draft);
  return (
    <table className="cpt cpt-desktop">
      <thead>
        {headers.map((h) => (
          <tr key={h.parent}>
            <th scope="row">{h.parent}</th>
            {h.cells.map((c, i) => (
              <th key={i} scope="col" colSpan={c.span}>
                {c.state}
              </th>
            ))}
          </tr>
        ))}
        {headers.length === 0 && (
          <tr>
            <th scope="row">{node.name}</th>
            <th scope="col">{messages.probabilityHeading}</th>
          </tr>
        )}
      </thead>
      <tbody>
        {node.states.map((state, j) => (
          <tr key={j}>
            <th scope="row">{state}</th>
            {draft.map((row, i) => (
              <td key={i} className={rowOk(row) ? undefined : 'bad'}>
                {lookOnly ? row.cells[j] : (
                  <input
                    className="cpt-cell"
                    inputMode="decimal"
                    aria-label={messages.cellGivenLabel(state, node.parents.map((p) => `${p} = ${row.given[p]}`).join(', '))}
                    value={row.cells[j]}
                    onChange={(e) => setDraft((d) => setCell(d, i, j, e.target.value))}
                  />
                )}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
      <tfoot>
        <tr>
          <th scope="row">{messages.sumHeading}</th>
          {draft.map((row, i) => {
            const sum = rowSum(row);
            return (
              <td key={i} className={rowOk(row) ? 'cpt-sum ok' : 'cpt-sum bad'}>
                {sum === null ? '–' : sum.toFixed(4)}
              </td>
            );
          })}
        </tr>
      </tfoot>
    </table>
  );
}
