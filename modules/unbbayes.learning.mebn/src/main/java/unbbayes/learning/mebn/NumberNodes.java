package unbbayes.learning.mebn;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Translator;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;

/**
 * A learned column of numbers as two nodes (#3398). The learner cuts such a column into groups. The number node has the learned table, with
 * the groups as its bins. The group node follows from it and has the learner's groups as its states: every other table reads this one, so it
 * stays as it was learned.
 */
final class NumberNodes {

	/** The word that says that a script is in the new table language. */
	private static final String LPD2 = "lpd2 ";

	/** The name of the group node is the number's with this. */
	static final String GROUP = "_group";

	/** The cuts of one column, as {@code groups.json} has them. */
	static final class Cuts {
		final boolean whole;
		/** the smallest number of each group but the first */
		final List<Double> edges;

		private Cuts(boolean whole, List<Double> edges) {
			this.whole = whole;
			this.edges = Collections.unmodifiableList(edges);
		}
	}

	private NumberNodes() {
	}

	/**
	 * @param column a column's entry in {@code groups.json}: {@code edges}, where each group but the first begins, and {@code whole}, whether all
	 *               numbers in the data are whole. The edges are made there and not from the cuts, because a cut can be a value of the user's
	 *               tables, and no exact one may be in the model
	 * @return the edges, or null when one is infinite
	 */
	static Cuts read(JSONObject column) throws JSONException {
		boolean whole = column.optBoolean("whole", false);
		JSONArray given = column.optJSONArray("edges");
		if (given == null) {
			throw new IllegalArgumentException("A column of numbers has no \"edges\": check the data again with this version of mebn-learning");
		}
		List<Double> edges = new ArrayList<Double>();
		for (int i = 0; i < given.length(); i++) {
			if (given.isNull(i)) {
				return null; // JSON has no infinity
			}
			double edge = given.getDouble(i);
			if (whole && edge != Math.rint(edge)) {
				throw new IllegalArgumentException("The edges of a column of whole numbers must be whole: " + given);
			}
			if (!edges.isEmpty() && edge <= edges.get(edges.size() - 1)) {
				throw new IllegalArgumentException("The edges of a column of numbers must grow: " + given);
			}
			edges.add(edge);
		}
		return new Cuts(whole, edges);
	}

	/**
	 * @param name the node of a learned column, as the MTheory writes it
	 * @return the node that has the learner's states: for a number the one of its groups, else the node itself; null if there is none
	 */
	static ResidentNode learned(MultiEntityBayesianNetwork mebn, String name) {
		ResidentNode node = mebn.getDomainResidentNode(name);
		if (node == null || node.getNumber() == null) {
			return node;
		}
		for (ResidentNode group : mebn.getDomainResidentNodes()) {
			if (group.getNumber() == null && group.getName().matches(Pattern.quote(name) + GROUP + "(_\\d+)?") && group.getParents().size() == 1
					&& group.getParents().get(0) instanceof InputNode
					&& node.equals(((InputNode) group.getParents().get(0)).getInputInstanceOf())) {
				return group;
			}
		}
		throw new IllegalArgumentException(name + " is a number, and the model has no node with its groups (" + name + GROUP + ")");
	}

	/** @return the name that the learner's own state names begin with, {@code Age_s0}: for the node of a number's groups it is the number's */
	static String stateOwner(ResidentNode node) {
		Matcher group = Pattern.compile("(.+)" + GROUP + "(_\\d+)?").matcher(node.getName());
		if (group.matches()) {
			ResidentNode number = node.getMFrag().getMultiEntityBayesianNetwork().getDomainResidentNode(group.group(1));
			if (number != null && number.getNumber() != null && learned(node.getMFrag().getMultiEntityBayesianNetwork(), number.getName()) == node) {
				return number.getName();
			}
		}
		return node.getName();
	}

	/** Makes {@code node}, which has the learned table with the groups as its states, a number with the same table. */
	static void makeNumber(ResidentNode node, List<String> groups, Cuts cuts) {
		Lpd2Translator.Result translated = Lpd2Translator.translate(node.getTableFunction(), node);
		if (translated.getScript() == null) {
			throw new IllegalStateException("The table of " + node.getName() + " can't be written for a number: " + translated.getReason());
		}
		String script = withBins(translated.getScript(), groups, cuts.edges);
		for (Entity state : new ArrayList<Entity>(node.getPossibleValueList())) {
			((CategoricalStateEntity) state).removeNodeFromListIsPossibleValueOf(node);
		}
		node.removeAllPossibleValues();
		node.setNumber(new NodeNumber(NumericType.parse(cuts.whole ? "Int" : "Real")));
		node.setTableFunction(script);
	}

	/** Each distribution over the groups, {@code { up_to_12: 0.2, above_12: 0.8 }}, as one over the bins, {@code bins { -inf..13: 0.2, 13..inf: 0.8 }}. */
	static String withBins(String script, List<String> groups, List<Double> edges) {
		StringBuffer out = new StringBuffer();
		// the braces of an "any" begin with a variable, whose name is never one of a state
		Matcher each = Pattern.compile("\\{(\\s*(?:" + String.join("|", groups) + ")\\s*:[^{}]*)\\}").matcher(script);
		while (each.find()) {
			String[] shares = new String[groups.size()];
			for (String entry : each.group(1).split(",")) {
				int colon = entry.indexOf(':');
				int k = groups.indexOf(entry.substring(0, colon < 0 ? 0 : colon).trim());
				if (k < 0 || shares[k] != null) {
					throw new IllegalStateException("Not a distribution over " + groups + ": " + each.group());
				}
				shares[k] = entry.substring(colon + 1).trim();
			}
			if (Arrays.asList(shares).contains(null)) {
				throw new IllegalStateException("Not every one of " + groups + " is in " + each.group());
			}
			StringBuilder bins = new StringBuilder("bins { ");
			for (int k = 0; k < shares.length; k++) {
				bins.append(k == 0 ? "-inf" : ", " + number(edges.get(k - 1))).append("..")
						.append(k == edges.size() ? "inf" : number(edges.get(k))).append(": ").append(shares[k]);
			}
			each.appendReplacement(out, Matcher.quoteReplacement(bins.append(" }").toString()));
		}
		return each.appendTail(out).toString();
	}

	/** The group node's table: which group holds the number. */
	static String groupOf(ResidentNode number, String variable, List<String> groups, List<Double> edges) {
		StringBuilder out = new StringBuilder(LPD2).append("case { ");
		for (int k = 0; k < groups.size(); k++) {
			out.append(k < edges.size() ? number.getName() + "(" + variable + ") < " + number(edges.get(k)) : "else").append(" -> { ");
			for (int s = 0; s < groups.size(); s++) {
				out.append(s == 0 ? "" : ", ").append(groups.get(s)).append(": ").append(s == k ? 1 : 0);
			}
			out.append(" }").append(k < edges.size() ? "; " : " }");
		}
		return out.toString();
	}

	/** All digits, so that the file gives back the same number, and never as 1.0E10. */
	private static String number(double x) {
		return new BigDecimal(Double.toString(x)).stripTrailingZeros().toPlainString();
	}
}
