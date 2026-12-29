package unbbayes.io.mebn.prowl2.owlapi;

import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;
import unbbayes.util.ResourceController;

/**
 * The conditions of context nodes in a PR-OWL 2 file: a save that would lose a part of one stops, and a part that a file lacks
 * keeps its place (#3564). PR-OWL 2 files can't hold every condition yet; writing the others is #3566. The PR-OWL 2 plug-in
 * and its text mode have a copy each, because neither depends on the other. MEBN has NodeFormulaTree.isComplete() since 1.24.0,
 * but these plug-ins also run with older ones.
 */
public final class Conditions {

	static final String NOT_SAVED = "ConditionsNotSaved";
	static final String NOT_CHECKED = "ConditionsNotChecked";
	static final String OLD_FILE = "OldFileAsItWas";
	static final String REPAIR = "RepairConditions";
	static final String KEPT_BY_UBF = "ConditionsKeptByUbf";
	static final String LINE = "ConditionLine";
	static final String MORE = "MoreConditions";

	/** The name of a part that is missing. MEBN's own reader uses the same. */
	private static final String MISSING = "\u2026";

	/** A message names this many conditions, and then how many more there are. */
	private static final int LONGEST_LIST = 10;

	private Conditions() {
	}

	/**
	 * Compares each condition of a model with what the ontology made from that model gives when it is read. So whatever the
	 * writer or the reader can't do is found, without a list of cases.
	 *
	 * @param model   the model to save
	 * @param written the model read from that ontology
	 * @param file    where the model would go; the message speaks of the old file only if there is one
	 * @throws IOMebnException if any condition isn't the same; it names the context node and the MFrag of each
	 */
	static void checkKept(MultiEntityBayesianNetwork model, MultiEntityBayesianNetwork written, File file) throws IOMebnException {
		Map<String, String> contents = new HashMap<String, String>();
		for (MFrag mFrag : written.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				contents.put(key(context, mFrag), content(context.getFormulaTree()));
			}
		}
		List<String> lost = new ArrayList<String>();
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				String content = content(context.getFormulaTree());
				// a context node without any condition has nothing to lose
				if (!content.isEmpty() && !content.equals(contents.get(key(context, mFrag)))) {
					lost.add(MessageFormat.format(word(LINE), context.getName(), mFrag.getName(),
							shown(context.getFormulaTree())));
				}
			}
		}
		if (!lost.isEmpty()) {
			StringBuilder lines = new StringBuilder();
			for (String line : lost.subList(0, Math.min(lost.size(), LONGEST_LIST))) {
				lines.append('\n').append(line);
			}
			if (lost.size() > LONGEST_LIST) {
				lines.append('\n').append(MessageFormat.format(word(MORE), lost.size() - LONGEST_LIST));
			}
			throw new IOMebnException(MessageFormat.format(word(NOT_SAVED), lines) + "\n\n" + oldFile(file) + word(REPAIR)
					+ (isKeptByUbf(model) ? " " + word(KEPT_BY_UBF) : ""));
		}
	}

	/** @return what to say when the ontology made for a save can't be read again */
	static IOMebnException notChecked(RuntimeException e, File file) {
		Throwable cause = e;
		while (cause.getCause() != null) {
			cause = cause.getCause();
		}
		return new IOMebnException((MessageFormat.format(word(NOT_CHECKED), cause) + " " + oldFile(file)).trim(), e);
	}

	/** @return that the old file is as it was, and a space; nothing if there is no old file */
	private static String oldFile(File file) {
		return file != null && file.exists() ? word(OLD_FILE) + " " : "";
	}

	/**
	 * @return whether UnBBayes' own .ubf format keeps the conditions of this model. MEBN 1.24.0 and newer write them all; an older
	 *         one loses them too. That format doesn't know the nodes of other plug-ins, such as the decisions of MEDG: a model
	 *         with them would lose more than a condition
	 */
	private static boolean isKeptByUbf(MultiEntityBayesianNetwork model) {
		try {
			NodeFormulaTree.class.getMethod("isComplete"); // it came with that change (#3545)
		} catch (NoSuchMethodException e) {
			return false;
		}
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ResidentNode node : mFrag.getResidentNodeList()) {
				if (node instanceof IMEBNPluginNode) {
					return false;
				}
			}
			for (ContextNode context : mFrag.getContextNodeList()) {
				NodeFormulaTree formula = context.getFormulaTree();
				Object value = formula == null ? null : formula.getNodeVariable();
				if (value != null && formula.getTypeNode() == EnumType.OPERAND && !(value instanceof ResidentNodePointer)) {
					return false; // only a variable or a state isn't a condition, and that format refuses it too
				}
			}
		}
		return true;
	}

	/** @return whether any context node has a condition, or a part of one */
	static boolean isAny(MultiEntityBayesianNetwork model) {
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				if (!content(context.getFormulaTree()).isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	/** Adds a warning for each condition in which something is missing. */
	static void warnAboutMissingParts(MultiEntityBayesianNetwork model, ReadingWarnings warnings) {
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				if (!isComplete(context.getFormulaTree())) {
					warnings.add(ReadingWarnings.INCOMPLETE_CONDITION, context.getName(), mFrag.getName(),
							shown(context.getFormulaTree()));
				}
			}
		}
	}

	/**
	 * Puts the arguments of an operator in their places, by their numbers. Before, one that was missing gave its place to the next.
	 *
	 * @param arguments in the order of their numbers
	 * @return one for each operand, null where the file has none. Arguments that have no number of their own, as in files that
	 *         UnBBayes didn't write, fill the places that are left; those that are too many come last
	 */
	static List<Argument> inPlaces(BuiltInRV operator, List<Argument> arguments) {
		Argument[] places = new Argument[operator.getNumOperandos()];
		List<Argument> others = new ArrayList<Argument>();
		for (Argument argument : arguments) {
			int place = argument.getArgNumber() - 1;
			if (place >= 0 && place < places.length && places[place] == null) {
				places[place] = argument;
			} else {
				others.add(argument);
			}
		}
		List<Argument> all = new ArrayList<Argument>();
		for (Argument argument : places) {
			all.add(argument == null && !others.isEmpty() ? others.remove(0) : argument);
		}
		all.addAll(others);
		return all;
	}

	/** @return what stands for an operand that the file doesn't have: a list of variables for the first one of &#8704; and &#8707; */
	static NodeFormulaTree missing(NodeFormulaTree operator, int place) {
		return operator.getTypeNode() == EnumType.QUANTIFIER_OPERATOR && place == 0
				? new NodeFormulaTree("Var", EnumType.VARIABLE_SEQUENCE, EnumSubType.NOTHING, null)
				: new NodeFormulaTree(MISSING, EnumType.OPERAND, EnumSubType.NOTHING, null);
	}

	/**
	 * The instances of an ordered type are made again in the order of the .ubf file, after the conditions were read. A condition
	 * that names one gets the new instance. With the old one it would keep the old name after the instance is renamed.
	 */
	public static void useInstancesOf(MultiEntityBayesianNetwork model) {
		Map<String, ObjectEntityInstance> instances = new HashMap<String, ObjectEntityInstance>();
		for (ObjectEntity entity : model.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				instances.put(instance.getName(), instance);
			}
		}
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ContextNode context : mFrag.getContextNodeList()) {
				useInstances(context.getFormulaTree(), instances);
			}
		}
	}

	private static void useInstances(NodeFormulaTree formula, Map<String, ObjectEntityInstance> instances) {
		if (formula == null) {
			return;
		}
		Entity entity = entity(formula);
		if (entity instanceof ObjectEntityInstance && instances.containsKey(entity.getName())) {
			formula.setNodeVariable(instances.get(entity.getName()));
		}
		for (NodeFormulaTree child : formula.getChildren()) {
			useInstances(child, instances);
		}
	}

	/** @return the state or the instance that this operand is; the formula editor puts a state inside a link. Null for anything else */
	static Entity entity(NodeFormulaTree operand) {
		Object value = operand.getNodeVariable();
		value = value instanceof StateLink ? ((StateLink) value).getState() : value;
		return value instanceof Entity ? (Entity) value : null;
	}

	private static String key(ContextNode context, MFrag mFrag) {
		return mFrag.getName() + '\n' + context.getName();
	}

	/** @return everything that a condition says, for comparing; empty when nothing was chosen yet */
	private static String content(NodeFormulaTree formula) {
		if (formula == null || formula.getNodeVariable() == null && formula.getChildren().isEmpty()) {
			return "";
		}
		StringBuilder content = new StringBuilder();
		addContent(formula, content);
		return content.toString();
	}

	private static void addContent(NodeFormulaTree formula, StringBuilder content) {
		content.append(formula.getTypeNode()).append(' ').append(formula.getSubTypeNode());
		Object value = formula.getNodeVariable();
		if (value instanceof ResidentNodePointer) {
			content.append(' ').append(nameOf(((ResidentNodePointer) value).getResidentNode()));
			for (OrdinaryVariable argument : ((ResidentNodePointer) value).getOrdinaryVariableArray()) {
				content.append(", ").append(argument == null ? null : argument.getName());
			}
		} else if (value instanceof OrdinaryVariable) {
			content.append(' ').append(((OrdinaryVariable) value).getName());
		} else if (entity(formula) != null) {
			content.append(' ').append(entity(formula).getName());
		}
		content.append(" (");
		for (NodeFormulaTree child : formula.getChildren()) {
			addContent(child, content);
			content.append("; ");
		}
		content.append(')');
	}

	/** Nodes of one random variable are the same node with other names, and a file has the random variable. */
	private static String nameOf(ResidentNode node) {
		TreeSet<String> names = new TreeSet<String>();
		names.add(node.getName());
		if (node.getAllEquivalentNodesTransitive() != null) {
			for (IResidentNode same : node.getAllEquivalentNodesTransitive()) {
				names.add(same.getName());
			}
		}
		return names.first();
	}

	private static boolean isComplete(NodeFormulaTree formula) {
		if (formula == null) {
			return false;
		}
		Object value = formula.getNodeVariable();
		switch (formula.getTypeNode()) {
		case OPERAND:
			if (value instanceof ResidentNodePointer) {
				for (OrdinaryVariable argument : ((ResidentNodePointer) value).getOrdinaryVariableArray()) {
					if (argument == null) {
						return false;
					}
				}
				return true;
			}
			return value instanceof OrdinaryVariable || entity(formula) != null;
		case VARIABLE:
			return value != null;
		case VARIABLE_SEQUENCE:
			return !formula.getChildren().isEmpty() && areComplete(formula);
		case SIMPLE_OPERATOR:
		case QUANTIFIER_OPERATOR:
			return value instanceof BuiltInRV && formula.getChildren().size() == ((BuiltInRV) value).getNumOperandos()
					&& areComplete(formula);
		default: // nothing was chosen yet
			return false;
		}
	}

	private static boolean areComplete(NodeFormulaTree formula) {
		for (NodeFormulaTree child : formula.getChildren()) {
			if (!isComplete(child)) {
				return false;
			}
		}
		return true;
	}

	/** @return the condition as the user sees it; &#8230; when that shows nothing */
	private static String shown(NodeFormulaTree formula) {
		String text = "";
		try {
			text = formula == null ? "" : formula.getFormulaViewText().trim();
		} catch (IndexOutOfBoundsException e) {
			// a quantifier without its parts; the names of the node and the MFrag have to do
		}
		return text.isEmpty() ? MISSING : text.replaceAll("\\( +", "(").replaceAll(" +\\)", ")");
	}

	/** @return a text of {@link ReadingWarningsResources} in the user's language */
	static String word(String key) {
		return ResourceController.newInstance().getBundle(ReadingWarningsResources.class.getName(), Locale.getDefault(),
				Conditions.class.getClassLoader()).getString(key);
	}
}
