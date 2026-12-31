package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Font;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.mebn.editor.NodeEdits.Values;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.StateLink;

/** <b>Values</b> in the inspector (#2878, #4151): what kind of values a resident node has, and its states or its limits. */
class StatesPage extends PartPanel {

	private static final long serialVersionUID = 1L;

	private final transient ResidentNode node;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final Map<Values, JRadioButton> kinds = new EnumMap<Values, JRadioButton>(Values.class);
	private final Choice<ObjectEntity> type;
	private final JPanel list = column();
	private final JComponent statesTitle;
	private final JButton existing;
	private final Choice<CategoricalStateEntity> others;
	private final JPanel newState = line();
	private final NameField field;
	private final NumberForm number;
	/** The state that is open, to show <i>Globally exclusive</i>. */
	private transient Entity opened;
	/** The user wants the entities of a type, and hasn't said which one yet. */
	private boolean choosingType;

	StatesPage(ResidentNode node, Words words, NodeEdits edits, PartHost host, Runnable back) {
		super(node, words);
		this.node = node;
		this.edits = edits;
		this.host = host;
		setName("statesPage");
		add(0, back(back));
		add(12, title(words.get("values"), null));
		ButtonGroup group = new ButtonGroup();
		for (Values kind : Values.values()) {
			JRadioButton button = new JRadioButton(words.get("values" + kind));
			button.setName("values" + kind);
			button.setOpaque(false);
			button.addActionListener(e -> choose(kind));
			group.add(button);
			kinds.put(kind, button);
			add(kind.ordinal() == 0 ? 4 : 0, button);
		}
		type = new Choice<ObjectEntity>("valuesType", words.get("valuesType"),
				one -> one == null ? words.get("valuesType") : one.getName());
		type.onChoice(this::chooseType);
		add(4, type);
		number = new NumberForm(node, words, edits.getNumbers(), host);
		add(0, number);

		existing = Look.link("chooseExisting", words.get("chooseExisting"));
		others = new Choice<CategoricalStateEntity>("existingState", words.get("chooseExisting"),
				one -> one == null ? words.get("chooseExisting") : one.getName());
		others.setVisible(false);
		others.onChoice(this::addExisting);
		existing.addActionListener(e -> {
			others.setVisible(!others.isVisible());
			revalidate();
			if (others.isVisible()) {
				others.requestFocusInWindow();
			}
		});
		statesTitle = title(words.get("states"), existing);
		add(16, statesTitle);
		add(2, others);
		add(6, list);
		field = new NameField("newState", words.get("newState"), this::addState);
		field.getField().putClientProperty("JTextField.placeholderText", words.get("newState"));
		JButton add = Look.button("addState", words.get("add"), null);
		add.addActionListener(e -> field.commit());
		JPanel right = new JPanel(new BorderLayout()); // so that a reason below the field doesn't stretch the button
		right.setOpaque(false);
		right.add(add, BorderLayout.NORTH);
		newState.add(field, BorderLayout.CENTER);
		newState.add(right, BorderLayout.EAST);
		add(12, newState); // the field has 2 px of its own around it
		refresh();
	}

	@Override
	String getTitleKey() {
		return "values";
	}

	@Override
	final void refresh() {
		boolean isNumber = NodeEdits.isNumber(node);
		statesTitle.setVisible(!isNumber);
		number.setVisible(isNumber && !choosingType);
		number.refresh();
		Values kind = NodeEdits.valuesOf(node);
		if (kind == Values.ENTITIES && NodeEdits.entityTypeOf(node) != null) {
			choosingType = false;
		}
		kinds.get(choosingType ? Values.ENTITIES : kind).setSelected(true);
		type.setVisible(choosingType || kind == Values.ENTITIES);
		type.show(edits.types(), NodeEdits.entityTypeOf(node));
		boolean own = kind == Values.LIST && !choosingType;
		List<CategoricalStateEntity> offered = own ? edits.statesElsewhere(node) : Collections.emptyList();
		existing.setVisible(own);
		existing.setEnabled(!offered.isEmpty());
		existing.setToolTipText(offered.isEmpty() ? words.get("noStatesElsewhere") : null);
		others.show(offered, null);
		others.setVisible(others.isVisible() && !offered.isEmpty());
		newState.setVisible(own);
		list.removeAll();
		if (choosingType) { // the states below aren't the entities of a type
			addTo(list, 0, note("valuesTypeLine", words.get(isNumber ? "valuesTypeNumber" : "valuesTypeLine")));
		}
		for (StateLink state : node.getPossibleValueLinkList()) {
			addTo(list, list.getComponentCount() == 0 ? 0 : 5, state(state, own));
		}
		if (node.getPossibleValueLinkList().isEmpty() && !isNumber) {
			addTo(list, 0, note("statesNone", words.get("noStates")));
		}
		list.revalidate();
		list.repaint();
	}

