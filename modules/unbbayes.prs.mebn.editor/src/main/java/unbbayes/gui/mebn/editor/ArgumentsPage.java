package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Font;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;

import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;

/** <b>Arguments › Edit…</b> in the inspector (#2878): adds, removes and moves a resident node's arguments, and its aliases for other types. */
class ArgumentsPage extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final transient ResidentNode node;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final JPanel arguments = column();
	private final Choice<OrdinaryVariable> more;
	private final JPanel aliasPart = column();
	private final JPanel aliases = column();
	private final Choice<ResidentNode> moreAliases;

	ArgumentsPage(ResidentNode node, Words words, NodeEdits edits, PartHost host, Runnable back) {
		super(node, words);
		this.node = node;
		this.edits = edits;
		this.host = host;
		setName("argumentsPage");
		more = new Choice<OrdinaryVariable>("addArgument", words.get("addArgument"),
				one -> one == null ? words.get("addArgument") : one.getName() + " \u00b7 " + one.getValueType());
		more.onChoice(this::addArgument);
		moreAliases = new Choice<ResidentNode>("addAlias", words.get("addAlias"),
				one -> one == null ? words.get("addAlias") : Part.label(one, words));
		moreAliases.onChoice(this::addAlias);
		add(0, back(back));
		add(12, note("argumentsLine", words.get("argumentsLine")));
		add(8, arguments);
		add(12, more); // the field has 2 px of its own around it
		addTo(aliasPart, 18, title(words.get("aliases"), null));
		addTo(aliasPart, 2, note("aliasesLine", words.get("aliasesLine")));
		addTo(aliasPart, 6, aliases);
		addTo(aliasPart, 6, moreAliases); // after the 6 px of the last alias
		add(0, aliasPart);
		refresh();
	}

	@Override
	String getTitleKey() {
		return "arguments";
	}

	@Override
	final void refresh() {
		arguments.removeAll();
		List<OrdinaryVariable> all = node.getOrdinaryVariableList();
		for (int i = 0; i < all.size(); i++) {
			addTo(arguments, i == 0 ? 0 : 6, argument(all.get(i), i, all.size()));
		}
		if (all.isEmpty()) {
			addTo(arguments, 0, note("argumentsNone", words.get("argumentsNone")));
		}
		List<OrdinaryVariable> left = edits.variablesLeft(node);
		more.show(left, null);
		more.setEnabled(!left.isEmpty());
		more.setToolTipText(left.isEmpty() ? words.get("noVariablesLeft") : null);

		List<ResidentNode> known = NodeEdits.aliasesOf(node);
		aliasPart.setVisible(host.allowsAliases() || !known.isEmpty());
		aliases.removeAll();
		for (ResidentNode alias : known) {
			JPanel row = new Box(false);
			row.add(new Text(Part.label(alias, words), Font.BOLD, 0, false), BorderLayout.CENTER);
			JButton remove = Look.link("removeAlias", words.get("remove"));
			remove.getAccessibleContext().setAccessibleName(words.get("removeSpoken", alias.getName()));
			remove.addActionListener(e -> host.editKept(node, "stepAliases", () -> node.removeEquivalentNode(alias),
					words.get("aliasRemoved", alias.getName(), node.getName())));
			row.add(remove, BorderLayout.EAST);
			addTo(aliases, 0, row);
			addTo(aliases, 6, column());
		}
		List<ResidentNode> others = edits.aliasesFor(node);
		moreAliases.show(others, null);
		moreAliases.setEnabled(!others.isEmpty());
	}

	/** A box with the variable, its type, <i>Remove</i>, and the links that move it. */
	private JPanel argument(OrdinaryVariable variable, int at, int count) {
		JPanel box = new Box(false);
		box.setName("argument");
		JPanel head = line();
		head.add(new Text(variable.getName(), Font.BOLD, 0, false), BorderLayout.WEST);
		head.add(new Text(String.valueOf(variable.getValueType()), Font.PLAIN, 0, true), BorderLayout.CENTER);
		JButton remove = Look.link("removeArgument", words.get("remove"));
		remove.getAccessibleContext().setAccessibleName(words.get("removeSpoken", variable.getName()));
		remove.addActionListener(e -> host.editKept(node, "stepArguments", edits.questionBeforeRemoving(node, variable), words.get("remove"),
				() -> edits.removeArgument(node, variable), words.get("argumentRemoved", variable.getName(), node.getName())));
		head.add(remove, BorderLayout.EAST);
		box.add(head, BorderLayout.NORTH);
		if (count > 1) {
			WrapRow moves = new WrapRow();
			moves.add(move("moveUp", variable, at, at - 1, at > 0));
			moves.add(move("moveDown", variable, at, at + 1, at < count - 1));
			box.add(moves, BorderLayout.CENTER);
		}
		return box;
	}

	private JButton move(String key, OrdinaryVariable variable, int from, int to, boolean can) {
		JButton move = Look.link(key, words.get(key));
		move.setEnabled(can);
		move.getAccessibleContext().setAccessibleName(words.get(key) + ": " + variable.getName());
		move.addActionListener(e -> host.editKept(node, "stepArguments", () -> node.moveArgument(from, to),
				words.get("argumentMoved", variable.getName(), to + 1, node.getOrdinaryVariableList().size())));
		return move;
	}

	private void addArgument() {
		OrdinaryVariable chosen = more.getChosen();
		if (chosen != null && !host.editKept(node, "stepArguments", edits.questionBeforeAdding(node, chosen), words.get("add"),
				() -> edits.addArgument(node, chosen), words.get("argumentAdded", chosen.getName(), node.getName()))) {
			refresh();
		}
	}

	private void addAlias() {
		ResidentNode chosen = moreAliases.getChosen();
		if (chosen != null && !host.editKept(node, "stepAliases", () -> node.addEquivalentNode(chosen),
				words.get("aliasAdded", chosen.getName(), node.getName()))) {
			refresh();
		}
	}
}
