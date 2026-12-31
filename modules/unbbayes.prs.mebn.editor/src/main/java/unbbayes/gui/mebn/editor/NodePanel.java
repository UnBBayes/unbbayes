package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.StateLink;

/** The first page of the inspector about the model, an MFrag or one of MEBN's own nodes (#2878). {@link PartPages} shows it. */
class NodePanel extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final transient PartPages pages;
	private final Part part;
	private final NameField name;
	/** Of a context node, else null. It stays when the facts are made again, because one types in it. */
	private final ConditionPanel condition;
	private final JPanel facts = column();
	private final Appearance appearance;
	/** The plug-ins' notes, on the model's page; else null. */
	private final ModelNotesBox notes;
	private final Description description;

	/** @param plugin the panel that a plug-in has for the node, or null */
	NodePanel(Object element, Words words, NodeEdits edits, PartHost host, PartPages pages, JComponent plugin) {
		super(element, words);
		this.edits = edits;
		this.host = host;
		this.pages = pages;
		part = Part.of(element);
		setName("nodePanel");
		boolean named = part != Part.INPUT && part != Part.CONTEXT; // those are named by what they say
		if (named) {
			name = new NameField("nodeName", words.get("name"), typed -> host.rename(element, typed)).commitWhenLeft();
			Text label = new Text(words.get("name"), Font.PLAIN, -1, true);
			label.setLabelFor(name.getField());
			add(0, label);
			add(4, name);
		} else {
			name = null;
		}
		condition = part == Part.CONTEXT
				? new ConditionPanel((ContextNode) element, words, edits, edits.getConditions(), host) : null;
		if (condition != null) {
			add(0, condition);
		}
		add(0, facts);
		notes = plugin instanceof ModelNotesBox ? (ModelNotesBox) plugin : null;
		if (plugin != null) {
			add(16, Pause.stays(plugin)); // it hears of the pause, and knows what it can still show
		}
		if (element instanceof Node) {
			appearance = new Appearance(Collections.singletonList((Node) element), words, host);
			add(18, appearance);
		} else {
			appearance = null;
		}
		add(18, title(words.get("description"), null));
		description = new Description(words.get("description"),
				words.get(part == Part.MODEL ? "descriptionModel" : part == Part.MFRAG ? "descriptionMFrag" : "descriptionNode"),
				text -> host.describe(element, text), host::described);
		add(6, description);
		refresh();
	}

	Appearance getAppearance() {
		return appearance;
	}

	@Override
	final void refresh() {
		if (name != null) {
			name.refresh(RenameField.nameOf(getElement()));
		}
		facts.removeAll();
		switch (part) {
		case RESIDENT:
			showResident((ResidentNode) getElement());
			break;
		case INPUT:
			showInput((InputNode) getElement());
			break;
		case CONTEXT:
			condition.refresh();
			break;
		case VARIABLE:
			showVariable((OrdinaryVariable) getElement());
			break;
		default: // a model or an MFrag has only a name and a description
		}
		if (notes != null) {
			notes.refresh();
		}
		if (appearance != null) {
			appearance.refresh();
		}
		description.refresh(EditorController.getDescription(getElement()));
		host.filled();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (description != null) { // null while JPanel's constructor calls this
			refresh();
		}
	}

	private JButton link(String key, String word, String about, Runnable action) {
		JButton link = Look.link(key, words.get(word));
		link.getAccessibleContext().setAccessibleName(words.get(word) + " " + about);
		link.addActionListener(e -> action.run());
		return link;
	}

	private void showResident(ResidentNode node) {
		String arguments = words.get("arguments"), states = words.get("states");
		addTo(facts, 18, title(arguments, link("editArguments", "editMore", arguments, () -> pages.open(ArgumentsPage::new, node))));
		if (node.getOrdinaryVariableList().isEmpty()) {
			addTo(facts, 2, note("argumentsNone", words.get("argumentsNone")));
		} else {
			JPanel rows = table();
			int row = 0;
			for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
				addRow(rows, row++, new Text(argument.getName(), Font.PLAIN, 0, false),
						new Text(String.valueOf(argument.getValueType()), Font.PLAIN, 0, true));
			}
			addTo(facts, 4, rows);
		}

		boolean isNumber = NodeEdits.isNumber(node);
		if (isNumber) {
			states = words.get("values");
		}
		String about = states;
		addTo(facts, 18, title(states, link("editStates", "editMore", about, () -> pages.open(StatesPage::new, node))));
		if (isNumber) {
			addTo(facts, 2, note("statesNumber", node.getNumber() == null ? NodeEdits.numberOf(node, words)
					: words.get("number", NodeEdits.numberOf(node, words))));
		} else if (node.getPossibleValueLinkList().isEmpty()) {
			addTo(facts, 2, note("statesNone", words.get("noStates")));
		} else if (NodeEdits.valuesOf(node) == NodeEdits.Values.ENTITIES) {
			addTo(facts, 2, note("statesEntities", words.get("statesEntities", NodeEdits.entityTypeOf(node))));
		} else {
			WrapRow chips = new WrapRow();
			for (StateLink state : node.getPossibleValueLinkList()) {
				JButton chip = Look.chip("stateChip", state.getState().getName());
				chip.putClientProperty("JComponent.minimumWidth", 0); // states have short names
				chip.addActionListener(e -> pages.open(StatesPage::new, node));
				chips.add(chip);
			}
			addTo(facts, 6, chips);
		}

		addTo(facts, 18, title(words.get("dependsOn"), null));
		List<INode> parents = node.getParentNodes();
		for (INode parent : parents) {
			JButton row = Pause.stays(Look.row("parent", PartIcon.of(parent), Part.label((Node) parent, words)));
			row.addActionListener(e -> host.show((Node) parent));
			addTo(facts, 2, row);
		}
		if (parents.isEmpty()) {
			addTo(facts, 2, note("dependsOnNone", words.get("dependsOnNone")));
		}
		List<Node> others = edits.parentsFor(node);
		if (!others.isEmpty()) {
			Choice<Node> more = new Choice<Node>("addParent", words.get("addParent"),
					one -> one == null ? words.get("addParent") : Part.label(one, words));
			more.show(others, null);
			more.onChoice(() -> {
				if (more.getSelectedIndex() >= 0) { // by place, because two nodes that say the same are equal
					host.addParent(others.get(more.getSelectedIndex()), node);
				}
			});
			addTo(facts, 6, more);
		}

		addTo(facts, 18, title(words.get(isNumber ? "distribution" : "probabilityTable"), null));
		int cases = NodeEdits.casesOf(node);
		String shape = isNumber ? NumberEdits.shapeOf(node, words) : null;
		addTo(facts, 2, note("tableFacts", cases == 0 ? words.get(isNumber ? "tableNoneNumber" : "tableNone") : TableCheck.isRefused(node, words) ? words.get("tableWithError")
				: cases < 0 ? words.get("tableByPlugin") // another language
				: shape == null ? words.count("tableCases", cases) : cases == 1 ? shape : words.get("shapeInCases", shape, cases)));
		JButton table = Look.button("editTable", words.get(isNumber ? "editDistribution" : "editTable"), null);
		table.addActionListener(e -> host.openTable(node));
		addTo(facts, 8, table);
		if (node.getNumber() != null) {
			String accuracy = words.get("accuracy");
			addTo(facts, 18, title(accuracy, link("editAccuracy", "changeMore", accuracy, () -> pages.open(AccuracyPage::new, node))));
			addTo(facts, 2, note("accuracyFacts", words.count("calculationSteps", node.getNumber().getWantedBins())));
		}
	}

	private void showInput(InputNode node) {
		String copies = words.get("copies");
		addTo(facts, 0, title(copies, link("chooseCopied", "chooseMore", copies, () -> pages.open(CopiesPage::new, node))));
		ResidentNode home = MFragNodeShape.homeOf(node);
		if (home == null) {
			addTo(facts, 2, note("copiesNone", words.get("copiesNone")));
			return;
		}
		addTo(facts, 4, new Text(home.getName(), Font.PLAIN, 0, false));
		addTo(facts, 0, note("copiedFrom", words.get("from", home.getMFrag().getName())));
		JButton go = Pause.stays(Look.button("openHome", words.get("openHome", home.getMFrag().getName()), null));
		go.addActionListener(e -> host.show(home));
		addTo(facts, 8, go);
		ResidentNodePointer pointer = node.getResidentNodePointer();
		List<OrdinaryVariable> wanted = home.getOrdinaryVariableList();
		if (pointer == null || wanted.isEmpty()) {
			return;
		}
		addTo(facts, 18, title(words.get("arguments"), null));
		JPanel rows = table();
		for (int i = 0; i < wanted.size() && i < pointer.getNumberArguments(); i++) {
			int at = i;
			OrdinaryVariable now = pointer.getArgument(i);
			List<OrdinaryVariable> fitting = edits.variablesFor(node, i);
			if (now != null && fitting.stream().noneMatch(one -> one == now)) {
				fitting.add(0, now); // a file can have one that doesn't fit: show what is there
			}
			String type = String.valueOf(wanted.get(i).getValueType());
			Choice<OrdinaryVariable> choice = new Choice<OrdinaryVariable>("inputArgument", type,
					one -> one == null ? words.get("chooseVariable") : one.getName());
			choice.show(fitting, now);
			choice.setEnabled(!fitting.isEmpty());
			choice.setToolTipText(fitting.isEmpty() ? words.get("noVariableOfType", type) : null);
			choice.onChoice(() -> {
				OrdinaryVariable chosen = choice.getChosen();
				if (chosen != null && !host.editKept(node, words.get("stepInput", node.getName()), () -> edits.setArgument(node, at, chosen),
						words.get("argumentSet", Part.label(node, words)))) {
					refresh();
				}
			});
			Text label = new Text(type, Font.PLAIN, 0, true);
			label.setLabelFor(choice);
			addRow(rows, i, label, choice);
		}
		addTo(facts, 4, rows);
	}

	private void showVariable(OrdinaryVariable variable) {
		Text label = new Text(words.get("type"), Font.PLAIN, -1, true);
		addTo(facts, 14, label);
		Choice<ObjectEntity> type = new Choice<ObjectEntity>("variableType", words.get("type"),
				one -> one == null ? "" : one.getName());
		label.setLabelFor(type);
		List<ObjectEntity> types = edits.types();
		type.show(types, types.stream().filter(one -> one.getType() == variable.getValueType()).findFirst().orElse(null));
		type.onChoice(() -> {
			ObjectEntity chosen = type.getChosen();
			if (chosen != null && chosen.getType() != variable.getValueType()
					&& !host.edit(edits.questionBeforeChanging(variable), words.get("change"), () -> edits.setType(variable, chosen),
							words.get("typeChanged", variable.getName(), chosen.getName()))) {
				refresh();
			}
		});
		addTo(facts, 4, type);
	}

	/** Rows of a word and what belongs to it, with the second column aligned. */
	private static JPanel table() {
		JPanel table = new JPanel(new GridBagLayout()) {

			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		table.setOpaque(false);
		return table;
	}

	private static void addRow(JPanel table, int row, JComponent first, JComponent second) {
		GridBagConstraints at = new GridBagConstraints();
		at.gridy = row;
		at.anchor = GridBagConstraints.LINE_START;
		at.fill = GridBagConstraints.HORIZONTAL;
		at.insets = new Insets(UIScale.scale(2), 0, UIScale.scale(2), UIScale.scale(16));
		table.add(first, at);
		at.weightx = 1;
		at.insets = new Insets(UIScale.scale(2), 0, UIScale.scale(2), 0);
		table.add(second, at);
	}
}
