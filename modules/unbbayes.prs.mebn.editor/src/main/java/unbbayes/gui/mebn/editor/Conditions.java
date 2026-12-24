package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.mebn.BuiltInRV;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.builtInRV.BuiltInRVAnd;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.builtInRV.BuiltInRVExists;
import unbbayes.prs.mebn.builtInRV.BuiltInRVForAll;
import unbbayes.prs.mebn.builtInRV.BuiltInRVIff;
import unbbayes.prs.mebn.builtInRV.BuiltInRVImplies;
import unbbayes.prs.mebn.builtInRV.BuiltInRVNot;
import unbbayes.prs.mebn.builtInRV.BuiltInRVOr;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.exception.OVDontIsOfTypeExpected;

/**
 * The condition of a context node as a text that can be typed, and back (#2878). {@link #check} reads the text and changes nothing
 * in the model; it says which part is wrong, and why. Only {@link #set} gives the node its formula. The canvas shows the
 * same text, see {@link Part#label}.
 * <p>
 * What binds stronger comes first: <code>=</code>, then &not; &forall; &exist;, &and;, &or;, &rarr;, &harr;. The operators can be typed
 * as <code>! &amp; | -&gt; &lt;-&gt;</code> or as <code>not and or implies iff forall exists</code> too.
 */
final class Conditions {

	/** The operators, in the order the inspector offers them. */
	enum Operator {
		EQUAL("=", EnumSubType.EQUALTO, BuiltInRVEqualTo::new), NOT("\u00ac", EnumSubType.NOT, BuiltInRVNot::new, "!", "not"),
		AND("\u2227", EnumSubType.AND, BuiltInRVAnd::new, "&", "and"), OR("\u2228", EnumSubType.OR, BuiltInRVOr::new, "|", "or"),
		IMPLIES("\u2192", EnumSubType.IMPLIES, BuiltInRVImplies::new, "->", "implies"),
		IFF("\u2194", EnumSubType.IFF, BuiltInRVIff::new, "<->", "iff"),
		FOR_ALL("\u2200", EnumSubType.FORALL, BuiltInRVForAll::new, "forall"), EXISTS("\u2203", EnumSubType.EXISTS, BuiltInRVExists::new, "exists");

		final String sign;
		private final EnumSubType type;
		private final Supplier<BuiltInRV> maker;
		private final List<String> typed;

		Operator(String sign, EnumSubType type, Supplier<BuiltInRV> maker, String... typed) {
			this.sign = sign;
			this.type = type;
			this.maker = maker;
			this.typed = Arrays.asList(typed);
		}

		boolean isQuantifier() {
			return this == FOR_ALL || this == EXISTS;
		}
	}

	/** What a text says: a condition, or a problem and the part of the text that has it. */
	static final class Checked {

		/** Null for a text with a problem, and for an empty one. */
		private final Term term;
		/** In words; null for none. */
		final String problem;
		/** The part of the text that is wrong; both are its length when something is missing at the end. */
		final int start, end;

		private Checked(Term term, String problem, int start, int end) {
			this.term = term;
			this.problem = problem;
			this.start = start;
			this.end = end;
		}

		boolean isCondition() {
			return term != null;
		}
	}

	/** A part of a condition: an operator with its parts, or a node, a variable, or a state or an entity. */
	private static final class Term {

		private final int start, end;
		private Operator operator;
		private final List<Term> parts = new ArrayList<Term>();
		/** Of a node its arguments, and of &forall; and &exist; their variables. */
		private List<OrdinaryVariable> variables = Collections.emptyList();
		private ResidentNode node;
		private OrdinaryVariable variable;
		private Entity entity;
		/** A name that isn't known yet: what it is depends on what it is compared with. */
		private String name;

		Term(int start, int end) {
			this.start = start;
			this.end = end;
		}
	}

	/** A name, a sign or the end of the text. */
	private static final class Token {

		private final String text;
		private final int start, end;
		private final Operator operator;

		Token(String text, int start, Operator operator) {
			this.text = text;
			this.start = start;
			this.end = start + text.length();
			this.operator = operator;
		}

		boolean is(String sign) {
			return text.equals(sign);
		}

