package unbbayes.io.mebn.owlapi;

import java.text.MessageFormat;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.util.ResourceController;

/** A formula can name a node that was deleted, and PR-OWL 2 has no way to write that (issue #3242). */
public final class FormulaCheck {

	private FormulaCheck() {
	}

	/** @throws IOMebnException if a formula names a deleted node; it says which context node of which MFrag to repair */
	public static void check(MultiEntityBayesianNetwork mebn) throws IOMebnException {
		Set<ResidentNode> inModel = new HashSet<ResidentNode>();
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			inModel.addAll(mFrag.getResidentNodeList());
		}
		for (MFrag mFrag : mebn.getDomainMFragList()) {
			for (ContextNode contextNode : mFrag.getContextNodeList()) {
				ResidentNode deleted = findDeleted(contextNode.getFormulaTree(), inModel);
				if (deleted != null) {
					throw new IOMebnException(MessageFormat.format(text(), mFrag.getName(), contextNode.getName(), deleted.getName()));
				}
			}
		}
	}

	private static String text() {
		return ResourceController.newInstance().getBundle(unbbayes.gui.mebn.ontology.protege.resources.Resources.class.getName(),
				Locale.getDefault(), FormulaCheck.class.getClassLoader()).getString("DeletedNodeInFormula");
	}

	private static ResidentNode findDeleted(NodeFormulaTree formula, Set<ResidentNode> inModel) {
		if (formula == null) {
			return null;
		}
		if (formula.getNodeVariable() instanceof ResidentNodePointer) {
			ResidentNode node = ((ResidentNodePointer) formula.getNodeVariable()).getResidentNode();
			if (!inModel.contains(node)) {
				return node;
			}
		}
		for (NodeFormulaTree child : formula.getChildren()) {
			ResidentNode deleted = findDeleted(child, inModel);
			if (deleted != null) {
				return deleted;
			}
		}
		return null;
	}
}
