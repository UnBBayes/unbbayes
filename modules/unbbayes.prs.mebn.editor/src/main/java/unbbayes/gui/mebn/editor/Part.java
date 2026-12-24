package unbbayes.gui.mebn.editor;

import unbbayes.draw.CanvasPalette.MFragNode;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** What a part of a model is, and what the editor calls it. */
enum Part {
	MODEL("kindModel", null),
	MFRAG("kindMFrag", null),
	RESIDENT("kindResident", MFragNode.RESIDENT),
	INPUT("kindInput", MFragNode.INPUT),
	CONTEXT("kindContext", MFragNode.CONTEXT),
	VARIABLE("kindVariable", MFragNode.VARIABLE),
	ENTITY_TYPE("kindEntityType", null),
	ENTITY("kindEntity", null),
	/** A node type that a plug-in brings, or MEBN's own <i>Identity</i>. */
	OTHER("kindOther", null);

	/** The key of its name in the editor's words. */
	final String key;
	/** Its colours in the palette, or null for the neutral ones. */
	final MFragNode colours;

	Part(String key, MFragNode colours) {
		this.key = key;
		this.colours = colours;
	}

	/** @param element a model, an MFrag, a node, an entity type or an entity */
	static Part of(Object element) {
		if (element instanceof MFrag) {
			return MFRAG;
		}
		if (element instanceof InputNode) {
			return INPUT;
		}
		if (element instanceof ContextNode) {
			return CONTEXT;
		}
		if (element instanceof OrdinaryVariable) {
			return VARIABLE;
		}
		if (element instanceof ResidentNode) {
			return RESIDENT;
		}
		if (element instanceof ObjectEntity) {
			return ENTITY_TYPE;
		}
		if (element instanceof ObjectEntityInstance) {
			return ENTITY;
		}
		return element instanceof INode ? OTHER : MODEL;
	}

	/**
	 * A node's name with its arguments, <code>DangerToSelf(s, t)</code>; a context node's condition; a variable as
	 * <code>isA(s, Starship)</code>. It reads the model and changes nothing in it, unlike <code>updateLabel()</code>.
	 */
	static String label(Node node, Words words) {
		switch (of(node)) {
		case RESIDENT:
			ResidentNode resident = (ResidentNode) node;
			return resident.getName() + arguments(resident.getOrdinaryVariableList());
		case INPUT:
			InputNode input = (InputNode) node;
			ResidentNodePointer pointer = input.getResidentNodePointer();
			if (pointer != null && pointer.getResidentNode() != null) {
				return pointer.getResidentNode().getName() + arguments(pointer.getOrdinaryVariableList());
			}
			return input.getInputInstanceOf() == null ? words.get("inputUnset") : input.getName();
		case CONTEXT:
			ContextNode context = (ContextNode) node;
			String condition = context.getFormulaTree() == null ? "" : context.getFormulaTree().getFormulaViewText();
			return condition == null || condition.trim().isEmpty() ? words.get("contextUnset") : tidy(condition);
		case VARIABLE:
			OrdinaryVariable variable = (OrdinaryVariable) node;
			return "isA(" + variable.getName() + ", " + variable.getValueType() + ")";
		default:
			return node.getName();
		}
	}

	/** Takes the spaces inside parentheses out, and the parentheses around the whole: <code>( &not; ( s = st ) )</code> is <code>&not; (s = st)</code>. */
	static String tidy(String condition) {
		String shown = condition.trim().replaceAll("\\(\\s+", "(").replaceAll("\\s+\\)", ")").replaceAll(",(?=\\S)", ", ");
		return shown.startsWith("(") && closes(shown) == shown.length() - 1 ? tidy(shown.substring(1, shown.length() - 1))
				: shown;
	}

	/** @return where the parenthesis that begins the text is closed, or -1 */
	private static int closes(String text) {
		int open = 0;
		for (int i = 0; i < text.length(); i++) {
			open += text.charAt(i) == '(' ? 1 : text.charAt(i) == ')' ? -1 : 0;
			if (open == 0) {
				return i;
			}
		}
		return -1;
	}

	/** An argument that isn't set yet shows as an underscore. */
	private static String arguments(Iterable<OrdinaryVariable> variables) {
		StringBuilder shown = new StringBuilder();
		for (OrdinaryVariable variable : variables) {
			shown.append(shown.length() == 0 ? "" : ", ").append(variable == null ? "_" : variable.getName());
		}
		return "(" + shown + ")";
	}
}
