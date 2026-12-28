package unbbayes.prs.mebn.compiler.lpd;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.And;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Arm;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Binary;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Body;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Call;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Cardinality;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Case;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Compare;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Condition;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Entry;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Expression;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Let;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Name;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Negate;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Not;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Or;
import unbbayes.prs.mebn.compiler.lpd.LpdTree.Row;

/**
 * What the new name of a resident node (#3253) or an ordinary variable (#3472) changes in the tables of the model. It is worked out
 * before the node or variable gets the name, and changes nothing until {@link #apply()}.
 *
 * <p>{@link LpdParser} says where a table names nodes and variables, so a state, a text between quotes or a longer name with the same
 * letters stays as it is, and so do the spaces and lines of the author. A node can be named in the tables of any MFrag, a variable only
 * in those of its own.</p>
 */
public final class LpdRename {

	private final Map<ResidentNode, String> texts = new IdentityHashMap<ResidentNode, String>(); // equal nodes only have the same name
	private final List<ResidentNode> left = new ArrayList<ResidentNode>();

	/**
	 * @param renamed a {@link ResidentNode} or {@link OrdinaryVariable} that still has its old name
	 * @param newName the name it is about to get
	 */
	public LpdRename(Node renamed, String newName) {
		for (MFrag mfrag : mfragOf(renamed).getMultiEntityBayesianNetwork().getDomainMFragList()) {
			for (ResidentNode table : mfrag.getResidentNodeList()) {
				String text = table.getTableFunction();
				List<Integer> places = places(text, table, renamed, newName);
				if (places == null) {
					left.add(table);
				} else if (!places.isEmpty()) {
					texts.put(table, replace(text, places, inTables(renamed.getName()).length(), inTables(newName)));
				}
			}
		}
	}

	/** Gives the tables their new text. */
	public void apply() {
		for (Map.Entry<ResidentNode, String> text : texts.entrySet()) {
			text.getKey().setTableFunction(text.getValue());
		}
	}

	/** @return the nodes whose tables get the new name */
	public Collection<ResidentNode> getChanged() {
		return Collections.unmodifiableSet(texts.keySet());
	}

	/**
	 * @return the nodes whose tables have the old name, or seem to, and keep it: a table that the parser can't read, or one where the old
	 *         or the new name could mean something else too
	 */
	public List<ResidentNode> getLeft() {
		return Collections.unmodifiableList(left);
	}

	/**
	 * Finds the name of a resident node or variable in the text of a table, such as one that is being edited in a window.
	 *
	 * @param text    the text; may be null
	 * @param table   the node that has the table
	 * @param renamed the resident node or variable that is looked for, which still has its old name
	 * @param newName the name it is about to get
	 * @return the offsets of the old name, in the order of the text; empty if the text doesn't name it; null if the name can't be changed
	 *         there
	 */
	public static List<Integer> places(String text, ResidentNode table, Node renamed, String newName) {
		String old = inTables(renamed.getName());
		String next = inTables(newName);
		if (text == null || old.equals(next) || !Pattern.compile("(?<!\\w)" + Pattern.quote(old) + "(?!\\w)").matcher(text).find()
				|| renamed instanceof OrdinaryVariable && !isUsed((OrdinaryVariable) renamed, table.getMFrag())) {
			return Collections.emptyList();
		}
		if (Lpd2Parser.isLpd2(text)) {
			return placesInLpd2(text, table, renamed, old, next);
		}
		LpdTree.Script script = LpdParser.parse(text).getScript();
		if (script == null) {
			return null;
		}
		Finder finder = new Finder(text, table, old, next);
		if (script.body != null) {
			finder.body(script.body);
		}

		int parents = 0; // that a table calls by the old name
		boolean isParent = false;
		boolean nextIsTaken = finder.nextIsValue || table.getMFrag().getOrdinaryVariableByName(next) != null;
		for (ResidentNode parent : parents(table)) {
			parents += parent != renamed && inTables(parent.getName()).equals(old) ? 1 : 0;
			isParent |= parent == renamed;
			nextIsTaken |= parent != renamed && inTables(parent.getName()).equals(next);
		}
		TreeSet<Integer> places = new TreeSet<Integer>();
		boolean unclear;
		if (renamed instanceof OrdinaryVariable) {
			// after "any" and between parentheses there are only variables; in a comparison the name can be a node's too
			places.addAll(finder.variables);
			boolean compared = !finder.compared.isEmpty() && parents == 0;
			if (compared) {
				places.addAll(finder.compared);
			}
			unclear = compared && nextIsTaken || table.getMFrag().getOrdinaryVariableByName(next) != null;
		} else {
			boolean other = parents > 0 || !old.equals(renamed.getName()) || table.getMFrag().getOrdinaryVariableByName(old) != null;
			if (isParent || !other) {
				places.addAll(finder.compared);
			}
			unclear = parents > 0 || nextIsTaken;
		}
		if (places.isEmpty()) {
			return Collections.emptyList();
		}
		List<Integer> found = new ArrayList<Integer>(places);
		// a keyword of the language, such as "have", is a name in the model but not in a table
		return unclear || LpdParser.parse(replace(text, found, old.length(), next)).getScript() == null ? null : found;
	}

