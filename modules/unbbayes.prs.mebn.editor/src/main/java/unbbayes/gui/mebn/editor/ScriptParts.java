package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import unbbayes.prs.INode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.extension.IUserDefinedFunctionBuilder;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * What the script of a node's table can name in today's language, and the text that a click on <i>Insert</i> puts in it (#2883).
 * {@link Lpd2Parts} is the same for LPD 2. It has no window.
 */
final class ScriptParts {

	/** A text to put in, and where the cursor goes in it. */
	static final class Insertion {

		final String text;
		final int cursor;

		Insertion(String text, int cursor) {
			this.text = text;
			this.cursor = cursor;
		}
	}

	private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z_0-9]*");
	private static final String INDENT = "  ";

	/** By name, each parent and the resident node that has its states. Two parents with one name are the same to the script. */
	private final Map<String, ResidentNode> parents = new LinkedHashMap<String, ResidentNode>();
	private final Map<String, INode> drawn = new LinkedHashMap<String, INode>();
	private final List<String> states;
	private final Set<String> functions = new LinkedHashSet<String>();
	private final String variables;

	ScriptParts(ResidentNode node) {
		Set<String> theirs = new LinkedHashSet<String>();
		for (INode parent : node.getParentNodes()) {
			ResidentNode home = homeOf(parent);
			if (home != null) { // else an input node that copies nothing yet
				parents.putIfAbsent(home.getName(), home);
				drawn.putIfAbsent(home.getName(), parent);
				addNames(parent instanceof InputNode ? ((InputNode) parent).getOrdinaryVariableList() : home.getOrdinaryVariableList(), theirs);
			}
		}
		states = statesOf(node);
		functions.add("CARDINALITY");
		functions.add("MIN");
		functions.add("MAX");
		ICompiler compiler = node.getCompiler();
		if (compiler instanceof Compiler) {
			for (IUserDefinedFunctionBuilder builder : ((Compiler) compiler).getUserFunctionPluginManager().getFunctionBuilders()) {
				functions.add(builder.getFunctionName());
			}
		}
		// "any" goes through the entities that the node's own arguments leave open
		Set<String> own = new LinkedHashSet<String>(), open = new LinkedHashSet<String>(theirs);
		addNames(node.getOrdinaryVariableList(), own);
		open.removeAll(own);
		Set<String> any = new LinkedHashSet<String>(); // a parent without arguments goes with every variable, but there must be one
		addNames(node.getMFrag().getOrdinaryVariableList(), any);
		variables = String.join(".", !open.isEmpty() ? open : !theirs.isEmpty() ? theirs : !own.isEmpty() ? own : any);
	}

	/** @return the resident node that a parent stands for; null for an input node that copies nothing yet */
	static ResidentNode homeOf(INode parent) {
		return parent instanceof InputNode ? MFragNodeShape.homeOf((InputNode) parent)
				: parent instanceof ResidentNode ? (ResidentNode) parent : null;
	}

	private static void addNames(Collection<OrdinaryVariable> variables, Set<String> names) {
		for (OrdinaryVariable variable : variables) {
			if (variable != null) { // an argument that isn't chosen yet
				names.add(variable.getName());
			}
		}
	}

	/** @return the node's states; none if its values are the entities of a type */
	private static List<String> statesOf(ResidentNode node) {
		List<String> names = new ArrayList<String>();
		if (NodeEdits.valuesOf(node) != NodeEdits.Values.ENTITIES) {
			for (StateLink state : node.getPossibleValueLinkList()) {
				names.add(state.getState().getName());
			}
		}
		return names;
	}

	Set<String> getParents() {
		return parents.keySet();
	}

	/** @return the node of the MFrag that is this parent */
	INode nodeOf(String parent) {
		return drawn.get(parent);
	}

	/** @return whether a condition can be written: it needs a parent, and a variable after its "any" or "all" */
	boolean hasConditions() {
		return !parents.isEmpty() && !variables.isEmpty();
	}

	List<String> getStates() {
		return states;
	}

	Set<String> getFunctions() {
		return functions;
	}

	/** @return the last parent that is named before a place in the line of the script, so that its states can be offered; null for none */
	String parentBefore(String script, int at) {
		int line = script.lastIndexOf('\n', at - 1) + 1;
		String last = null;
		Matcher names = NAME.matcher(script.substring(line, at));
		while (names.find()) {
			if (parents.containsKey(names.group())) {
				last = names.group();
			}
		}
		return last;
	}

	List<String> statesOfParent(String parent) {
		return statesOf(parents.get(parent));
	}

	/** @return a name with the spaces that keep it apart from the words around it */
	static Insertion name(String name, String script, int start, int end) {
		String before = start > 0 && isWord(script.charAt(start - 1)) || start > 0 && "=&|~".indexOf(script.charAt(start - 1)) >= 0 ? " " : "";
		String after = end < script.length() && isWord(script.charAt(end)) ? " " : "";
		return new Insertion(before + name + after, before.length() + name.length());
	}

	private static boolean isWord(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** @return a call of a function, with the cursor at its first argument */
	static Insertion function(String name, String script, int start, int end) {
		String call = name + ("MIN".equals(name) || "MAX".equals(name) ? "(  ; )" : "()");
		Insertion word = name(call, script, start, end);
		return new Insertion(word.text, word.text.indexOf('(') + ("MIN".equals(name) || "MAX".equals(name) ? 2 : 1));
	}

	/** @return an <code>if</code> with a row of equal probabilities, and the cursor in its condition; after a row it is an <code>else if</code> */
	Insertion condition(boolean any, String script, int start) {
		String head = (isAfterRow(script, start) ? "else " : "") + "if " + (any ? "any " : "all ") + variables + " have ( ";
		return block(head, " ) ", script, start);
	}

	/** @return an <code>else</code> with a row of equal probabilities */
	Insertion otherwise(String script, int start) {
		return block("else ", "", script, start);
	}

	private Insertion block(String head, String tail, String script, int start) {
		String indent = indentAt(script, start);
		String gap = start > 0 && !Character.isWhitespace(script.charAt(start - 1)) ? " " : "";
		StringBuilder row = new StringBuilder(gap).append(head);
		int cursor = row.length();
		row.append(tail).append("[\n");
		for (int i = 0; i < states.size(); i++) {
			row.append(indent).append(INDENT).append(states.get(i)).append(" = ").append(share(states.size()))
					.append(i < states.size() - 1 ? ",\n" : "\n");
		}
		row.append(indent).append("]");
		return new Insertion(row.toString(), tail.isEmpty() ? row.length() : cursor);
	}

	/** @return the spaces that the line of a place begins with */
	static String indentAt(String script, int at) {
		int line = script.lastIndexOf('\n', at - 1) + 1, text = line;
		while (text < at && script.charAt(text) == ' ') {
			text++;
		}
		return script.substring(line, text);
	}

	private static boolean isAfterRow(String script, int at) {
		return script.substring(0, at).trim().endsWith("]");
	}

	/** @return one of so many equal parts of 1, exactly */
	static String share(int parts) {
		return parts > 1 && 1000 % parts == 0 ? String.valueOf(1.0 / parts) : parts == 1 ? "1" : "1 / " + parts;
	}
}
