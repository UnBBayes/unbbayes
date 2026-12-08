// The panel for the selected node (issue #797, phase 2 slice 5 of #764): its name, its states
// and its probability table. Changes are drafts until applied; applying sends one op through
// NetworkStore.edit, so it shows at once and rolls back if the service refuses it.

import { createColumnHelper, tableFeatures, useTable } from '@tanstack/react-table';
import { useEffect, useMemo, useState } from 'react';

import type { Messages } from '../i18n';
import type { NetworkStore } from '../protocol/store';
import type { NetworkNode, NodeTable } from '../protocol/types';
import { useNetwork } from '../canvas/useNetwork';
import {
  changed,
  draftOf,
  normalizeRow,
  renameOp,
  rowOk,
  rowSum,
  setCell,
  setCptOp,
  setStatesOp,
  statesProblem,
  validName,
  type DraftRow,
  type StatesProblem,
} from './nodeEdit';

export interface NodePanelProps {
  store: NetworkStore;
  messages: Messages;
  node: string;
  /** Called after a rename is sent, so the canvas can keep the node selected. */
  onRenamed?: (newName: string) => void;
}

export function NodePanel({ store, messages, node: name, onRenamed }: NodePanelProps) {
  const { doc } = useNetwork(store);
  const node = doc?.nodes.find((n) => n.name === name);
  if (!node) {
    return null;
  }
  // a new key per node, so drafts never leak from one node to another
  return <Panel key={node.name} store={store} messages={messages} node={node} onRenamed={onRenamed} />;
}

function Panel({ store, messages, node, onRenamed }: { store: NetworkStore; messages: Messages; node: NetworkNode; onRenamed?: (n: string) => void }) {
  const send = (op: { action: string; args: Record<string, unknown> }) => void store.edit(op.action, op.args);
  return (
    <aside className="node-panel" aria-label={messages.panelLabel(node.name)}>
      <NameSection node={node} messages={messages} onRename={(newName) => {
        send(renameOp(node, newName));
        onRenamed?.(newName);
      }} />
      <StatesSection node={node} messages={messages} onApply={(states) => send(setStatesOp(node, states))} />
      <section>
        <h2>{messages.tableHeading}</h2>
        {node.type !== 'chance' ? (
          <p>{messages.tableOnlyChance}</p>
        ) : node.table ? (
          <TableSection node={node} table={node.table} messages={messages} onApply={(draft) => send(setCptOp(node.name, draft))} />
        ) : (
          <p role="status">{messages.tableLoading}</p>
        )}
      </section>
    </aside>
  );
}

function NameSection({ node, messages, onRename }: { node: NetworkNode; messages: Messages; onRename: (name: string) => void }) {
  const [draft, setDraft] = useState(node.name);
  const ok = validName(draft);
  return (
    <section>
      <form
        className="panel-row"
        onSubmit={(event) => {
          event.preventDefault();
          if (ok && draft !== node.name) {
            onRename(draft);
          }
        }}
      >
        <label>
          {messages.nameLabel}
          <input value={draft} onChange={(e) => setDraft(e.target.value)} aria-invalid={!ok} />
        </label>
        <button type="submit" disabled={!ok || draft === node.name}>
          {messages.rename}
        </button>
      </form>
      {!ok && <p className="panel-problem">{messages.invalidName}</p>}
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

function StatesSection({ node, messages, onApply }: { node: NetworkNode; messages: Messages; onApply: (states: string[]) => void }) {
  const [draft, setDraft] = useState(node.states);
  // the states changed on the service (by anyone): start again from them. Keyed by content,
  // since every op hands out new objects even where nothing changed.
  const statesKey = JSON.stringify(node.states);
  useEffect(() => setDraft(JSON.parse(statesKey) as string[]), [statesKey]);
  const problem = statesProblem(draft);
  const same = draft.length === node.states.length && draft.every((s, i) => s === node.states[i]);
  const fresh = () => {
    for (let i = draft.length + 1; ; i++) {
      const candidate = `${messages.newStateBase}${i}`;
      if (!draft.includes(candidate)) {
        return candidate;
      }
    }
  };
  return (
    <section>
      <h2>{messages.statesHeading}</h2>
      <ol className="panel-states">
        {draft.map((state, i) => (
          <li key={i}>
            <input
              aria-label={messages.stateLabel(i + 1)}
              value={state}
              onChange={(e) => setDraft(draft.map((s, j) => (j === i ? e.target.value : s)))}
            />
            <button type="button" aria-label={messages.removeState(state)} disabled={draft.length <= 2} onClick={() => setDraft(draft.filter((_, j) => j !== i))}>
              ×
            </button>
          </li>
        ))}
      </ol>
      <div className="panel-row">
        <button type="button" onClick={() => setDraft([...draft, fresh()])}>
          {messages.addState}
        </button>
        <button type="button" disabled={problem !== null || same} onClick={() => onApply(draft)}>
          {messages.applyStates}
        </button>
      </div>
      {problem && <p className="panel-problem">{problemText(messages, problem)}</p>}
      {draft.length !== node.states.length && problem === null && <p className="panel-note">{messages.statesResetTable}</p>}
    </section>
  );
}

const features = tableFeatures({});
const column = createColumnHelper<typeof features, DraftRow>();

function TableSection({ node, table, messages, onApply }: { node: NetworkNode; table: NodeTable; messages: Messages; onApply: (draft: DraftRow[]) => void }) {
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
            cell: (c) => (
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
        column.display({
          id: 'normalize',
          header: '',
          cell: (c) => (
            <button type="button" aria-label={messages.normalizeRow(c.row.index + 1)} onClick={() => setDraft((d) => d.map((r, i) => (i === c.row.index ? normalizeRow(r) : r)))}>
              {messages.normalize}
            </button>
          ),
        }),
      ]),
    // by content, for the same reason as above
    [JSON.stringify(node.parents), JSON.stringify(node.states), messages],
  );

  const grid = useTable<typeof features, DraftRow>({ features, columns, data: draft });
  const allOk = draft.every(rowOk);
  const dirty = changed(draft, table);

  return (
    <>
      {table.defaultTable && <p className="panel-note">{messages.tableDefault}</p>}
      <div className="cpt-scroll">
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
      </div>
      <div className="panel-row">
        <button type="button" disabled={!allOk || !dirty} onClick={() => onApply(draft)}>
          {messages.applyTable}
        </button>
        <button type="button" disabled={!dirty} onClick={() => setDraft(draftOf(table))}>
          {messages.resetTable}
        </button>
      </div>
      {!allOk && <p className="panel-problem">{messages.rowsMustSumToOne}</p>}
    </>
  );
}