	/** In LPD 2 a name can only be one thing where it is, and {@link Lpd2Checker} knows what. */
	private static List<Integer> placesInLpd2(String text, ResidentNode table, Node renamed, String old, String next) {
		Lpd2Checker.Result found = Lpd2Checker.check(text, table);
		if (found.getTree() == null) {
			return null;
		}
		boolean variable = renamed instanceof OrdinaryVariable;
		List<Integer> places = new ArrayList<Integer>();
		boolean unclear = variable && (found.lets.contains(next) || table.getMFrag().getOrdinaryVariableByName(next) != null);
		for (Map.Entry<Integer, String> each : (variable ? found.variablePlaces : found.parentPlaces).entrySet()) {
			if (each.getValue().equals(old)) {
				places.add(each.getKey());
			}
			unclear |= variable && each.getValue().equals(next);
		}
		if (!variable) {
			boolean isParent = false;
			for (ResidentNode parent : parents(table)) {
				isParent |= parent == renamed;
				unclear |= parent != renamed && (inTables(parent.getName()).equals(old) || inTables(parent.getName()).equals(next));
			}
			if (!isParent) {
				return Collections.emptyList();
			}
		}
		if (places.isEmpty()) {
			return places;
		}
		if (unclear) {
			return null;
		}
		// the new name must be a variable in the same places: a keyword can't, and a comparison takes a name for a value first
		return Lpd2Parser.parse(replace(text, places, old.length(), next)).getScript() == null || variable && isValue(table, next) ? null
				: places;
	}

	private static boolean isValue(ResidentNode table, String name) {
		Lpd2Model model = Lpd2Model.of(table);
		boolean found = false;
		for (Lpd2Model.ValueType type : model.entityTypes.values()) {
			found |= type.values.contains(name);
		}
		for (Lpd2Model.Parent parent : model.parents) {
			found |= parent.type.values.contains(name);
		}
		return found;
	}

	/** @return a name as a table has it: without the MFrag that polymorphism puts before a node's */
	public static String inTables(String name) {
		return name.substring(name.lastIndexOf(SaverPrOwlIO.SCOPE_SEPARATOR) + 1);
	}

	private static String replace(String text, List<Integer> places, int length, String name) {
		StringBuilder out = new StringBuilder(text);
		for (int i = places.size() - 1; i >= 0; i--) {
			out.replace(places.get(i), places.get(i) + length, name);
		}
		return out.toString();
	}

	private static MFrag mfragOf(Node renamed) {
		return renamed instanceof OrdinaryVariable ? ((OrdinaryVariable) renamed).getMFrag() : ((ResidentNode) renamed).getMFrag();
	}