		/** Not "&hellip;" either: a formula shows it where a part is missing (#3545), so it is read like an empty place. */
		boolean isName() {
			return operator == null && !text.isEmpty() && !is("(") && !is(")") && !is(",") && !is("\u2026");
		}
	}

	private static final class Wrong extends Exception {

		private static final long serialVersionUID = 1L;

		private final int start, end;

		Wrong(String problem, int start, int end) {
			super(problem);
			this.start = start;
			this.end = end;
		}
	}

	/** A text that takes the place of a part of another one. */
	static final class Change {

		final int start, end;
		final String text;

		private Change(int start, int end, String text) {
			this.start = start;
			this.end = end;
			this.text = text;
		}
	}

	/** What was typed for a node and still has a problem, by identity: equal nodes can be others. */
	private final Map<ContextNode, String> drafts = new IdentityHashMap<ContextNode, String>();
	private final ModelController commands;
	private final Entities entities;
	private final Words words;

	Conditions(ModelController commands, Entities entities, Words words) {
		this.commands = commands;
		this.entities = entities;
		this.words = words;
	}

	/** Keeps what was typed for a node while it has a problem, so that the user can look at another node first. @param text null for nothing */
	void keepDraft(ContextNode node, String text) {
		if (text == null) {
			drafts.remove(node);
		} else {
			drafts.put(node, text);
		}
	}

	/** @return what was typed for a node and isn't its condition, because it had a problem; null for nothing */
	String draftOf(ContextNode node) {
		return drafts.get(node);
	}

	/** @return the node's condition as the canvas shows it; empty if it has none */
	String textOf(ContextNode node) {
		NodeFormulaTree formula = node.getFormulaTree();
		return formula == null || isEmpty(formula) ? "" : Part.label(node, words);
	}

	private static boolean isEmpty(NodeFormulaTree formula) {
		String text = formula.getFormulaViewText();
		return text == null || text.trim().isEmpty();
	}

	/** @return what is wrong with the condition that a node has, in words; null for nothing, and for a node without one */
	String problemOf(ContextNode node) {
		String text = textOf(node);
		return text.isEmpty() ? null : check(text, node.getMFrag()).problem;
	}

	/** Reads a condition for a context node of an MFrag. */
	Checked check(String text, MFrag mfrag) {
		if (text.trim().isEmpty()) {
			return new Checked(null, words.get("conditionEmpty"), text.length(), text.length());
		}
		try {
			return new Checked(new Reader(text, mfrag).read(), null, 0, 0);
		} catch (Wrong wrong) {
			return new Checked(null, wrong.getMessage(), wrong.start, wrong.end);
		}
	}

	/** Gives a context node the condition that was read from a text. */
	void set(ContextNode node, Checked checked) {
		if (!checked.isCondition()) {
			throw new IllegalArgumentException(checked.problem);
		}
		NodeFormulaTree before = node.getFormulaTree();
		node.setFormulaTree(tree(checked.term, node));
		if (before != null) {
			forget(before);
		}
	}

	/** @return whether the node has the condition already, perhaps with other spaces or parentheses */
	boolean isSame(ContextNode node, Checked checked) {
		return textOf(node).equals(textOfChecked(checked));
	}

	/** @return a condition that was read, as {@link #textOf} would show it; nothing in the model knows of it */
	String textOfChecked(Checked checked) {
		return Part.tidy(text(checked.term));
	}

	private static String text(Term term) {
		if (term.operator == null) {
			return term.node != null ? term.node.getName() + "(" + names(term.variables) + ")"
					: term.variable != null ? term.variable.getName() : term.entity.getName();
		}
		String sign = term.operator.sign;
		String last = text(term.parts.get(term.parts.size() - 1));
		return "(" + (term.parts.size() == 2 ? text(term.parts.get(0)) + " " + sign + " " + last
				: term.operator.isQuantifier() ? sign + "(" + names(term.variables) + ")" + last : sign + " " + last) + ")";
	}

	private static String names(List<OrdinaryVariable> variables) {
		return variables.stream().map(OrdinaryVariable::getName).collect(Collectors.joining(", "));
	}

	/** @return the entities that a condition can name, by name */
	List<ObjectEntityInstance> entities() {
		List<ObjectEntityInstance> found = new ArrayList<ObjectEntityInstance>(
				commands.getModel().getObjectEntityContainer().getListEntityInstances());
		found.sort((one, other) -> Entities.BY_NAME.compare(one.getName(), other.getName()));
		return found;
	}

