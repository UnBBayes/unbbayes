package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.prs.Node;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.StepOrder;

/**
 * What the inspector shows about an entity type or an entity (#2879). A type has its name, whether it is ordered, its entities
 * and the nodes that use it; an entity has its name, its type and how many observations name it. It stays while the same
 * element is shown, and {@link #refresh} reads the model again, so that what is being typed isn't lost.
 */
class EntityPanel extends TabPanel {

	private static final long serialVersionUID = 1L;

	/** Move the selected entity of an ordered type, in its list here and in the side bar. */
	static final KeyStroke UP = KeyStroke.getKeyStroke(KeyEvent.VK_UP, InputEvent.ALT_DOWN_MASK),
			DOWN = KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK);

	/** Used by: how many nodes show before <i>Show all</i>. */
	private static final int NODES = 3;
	/** Entities: how many show before <i>Show all</i>. */
	private static final int CHIPS = 24;
	/** An ordered type's list is this many rows high at most, and scrolls. */
	private static final int ROWS = 8;

	/** What the panel asks for besides the tree's commands. */
	interface Commands extends EntityTree.Commands {

		/** Shows a type or an entity, also in the side bar. */
		void show(Entity element);

		/** Shows a node on the canvas. */
		void show(Node node);

		/** Adds an entity. @return why not, in words; null if it was added */
		String createEntity(ObjectEntity type, String name);

		void setOrdered(ObjectEntity type, boolean ordered);
	}

	private final transient Entity element;
	private final Words words;
	private final transient Entities entities;
	private final transient Commands commands;
	private final NameField name;
	private final JLabel nameLabel = new JLabel();

	private final JCheckBox ordered = new JCheckBox();
	private final JTextArea orderedLine = Look.wrapped("");
	private final JLabel entitiesTitle = new JLabel();
	private final WrapRow chips = new WrapRow();
	private final DefaultListModel<ObjectEntityInstance> order = new DefaultListModel<ObjectEntityInstance>();
	private final JList<ObjectEntityInstance> list = new JList<ObjectEntityInstance>(order);
	private final JPanel listPart = new JPanel(new BorderLayout(0, UIScale.scale(6)));
	private final JTextArea noOrder = Look.wrapped("");
	private JButton up, down, remove;
	private final JTextArea none = Look.wrapped("");
	private final NameField newEntity;
	private final JLabel usersTitle = new JLabel();
	private final JPanel users = column();
	private final JTextArea facts = Look.wrapped("");
	private boolean allChips, allUsers;
	/** On while the list is filled. */
	private boolean quiet;

	EntityPanel(Entity element, Words words, Entities entities, Commands commands) {
		this.element = element;
		this.words = words;
		this.entities = entities;
		this.commands = commands;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setName("entityPanel");
		nameLabel.setText(words.get("name"));
		name = new NameField("entityName", words.get("name"), typed -> commands.rename(element, typed)).commitWhenLeft();
		nameLabel.setLabelFor(name.getField());
		newEntity = new NameField("newEntity", words.get("newEntityName"), this::create);
		newEntity.getField().putClientProperty("JTextField.placeholderText", words.get("newEntityName"));
		newEntity.setVisible(false);
		add(0, nameLabel);
		add(4, name);
		if (element instanceof ObjectEntity) {
			buildType((ObjectEntity) element);
		} else {
			buildEntity((ObjectEntityInstance) element);
		}
		applyTheme();
		refresh();
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		return column;
	}

	private void add(int above, JComponent part) {
		if (above > 0) {
			add(Box.createVerticalStrut(UIScale.scale(above)));
		}
		part.setAlignmentX(LEFT_ALIGNMENT);
		add(part);
	}

	private void buildType(ObjectEntity type) {
		ordered.setText(words.get("ordered"));
		ordered.setName("ordered");
		ordered.setOpaque(false);
		ordered.addActionListener(e -> commands.setOrdered(type, ordered.isSelected()));
		orderedLine.setText(words.get("orderedFixed"));
		orderedLine.setName("orderedLine");
		add(14, ordered);
		add(0, orderedLine);

		entitiesTitle.setText(words.get("tabEntities"));
		JButton more = Look.link("addEntityHere", words.get("addMore"));
		more.addActionListener(e -> askForEntity());
		JPanel head = new Line();
		head.add(entitiesTitle, BorderLayout.CENTER);
		head.add(more, BorderLayout.EAST);
		add(16, head);
		none.setText(words.get("entitiesNoneHere"));
		add(4, none);
		add(0, chips);
		buildList();
		add(0, listPart);
		add(6, newEntity);

		usersTitle.setText(words.get("usedBy"));
		add(16, usersTitle);
		add(4, users);
		JButton under = Look.button("addTypeUnder", words.get("addTypeUnder"), null);
		under.addActionListener(e -> commands.addType(type));
		// always on: when the model uses the type, the status line says why it stays
		JButton delete = Look.button("deleteType", words.get("menuDelete"), null);
		delete.addActionListener(e -> commands.delete(type));
		WrapRow buttons = new WrapRow();
		buttons.add(under);
		buttons.add(delete);
		add(18, buttons);
	}

	/** The entities of an ordered type, with the buttons and keys that move them. */
	private void buildList() {
		list.setName("entityOrder");
		list.getAccessibleContext().setAccessibleName(words.get("orderList"));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new DefaultListCellRenderer() {

			private static final long serialVersionUID = 1L;

			{
				putClientProperty("html.disable", Boolean.TRUE); // a name is text
			}

			@Override
			public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean selected, boolean focus) {
				return super.getListCellRendererComponent(of, ((ObjectEntityInstance) value).getName(), index, selected, focus);
			}
		});
		up = Look.button("moveUp", words.get("moveUp"), null);
		up.addActionListener(e -> move(true));
		down = Look.button("moveDown", words.get("moveDown"), null);
		down.addActionListener(e -> move(false));
		remove = Look.button("deleteEntity", words.get("menuDelete"), null);
		remove.addActionListener(e -> commands.delete(list.getSelectedValue()));
		onKey(UP, "moveUp", up);
		onKey(DOWN, "moveDown", down);
		onKey(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteEntity", remove);
		list.addListSelectionListener(e -> showListButtons());
		listPart.setOpaque(false);
		noOrder.setText(words.get("noOrder"));
		noOrder.setName("noOrder");
		listPart.add(noOrder, BorderLayout.NORTH);
		listPart.add(new JScrollPane(list), BorderLayout.CENTER);
		WrapRow buttons = new WrapRow();
		buttons.add(up);
		buttons.add(down);
		buttons.add(remove);
		listPart.add(buttons, BorderLayout.SOUTH);
	}

	private void onKey(KeyStroke key, String action, JButton button) {
		list.getInputMap().put(key, action);
		list.getActionMap().put(action, new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				button.doClick(0); // it does nothing while the button is off
			}
		});
	}

	private void move(boolean upwards) {
		commands.move(list.getSelectedValue(), upwards);
	}

	private void showListButtons() {
		if (!quiet) {
			int at = list.getSelectedIndex();
			up.setEnabled(at > 0);
			down.setEnabled(at >= 0 && at < order.size() - 1);
			remove.setEnabled(at >= 0);
		}
	}

	private void buildEntity(ObjectEntityInstance entity) {
		usersTitle.setText(words.get("entityOf"));
		add(16, usersTitle);
		add(4, users);
		facts.setName("entityFacts");
		add(16, facts);
		if (entity.getInstanceOf().isOrdereable()) {
			up = Look.button("moveUp", words.get("moveUp"), null);
			up.addActionListener(e -> commands.move(entity, true));
			down = Look.button("moveDown", words.get("moveDown"), null);
			down.addActionListener(e -> commands.move(entity, false));
			WrapRow buttons = new WrapRow();
			buttons.add(up);
			buttons.add(down);
			add(14, buttons);
		}
		remove = Look.button("deleteEntity", words.get("menuDelete"), null);
		remove.addActionListener(e -> commands.delete(entity));
		add(14, remove);
	}

	/** @return the type or the entity it shows */
	@Override
	Entity getElement() {
		return element;
	}

	@Override
	final void refresh() {
		name.refresh(element.getName());
		if (element instanceof ObjectEntity) {
			refreshType((ObjectEntity) element);
		} else {
			refreshEntity((ObjectEntityInstance) element);
		}
		tellRefreshed();
		revalidate();
		repaint();
	}

	private void refreshType(ObjectEntity type) {
		List<ObjectEntityInstance> all = entities.entitiesOf(type);
		boolean hasOrder = type.isOrdereable();
		ordered.setSelected(hasOrder);
		ordered.setEnabled(all.isEmpty());
		orderedLine.setVisible(!all.isEmpty());
		ordered.getAccessibleContext().setAccessibleDescription(all.isEmpty() ? null : orderedLine.getText());
		none.setVisible(all.isEmpty());
		chips.setVisible(!all.isEmpty() && !hasOrder);
		listPart.setVisible(!all.isEmpty() && hasOrder);
		noOrder.setVisible(StepOrder.isMissing(type));
		if (hasOrder) {
			fillList(all);
		} else {
			fillChips(all);
		}
		List<Node> nodes = entities.usersOf(type, false);
		users.removeAll();
		int shown = allUsers || nodes.size() <= NODES + 1 ? nodes.size() : NODES; // "Show all 4" would hide only one
		for (Node node : nodes.subList(0, shown)) {
			JButton row = Pause.stays(Look.row("user", new PartIcon(Part.of(node)), Part.label(node, words)));
			row.addActionListener(e -> commands.show(node));
			users.add(row);
		}
		if (shown < nodes.size()) {
			JButton rest = Pause.stays(Look.link("allUsers", words.get("showAll", nodes.size())));
			rest.addActionListener(e -> {
				allUsers = true;
				refresh();
				users.getComponent(NODES).requestFocusInWindow(); // the button that was pressed is gone
			});
			users.add(rest);
		}
		if (nodes.isEmpty()) {
			JTextArea nobody = Look.wrapped(words.get("usedByNone"));
			nobody.setAlignmentX(LEFT_ALIGNMENT);
			Look.theme(nobody, Font.PLAIN, 0, true);
			users.add(nobody);
		}
	}

	private void fillChips(List<ObjectEntityInstance> all) {
		chips.removeAll();
		int shown = allChips || all.size() <= CHIPS + 1 ? all.size() : CHIPS;
		for (ObjectEntityInstance entity : all.subList(0, shown)) {
			JButton chip = Pause.stays(Look.chip("entity", entity.getName()));
			chip.addActionListener(e -> commands.show(entity));
			chips.add(chip);
		}
		if (shown < all.size()) {
			JButton rest = Pause.stays(Look.link("allEntities", words.get("showAll", all.size())));
			rest.addActionListener(e -> {
				allChips = true;
				refresh();
				chips.getComponent(CHIPS).requestFocusInWindow(); // the button that was pressed is gone
			});
			chips.add(rest);
		}
	}

	private void fillList(List<ObjectEntityInstance> all) {
		ObjectEntityInstance selected = list.getSelectedValue();
		int at = list.getSelectedIndex();
		quiet = true;
		order.clear();
		all.forEach(order::addElement);
		list.setVisibleRowCount(Math.min(ROWS, all.size()));
		if (selected != null && !all.isEmpty()) { // a deleted one gives the selection to the next
			int now = all.indexOf(selected);
			list.setSelectedIndex(now >= 0 ? now : Math.min(at, all.size() - 1));
			list.ensureIndexIsVisible(list.getSelectedIndex());
		}
		quiet = false;
		showListButtons();
	}

	private void refreshEntity(ObjectEntityInstance entity) {
		ObjectEntity type = entity.getInstanceOf();
		users.removeAll();
		JButton row = Pause.stays(Look.row("typeOfEntity", new PartIcon(Part.ENTITY_TYPE), type.getName()));
		row.addActionListener(e -> commands.show(type));
		users.add(row);
		int observations = entities.observationsOf(entity);
		facts.setText(observations == 0 ? words.get("entityFactsNone") : words.count("entityFacts", observations));
		if (type.isOrdereable()) {
			List<ObjectEntityInstance> all = entities.entitiesOf(type);
			int at = all.indexOf(entity);
			up.setEnabled(at > 0);
			down.setEnabled(at >= 0 && at < all.size() - 1);
		}
	}

	/** Shows the field for a new entity's name, with the focus in it. */
	void askForEntity() {
		newEntity.setVisible(true);
		newEntity.setShown("");
		revalidate();
		newEntity.getField().requestFocusInWindow();
	}

	/** Adds an entity, and empties the field for the next one. */
	private String create(String typed) {
		String problem = commands.createEntity((ObjectEntity) element, typed);
		if (problem == null) {
			newEntity.setShown("");
		}
		return problem;
	}

	/** The field for a new entity's name, for the focus and for tests. */
	NameField getNewEntity() {
		return newEntity;
	}

	/** A title with something at the right edge; as high as they are. */
	private static class Line extends JPanel {

		private static final long serialVersionUID = 1L;

		Line() {
			super(new BorderLayout());
			setOpaque(false);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (facts != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		Look.theme(nameLabel, Font.PLAIN, -1, true);
		Look.theme(orderedLine, Font.PLAIN, -1, true);
		Look.theme(noOrder, Font.PLAIN, 0, true);
		Look.theme(entitiesTitle, Font.BOLD, 0, false);
		Look.theme(usersTitle, Font.BOLD, 0, false);
		Look.theme(none, Font.PLAIN, 0, true);
		Look.theme(facts, Font.PLAIN, 0, true);
	}
}