	/**
	 * A table finds its parents by the names of their arguments. In some old files several MFrags share the variable of one of them, and
	 * each has a variable of its own with the same name that nothing uses. So the arguments say which variable a table means.
	 */
	private static boolean isUsed(OrdinaryVariable variable, MFrag mfrag) {
		List<OrdinaryVariable> arguments = new ArrayList<OrdinaryVariable>();
		for (ResidentNode node : mfrag.getResidentNodeList()) {
			arguments.addAll(node.getOrdinaryVariableList());
		}
		for (InputNode input : mfrag.getInputNodeList()) {
			if (input.getResidentNodePointer() != null) {
				arguments.addAll(input.getResidentNodePointer().getOrdinaryVariableList());
			}
		}
		boolean another = false;
		for (OrdinaryVariable argument : arguments) {
			if (argument == variable) {
				return true;
			}
			another |= argument != null && argument.getName().equals(variable.getName());
		}
		return !another && variable.getMFrag() == mfrag;
	}

	private static List<ResidentNode> parents(ResidentNode table) {
		List<ResidentNode> parents = new ArrayList<ResidentNode>(table.getResidentNodeFatherList());
		for (InputNode input : table.getParentInputNodesList()) {
			if (input.getInputInstanceOf() instanceof ResidentNode) {
				parents.add((ResidentNode) input.getInputInstanceOf());
			}
		}
		return parents;
	}

	/** Goes through a table and notes where the old name is. */
	private static final class Finder {
		private final String text;
		private final ResidentNode table;
		private final String old;
		private final String next;
		/** where only a variable can be: after {@code any} or {@code all}, in a parent's arguments and in {@code CARDINALITY} */
		final List<Integer> variables = new ArrayList<Integer>();
		/** where a node or a variable can be: the sides of a comparison */
		final List<Integer> compared = new ArrayList<Integer>();
		/** whether the new name would be read as a value in one of the comparisons */
		boolean nextIsValue;

		Finder(String text, ResidentNode table, String old, String next) {
			this.text = text;
			this.table = table;
			this.old = old;
			this.next = next;
		}

		void body(Body body) {
			if (body instanceof Row) {
				entries(((Row) body).entries);
			} else if (body instanceof Let) {
				entries(((Let) body).entries);
				body(((Let) body).body);
			} else {
				for (Arm arm : ((Case) body).arms) {
					names(arm.guard.varset, arm.guard.start + arm.guard.kind.name().length());
					condition(arm.guard.head);
					body(arm.body);
				}
				body(((Case) body).otherwise);
			}
		}

		private void entries(List<Entry> entries) {
			for (Entry entry : entries) {
				expression(entry.value);
			}
		}

		private void expression(Expression e) {
			if (e instanceof Cardinality) {
				names(((Cardinality) e).varset, text.indexOf('(', e.start));
			} else if (e instanceof Negate) {
				expression(((Negate) e).operand);
			} else if (e instanceof Binary) {
				expression(((Binary) e).left);
				expression(((Binary) e).right);
			} else if (e instanceof Call) {
				for (Expression arg : ((Call) e).args) {
					expression(arg);
				}
			}
		}

		private void condition(Condition c) {
			if (c instanceof Or || c instanceof And) {
				for (Condition operand : c instanceof Or ? ((Or) c).operands : ((And) c).operands) {
					condition(operand);
				}
			} else if (c instanceof Not) {
				condition(((Not) c).operand);
			} else {
				Compare compare = (Compare) c;
				side(compare.left);
				side(compare.right);
				if (compare.left.name.equals(old)) {
					compared.add(compare.left.start);
				}
				// on the right, a value of the left side goes before a node or variable, as in the compiler
				if (compare.right.name.equals(old) && !LpdChecker.isValue(table, compare.left.name, old)) {
					compared.add(compare.right.start);
					nextIsValue |= LpdChecker.isValue(table, compare.left.name, next);
				}
			}
		}

		private void side(Name name) {
			if (name.args != null) {
				names(name.args, name.start + name.name.length());
			}
		}

		/** The tree has no place for each of these names, so they are found in the text: only spaces and separators are between them. */
		private void names(List<String> names, int from) {
			for (String name : names) {
				int start = text.indexOf(name, from);
				if (name.equals(old)) {
					variables.add(start);
				}
				from = start + name.length();
			}
		}
	}
}