	/** A resident node and the variables know each formula that names them, also one that is gone. */
	private static void forget(NodeFormulaTree formula) {
		if (formula.getNodeVariable() instanceof ResidentNodePointer) {
			ResidentNodePointer pointer = (ResidentNodePointer) formula.getNodeVariable();
			for (int i = 0; i < pointer.getNumberArguments(); i++) {
				if (pointer.getArgument(i) != null) {
					pointer.removeOrdinaryVariable(i);
				}
			}
			pointer.delete();
		}
		formula.getChildren().forEach(Conditions::forget);
	}

	private static NodeFormulaTree tree(Term term, ContextNode owner) {
		if (term.node != null) {
			ResidentNodePointer pointer = new ResidentNodePointer(term.node, owner);
			for (int i = 0; i < term.variables.size(); i++) {
				try {
					pointer.addOrdinaryVariable(term.variables.get(i), i);
				} catch (OVDontIsOfTypeExpected e) {
					throw new IllegalStateException(e); // the check compared the types
				}
			}
			return new NodeFormulaTree(term.node.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer);
		}
		if (term.variable != null) {
			return new NodeFormulaTree(term.variable.getName(), EnumType.OPERAND, EnumSubType.OVARIABLE, term.variable);
		}
		if (term.entity != null) {
			return new NodeFormulaTree(term.entity.getName(), EnumType.OPERAND, EnumSubType.ENTITY, term.entity);
		}
		BuiltInRV builtIn = term.operator.maker.get();
		boolean quantifier = term.operator.isQuantifier();
		NodeFormulaTree tree = new NodeFormulaTree(builtIn.getName(),
				quantifier ? EnumType.QUANTIFIER_OPERATOR : EnumType.SIMPLE_OPERATOR, term.operator.type, builtIn);
		tree.setMnemonic(builtIn.getMnemonic());
		if (quantifier) { // as the classic editor makes it
			NodeFormulaTree bound = new NodeFormulaTree("Var", EnumType.VARIABLE_SEQUENCE, EnumSubType.NOTHING, null);
			for (OrdinaryVariable variable : term.variables) {
				bound.addChild(new NodeFormulaTree(variable.getName(), EnumType.VARIABLE, EnumSubType.VARIABLE, variable));
			}
			tree.addChild(bound);
		}
		term.parts.forEach(part -> tree.addChild(tree(part, owner)));
		return tree;
	}

