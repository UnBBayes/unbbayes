package unbbayes.prs.mebn.kb.extension.triplestore;

import java.text.MessageFormat;

import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.builtInRV.BuiltInRVForAll;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.kb.ExplainedProblem;
import unbbayes.prs.mebn.kb.extension.ontology.protege.ConditionNotAnsweredException;

/** A condition that {@link ConditionQuery} has no query for, with the part of it that a triplestore can't ask (#5024). */
class UncheckableConditionException extends ConditionNotAnsweredException implements ExplainedProblem {

	private static final long serialVersionUID = 1L;

	private final ContextNode context;

	/** the key of the operator that can't be asked, or null */
	private final String operator;

	UncheckableConditionException(ContextNode context, NodeFormulaTree tree) {
		super(Reason.NOT_SUPPORTED, context, null, null);
		this.context = context;
		Object found = tree == null ? null : tree.getNodeVariable();
		operator = found instanceof BuiltInRVImplies ? "OperatorImplies"
				: found instanceof BuiltInRVIff ? "OperatorIff"
				: found instanceof BuiltInRVForAll ? "OperatorForAll"
				: found instanceof BuiltInRVExists ? "OperatorExists"
				: found instanceof BuiltInRVNot ? "OperatorNot" : null;
	}

	@Override
	public String getHeadline() {
		return MessageFormat.format(TriplestoreWords.get("UncheckableHeadline"),
				context.getMFrag() == null ? context.getName() : context.getMFrag().getName());
	}

	@Override
	public String getExplanation() {
		return operator == null ? TriplestoreWords.get("NoWayToAsk")
				: MessageFormat.format(TriplestoreWords.get("NoWayToAskFor"), TriplestoreWords.get(operator));
	}

	@Override
	public ContextNode getCondition() {
		return context;
	}

	@Override
	public String getHelp() {
		String can = TriplestoreWords.get("TriplestoreCanCheck");
		return "OperatorImplies".equals(operator) ? TriplestoreWords.get("ImpliesHelp") + " " + can : can;
	}
}