	/** A box with the state's name, which opens it, and <i>Remove</i>. */
	private JPanel state(StateLink state, boolean canRemove) {
		String name = state.getState().getName();
		boolean open = state.getState() == opened;
		JPanel box = new Box(open);
		box.setName("state");
		JPanel head = line();
		JButton opens = Look.row("openState", null, name);
		opens.setFont(opens.getFont().deriveFont(Font.BOLD));
		opens.getAccessibleContext().setAccessibleDescription(words.get(open ? "stateCloses" : "stateOpens"));
		opens.addActionListener(e -> {
			opened = open ? null : state.getState();
			refresh();
			focusOn("openState", node.getPossibleValueLinkList().indexOf(state)); // the button that was pressed is gone
		});
		head.add(opens, BorderLayout.CENTER);
		if (canRemove) {
			JButton remove = Look.link("removeState", words.get("remove"));
			remove.getAccessibleContext().setAccessibleName(words.get("removeSpoken", name));
			remove.addActionListener(e -> host.editStates(node, edits.questionBeforeRemoving(node, state), words.get("remove"),
					() -> edits.removeState(node, state), () -> words.get("stateRemoved", name, node.getName())));
			head.add(remove, BorderLayout.EAST);
		}
		box.add(head, BorderLayout.NORTH);
		if (open) {
			JCheckBox exclusive = new JCheckBox(words.get("exclusive"), state.isGloballyExclusive());
			exclusive.setName("exclusive");
			exclusive.setOpaque(false);
			exclusive.getAccessibleContext().setAccessibleDescription(words.get("exclusiveLine"));
			exclusive.addActionListener(e -> {
				boolean on = exclusive.isSelected();
				if (!host.editStates(node, null, null, () -> state.setGloballyExclusive(on),
						() -> words.get(on ? "exclusiveOn" : "exclusiveOff", name))) {
					refresh();
				}
			});
			JPanel more = column();
			more.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(3), 0, 0)); // under the name, which is a button
			addTo(more, 2, exclusive);
			addTo(more, 0, note("exclusiveLine", words.get("exclusiveLine")));
			box.add(more, BorderLayout.CENTER);
		}
		return box;
	}

	private void choose(Values kind) {
		if (kind == Values.ENTITIES) {
			choosingType = NodeEdits.valuesOf(node) != Values.ENTITIES;
			refresh();
			type.requestFocusInWindow();
			return;
		}
		choosingType = false;
		if (kind == NodeEdits.valuesOf(node) || !change(kind, null)) {
			refresh();
		}
	}

	private void chooseType() {
		ObjectEntity chosen = type.getChosen();
		if (chosen != null && chosen != NodeEdits.entityTypeOf(node) && !change(Values.ENTITIES, chosen)) {
			choosingType = false;
			refresh();
		}
	}

	private boolean change(Values kind, ObjectEntity chosen) {
		if (kind == Values.NUMBER) {
			return host.editNode(node, words.get("stepValues", node.getName()), edits.getNumbers().questionBeforeNumber(node),
					() -> edits.setValues(node, kind, null), words.get("numberNow", node.getName()));
		}
		if (NodeEdits.isNumber(node)) {
			return host.editNode(node, words.get("stepValues", node.getName()), edits.getNumbers().questionBeforeStates(node),
					() -> edits.setValues(node, kind, chosen), nowHas(kind, chosen));
		}
		return host.editStates(node, edits.questionBeforeChanging(node), words.get("change"), () -> edits.setValues(node, kind, chosen),
				() -> nowHas(kind, chosen));
	}

	private String nowHas(Values kind, ObjectEntity chosen) {
		return kind == Values.ENTITIES ? words.get("valuesNowEntities", node.getName(), chosen.getName())
				: words.get(kind == Values.LIST ? "valuesNowList" : "valuesNowTrueFalse", node.getName());
	}

	private void addExisting() {
		CategoricalStateEntity chosen = others.getChosen();
		if (chosen != null && !host.editStates(node, null, null, () -> edits.addState(node, chosen),
				() -> words.get("stateAdded", chosen.getName(), node.getName()))) {
			refresh();
		}
	}

	/** Adds a state, and empties the field for the next one. */
	private String addState(String name) {
		String[] problem = {null};
		if (host.editStates(node, null, null, () -> problem[0] = edits.addState(node, name),
				() -> problem[0] == null ? words.get("stateAdded", name, node.getName()) : null) && problem[0] == null) {
			field.setShown("");
		}
		return problem[0];
	}
}