	/** @return a node with its arguments, to put in a condition: a variable where only one of the MFrag fits, else nothing */
	String callOf(ResidentNode node, MFrag mfrag) {
		StringBuilder call = new StringBuilder(node.getName()).append('(');
		String between = "";
		for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
			List<OrdinaryVariable> fitting = new ArrayList<OrdinaryVariable>(mfrag.getOrdinaryVariableList());
			fitting.removeIf(one -> !entities.isWithin(one.getValueType(), argument.getValueType()));
			call.append(between).append(fitting.size() == 1 ? fitting.get(0).getName() : "");
			between = ", ";
		}
		return call.append(')').toString();
	}

	/**
	 * @return the last node that a text names before a place; null for none
	 */
	ResidentNode nodeBefore(String text, int at) {
		ResidentNode found = null;
		for (Token token : tokens(text.substring(0, Math.max(0, Math.min(at, text.length()))))) {
			ResidentNode node = token.isName() ? commands.getModel().getDomainResidentNode(token.text) : null;
			found = node == null ? found : node;
		}
		return found;
	}

	/**
	 * @return what makes a text compare the node of {@link #nodeBefore} with a state: the state goes in the place of the one it is
	 *         compared with already, or after the node with an equals sign
	 */
	Change compareWith(String text, int at, String state) {
		List<Token> tokens = tokens(text);
		int node = -1;
		for (int i = 0; i < tokens.size() && tokens.get(i).end <= at; i++) {
			node = isNode(tokens.get(i)) ? i : node;
		}
		if (node < 0) {
			return new Change(at, at, state);
		}
		if (node > 0 && tokens.get(node - 1).operator == Operator.EQUAL) { // the state comes first
			Token before = node > 1 && tokens.get(node - 2).isName() ? tokens.get(node - 2) : null;
			return before != null ? new Change(before.start, before.end, state)
					: new Change(tokens.get(node - 1).start, tokens.get(node - 1).start, state + " ");
		}
		int last = node;
		if (tokens.get(node + 1).is("(")) {
			do {
				last++;
			} while (last < tokens.size() - 2 && !tokens.get(last).is(")")); // arguments have no parentheses of their own
		}
		Token after = tokens.get(last + 1);
		if (after.operator != Operator.EQUAL) {
			return new Change(tokens.get(last).end, tokens.get(last).end, " = " + state);
		}
		Token other = tokens.get(last + 2);
		return other.isName() && !isNode(other) ? new Change(other.start, other.end, state)
				: new Change(after.end, after.end, " " + state);
	}

	private boolean isNode(Token token) {
		return token.isName() && commands.getModel().getDomainResidentNode(token.text) != null;
	}

	private static List<Token> tokens(String text) {
		List<Token> found = new ArrayList<Token>();
		int at = 0;
		while (at < text.length()) {
			char c = text.charAt(at);
			if (Character.isWhitespace(c)) {
				at++;
				continue;
			}
			Token token = c == '(' || c == ')' || c == ',' ? new Token(String.valueOf(c), at, null) : sign(text, at);
			if (token == null) {
				int end = at;
				while (end < text.length() && !Character.isWhitespace(text.charAt(end)) && "(),".indexOf(text.charAt(end)) < 0
						&& sign(text, end) == null) {
					end++;
				}
				String name = text.substring(at, end);
				token = new Token(name, at, word(name));
			}
			found.add(token);
			at = token.end;
		}
		found.add(new Token("", text.length(), null));
		return found;
	}

	/** @return the operator whose sign begins at a place, or null. The longer sign wins, so that &lt;-&gt; isn't read as -&gt;. */
	private static Token sign(String text, int at) {
		Token longest = null;
		for (Operator operator : Operator.values()) {
			List<String> signs = new ArrayList<String>(operator.typed);
			signs.add(operator.sign);
			for (String sign : signs) {
				if (!Character.isLetter(sign.charAt(0)) && text.startsWith(sign, at)
						&& (longest == null || sign.length() > longest.text.length())) {
					longest = new Token(sign, at, operator);
				}
			}
		}
		return longest;
	}

	private static Operator word(String name) {
		for (Operator operator : Operator.values()) {
			if (Character.isLetter(name.charAt(0)) && operator.typed.contains(name)) {
				return operator;
			}
		}
		return null;
	}

	/** Reads one text, from the operator that binds the weakest to the names. */
	private final class Reader {

		private final MFrag mfrag;
		private final List<Token> tokens = new ArrayList<Token>();
		private int at;

		Reader(String text, MFrag mfrag) {
			this.mfrag = mfrag;
			for (Token token : tokens(text)) {
				// a variable or a node can be called "and"
				tokens.add(token.operator != null && Character.isLetter(token.text.charAt(0)) && isKnown(token.text)
						? new Token(token.text, token.start, null) : token);
			}
		}

		private boolean isKnown(String name) {
			return mfrag.getOrdinaryVariableByName(name) != null || commands.getModel().getDomainResidentNode(name) != null;
		}

		private Token next() {
			return tokens.get(at);
		}

		private boolean takes(Operator operator) {
			if (next().operator != operator) {
				return false;
			}
			at++;
			return true;
		}

		private Wrong wrong(Token token, String key, Object... parts) {
			return new Wrong(words.get(key, parts), token.start, token.end);
		}

		private Wrong wrong(Term term, String key, Object... parts) {
			return new Wrong(words.get(key, parts), term.start, term.end);
		}

		Term read() throws Wrong {
			Term all = whole();
			if (next().is(")")) {
				throw wrong(next(), "conditionNotOpened");
			}
			if (!next().text.isEmpty()) {
				throw wrong(next(), "conditionNoOperator", next().text);
			}
			return truth(all);
		}

		private Term whole() throws Wrong {
			Term left = implies();
			while (takes(Operator.IFF)) {
				left = both(Operator.IFF, truth(left), truth(implies()));
			}
			return left;
		}

		private Term implies() throws Wrong {
			Term left = or();
			return takes(Operator.IMPLIES) ? both(Operator.IMPLIES, truth(left), truth(implies())) : left;
		}

		private Term or() throws Wrong {
			Term left = and();
			while (takes(Operator.OR)) {
				left = both(Operator.OR, truth(left), truth(and()));
			}
			return left;
		}

		private Term and() throws Wrong {
			Term left = not();
			while (takes(Operator.AND)) {
				left = both(Operator.AND, truth(left), truth(not()));
			}
			return left;
		}

		private Term both(Operator operator, Term left, Term right) {
			Term term = new Term(left.start, right.end);
			term.operator = operator;
			term.parts.add(left);
			term.parts.add(right);
			return term;
		}

		private Term not() throws Wrong {
			Token first = next();
			if (takes(Operator.NOT)) {
				return over(Operator.NOT, first, Collections.emptyList(), truth(not()));
			}
			for (Operator quantifier : Arrays.asList(Operator.FOR_ALL, Operator.EXISTS)) {
				if (takes(quantifier)) {
					return over(quantifier, first, bound(quantifier), truth(not()));
				}
			}
			return equal();
		}

		private Term over(Operator operator, Token first, List<OrdinaryVariable> variables, Term part) {
			Term term = new Term(first.start, part.end);
			term.operator = operator;
			term.variables = variables;
			term.parts.add(part);
			return term;
		}

		/** The variables after &forall; or &exist;, which are the MFrag's own. */
		private List<OrdinaryVariable> bound(Operator quantifier) throws Wrong {
			if (!next().is("(")) {
				throw wrong(next(), "conditionBound", quantifier.sign);
			}
			at++;
			List<OrdinaryVariable> found = new ArrayList<OrdinaryVariable>();
			do {
				Token name = next();
				if (!name.isName()) {
					throw wrong(name, "conditionBound", quantifier.sign);
				}
				found.add(variable(name));
				at++;
			} while (takesComma());
			close();
			return found;
		}

		private boolean takesComma() {
			boolean comma = next().is(",");
			at += comma ? 1 : 0;
			return comma;
		}

		private void close() throws Wrong {
			if (!next().is(")")) {
				throw wrong(next(), "conditionNotClosed");
			}
			at++;
		}

		private OrdinaryVariable variable(Token name) throws Wrong {
			OrdinaryVariable variable = mfrag.getOrdinaryVariableByName(name.text);
			if (variable == null) {
				throw wrong(name, "conditionNoVariable", name.text);
			}
			return variable;
		}

		private Term equal() throws Wrong {
			Term left = term();
			if (!takes(Operator.EQUAL)) {
				return left;
			}
			Term right = term();
			if (next().operator == Operator.EQUAL) {
				throw wrong(next(), "conditionTwoEqual");
			}
			for (Term side : Arrays.asList(left, right)) {
				if (side.operator != null) {
					throw wrong(side, "conditionNotCompared");
				}
			}
			compare(left, right);
			compare(right, left);
			if (left.name != null) { // neither side says what the other one is
				throw unknown(left);
			}
			if (right.name != null) {
				throw unknown(right);
			}
			Type one = typeOf(left), other = typeOf(right);
			if (one != null && other != null && !entities.isWithin(one, other) && !entities.isWithin(other, one)) {
				throw wrong(right, "conditionOtherType", one, other);
			}
			return both(Operator.EQUAL, left, right);
		}

		/** Finds out what a name on one side is, and whether it can be equal to the other side. */
		private void compare(Term side, Term other) throws Wrong {
			if (side.node != null || other.node == null || NodeEdits.valuesOf(other.node) == NodeEdits.Values.ENTITIES) {
				return;
			}
			// a state can have the name of a variable or of an entity, and only the state can be a value of the node
			String name = side.name != null ? side.name : side.variable != null ? side.variable.getName() : side.entity.getName();
			for (StateLink state : other.node.getPossibleValueLinkList()) {
				if (state.getState().getName().equals(name)) {
					side.name = null;
					side.variable = null;
					side.entity = state.getState();
					return;
				}
			}
			throw wrong(side, "conditionNoState", name, other.node.getName());
		}

		/** @return the type of the entities that a side is one of; null if it isn't one */
		private Type typeOf(Term side) {
			if (side.variable != null) {
				return side.variable.getValueType();
			}
			if (side.node != null) {
				ObjectEntity type = NodeEdits.entityTypeOf(side.node);
				return type == null ? null : type.getType();
			}
			return side.entity instanceof ObjectEntityInstance ? ((ObjectEntityInstance) side.entity).getType() : null;
		}

		private Term term() throws Wrong {
			Token first = next();
			if (first.is("(")) {
				at++;
				Term inside = whole();
				close();
				Term same = new Term(first.start, tokens.get(at - 1).end); // the parentheses belong to the part
				same.operator = inside.operator;
				same.parts.addAll(inside.parts);
				same.variables = inside.variables;
				same.node = inside.node;
				same.variable = inside.variable;
				same.entity = inside.entity;
				same.name = inside.name;
				return same;
			}
			if (!first.isName()) {
				throw wrong(first, at == 0 ? "conditionBegin" : "conditionMissing", at == 0 ? "" : tokens.get(at - 1).text);
			}
			at++;
			return next().is("(") ? call(first) : name(first);
		}

		/** A name without arguments: a variable, a node that takes none, or an entity. */
		private Term name(Token name) throws Wrong {
			Term term = new Term(name.start, name.end);
			term.variable = mfrag.getOrdinaryVariableByName(name.text);
			if (term.variable == null) {
				ResidentNode node = commands.getModel().getDomainResidentNode(name.text);
				if (node != null && !node.getOrdinaryVariableList().isEmpty()) {
					throw wrong(name, "conditionNoArguments", callOf(node, mfrag));
				}
				term.node = node;
				term.entity = node == null ? entity(name.text) : null;
				term.name = node == null && term.entity == null ? name.text : null;
			}
			return term;
		}

		private Entity entity(String name) {
			for (ObjectEntityInstance one : commands.getModel().getObjectEntityContainer().getListEntityInstances()) {
				if (one.getName().equals(name)) {
					return one;
				}
			}
			return null;
		}

		/** A node with its arguments. */
		private Term call(Token name) throws Wrong {
			ResidentNode node = commands.getModel().getDomainResidentNode(name.text);
			if (node == null) {
				throw wrong(name, "conditionNoNode", name.text);
			}
			at++;
			List<OrdinaryVariable> wanted = node.getOrdinaryVariableList();
			List<OrdinaryVariable> found = new ArrayList<OrdinaryVariable>();
			if (!next().is(")") || !wanted.isEmpty()) {
				do {
					Token argument = next();
					if (found.size() == wanted.size()) {
						throw wrong(argument, "conditionTooMany", node.getName(), wanted.size());
					}
					Type type = wanted.get(found.size()).getValueType();
					if (!argument.isName() || argument.is("_")) { // the canvas shows an empty argument as _
						throw wrong(argument, "conditionNoArgument", found.size() + 1, node.getName(), type);
					}
					OrdinaryVariable variable = variable(argument);
					if (!entities.isWithin(variable.getValueType(), type)) {
						throw wrong(argument, "conditionArgumentType", found.size() + 1, node.getName(), type, variable.getName(),
								variable.getValueType());
					}
					found.add(variable);
					at++;
				} while (takesComma());
				if (found.size() < wanted.size() && next().is(")")) {
					throw wrong(next(), "conditionNoArgument", found.size() + 1, node.getName(), wanted.get(found.size()).getValueType());
				}
			}
			close();
			Term term = new Term(name.start, tokens.get(at - 1).end);
			term.node = node;
			term.variables = found;
			return term;
		}

		/** A part that has to be true or false: a comparison, a formula, or a node with these two values. */
		private Term truth(Term term) throws Wrong {
			if (term.name != null) {
				throw unknown(term);
			}
			if (term.node != null && NodeEdits.valuesOf(term.node) != NodeEdits.Values.TRUE_FALSE) {
				throw wrong(term, "conditionNotTrueFalse", term.node.getName());
			}
			if (term.variable != null || term.entity != null) {
				throw wrong(term, "conditionAlone", term.variable == null ? term.entity.getName() : term.variable.getName());
			}
			return term;
		}

		private Wrong unknown(Term term) {
			return wrong(term, "conditionUnknown", term.name);
		}
	}
}
