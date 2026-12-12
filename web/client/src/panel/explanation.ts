// The explanation section's draft (#970): whether the node is an explanation node, its text and
// its phrases, and the set_explanation op that saves them.

import type { EvidenceType, ExplanationPhrase, NetworkDoc, NetworkNode } from '../protocol/types';

export interface ExplanationDraft {
  explanation: boolean;
  description: string;
  phrases: ExplanationPhrase[];
}

/** The draft that shows the node as it is. */
export function explanationDraft(node: NetworkNode): ExplanationDraft {
  return node.explanation
    ? { explanation: true, description: node.explanation.description, phrases: node.explanation.phrases.map((p) => ({ ...p })) }
    : { explanation: false, description: '', phrases: [] };
}

/** True if the draft says the same as the node. */
export function sameExplanation(node: NetworkNode, draft: ExplanationDraft): boolean {
  return JSON.stringify(explanationDraft(node)) === JSON.stringify(draft.explanation ? draft : { ...draft, description: '', phrases: [] });
}

/** The chance nodes other than {@code node} that a phrase can name, in network order. */
export function evidenceNodes(doc: NetworkDoc, node: NetworkNode): string[] {
  return doc.nodes.filter((n) => n.type === 'chance' && n.name !== node.name).map((n) => n.name);
}

/** The first evidence node no phrase names yet, or null if every one has a phrase. */
export function nextEvidenceNode(doc: NetworkDoc, node: NetworkNode, draft: ExplanationDraft): string | null {
  const used = new Set(draft.phrases.map((p) => p.node));
  return evidenceNodes(doc, node).find((n) => !used.has(n)) ?? null;
}

/** The draft with a new phrase for the next free evidence node; unchanged if there is none. */
export function addPhrase(doc: NetworkDoc, node: NetworkNode, draft: ExplanationDraft, type: EvidenceType = 'trigger'): ExplanationDraft {
  const next = nextEvidenceNode(doc, node, draft);
  return next === null ? draft : { ...draft, phrases: [...draft.phrases, { node: next, type, phrase: '' }] };
}

/** The node two phrases name, which the service refuses; null if there is none. */
export function duplicatePhrase(draft: ExplanationDraft): string | null {
  const seen = new Set<string>();
  for (const phrase of draft.phrases) {
    if (seen.has(phrase.node)) {
      return phrase.node;
    }
    seen.add(phrase.node);
  }
  return null;
}

/** The set_explanation op that saves the draft. */
export function explanationOp(node: NetworkNode, draft: ExplanationDraft): { action: string; args: Record<string, unknown> } {
  return draft.explanation
    ? { action: 'set_explanation', args: { name: node.name, explanation: true, description: draft.description, phrases: draft.phrases } }
    : { action: 'set_explanation', args: { name: node.name, explanation: false } };
}
