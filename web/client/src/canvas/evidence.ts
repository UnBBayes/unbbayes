// What a node needs to turn a click on a state into evidence (issue #798). Given through
// context rather than node data, so the nodes React Flow keeps stay plain data.

import { createContext } from 'react';

import type { Explain } from '../account/ViewOnly';
import type { Messages } from '../i18n';
import type { Bar } from './graph';

export interface EvidenceHandler {
  /**
   * Clicks on a state: observe it, or clear the node if it is already observed. With
   * {@code ruleOut} (Alt-click) rule the state out, or clear it if it is already ruled out.
   */
  onState: (node: string, state: string, ruleOut?: boolean) => void;
  /** Opens the soft evidence dialog for a node (#906). */
  onSoft?: (node: string) => void;
  /** Set for somebody who may only view the network: a click on a state says so, beside it (#1349). */
  explain?: Explain;
  /** False while the editor cannot send edits (disconnected). */
  enabled: boolean;
  messages: Pick<Messages, 'observe' | 'clearFinding' | 'ruledOut' | 'ruleOutHint' | 'softEvidence' | 'softEvidenceFor' | 'updating' | 'expectedUtilityOf' | 'bestOption' | 'notChosenOption' | 'impossibleOption' | 'impossibleOptionOf'>;
}

export const EvidenceContext = createContext<EvidenceHandler | null>(null);

/** What an option without an expected utility shows instead, and why; null for one that has it (#3490, #3521). */
export function noUtility(bar: Bar, node: string, messages: EvidenceHandler['messages']): { text: string; why: string } | null {
  if (bar.chosen !== undefined) {
    return { text: '–', why: messages.notChosenOption(node, bar.chosen) };
  }
  return bar.impossible ? { text: messages.impossibleOption, why: messages.impossibleOptionOf(node, bar.state) } : null;
}
