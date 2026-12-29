package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unbbayes.gui.ExampleLibrary.Example;
import unbbayes.gui.ExampleLibrary.Group;

/**
 * File &gt; Open Example (#2905): the examples installed with UnBBayes and its plug-ins, one group for each, with a search.
 * Without any example it says so and offers the gallery. It only chooses; the main window opens the example as a copy.
 */
class OpenExampleDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private final transient ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private final transient List<Group> groups;
	private final transient Consumer<Example> opener;

	/** The rows: a {@link Group} is a heading, which cannot be selected; an {@link Example} can. */
	private final DefaultListModel<Object> rows = new DefaultListModel<Object>();
	private final JList<Object> list = new JList<Object>(rows);
	private final JTextField search = new JTextField();
	private final JLabel name = new JLabel(" ");
	private final JTextArea description = new JTextArea();
	private final JLabel fileName = new JLabel(" ");
	private final JButton openButton = new JButton();

	/**
	 * @param owner the main window
	 * @param groups the examples, in the order to show; a group without examples is left out
	 * @param opener receives the example the user chose, after this window closes
	 * @param gallery opens the gallery, offered when there are no examples
	 */
	OpenExampleDialog(Frame owner, List<Group> groups, Consumer<Example> opener, Runnable gallery) {
		super(owner, true);
		this.groups = new ArrayList<Group>();
		for (Group group : groups) {
			if (!group.getExamples().isEmpty()) {
				this.groups.add(group);
			}
		}
		this.opener = opener;
		setTitle(resource.getString("exampleTitle"));
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		JPanel root = new JPanel(new BorderLayout(12, 12));
		root.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
		JButton cancel = new JButton(resource.getString("galleryCancel"));
		cancel.addActionListener(e -> dispose());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		buttons.add(cancel);
		buttons.add(openButton);
		JPanel foot = new JPanel(new BorderLayout(12, 0));
		foot.add(buttons, BorderLayout.EAST);
		root.add(foot, BorderLayout.SOUTH);
		if (this.groups.isEmpty()) {
			buildEmpty(root, gallery);
		} else {
			foot.add(muted(new JLabel(resource.getString("exampleCopyNote"))), BorderLayout.WEST);
			buildList(root);
		}
		setContentPane(root);
		getRootPane().setDefaultButton(openButton);
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);
		pack();
		setMinimumSize(getSize());
		setLocationRelativeTo(owner);
	}

	private void buildEmpty(JPanel root, Runnable gallery) {
		JLabel title = strong(new JLabel(resource.getString("exampleNoneTitle")));
		JTextArea text = wrapped(new JTextArea(resource.getString("exampleNoneText"), 3, 38));
		text.getAccessibleContext().setAccessibleName(resource.getString("exampleNoneTitle"));
		JPanel center = new JPanel(new BorderLayout(0, 6));
		center.add(title, BorderLayout.NORTH);
		center.add(text, BorderLayout.CENTER);
		root.add(center, BorderLayout.CENTER);
		openButton.setText(resource.getString("galleryOpenItem"));
		openButton.addActionListener(e -> {
			dispose();
			gallery.run();
		});
	}

	private void buildList(JPanel root) {
		search.putClientProperty("JTextField.placeholderText", resource.getString("exampleSearch"));
		search.getAccessibleContext().setAccessibleName(resource.getString("exampleSearch"));
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) { fill(); }
			public void removeUpdate(DocumentEvent e) { fill(); }
			public void changedUpdate(DocumentEvent e) { fill(); }
		});
		list.getAccessibleContext().setAccessibleName(resource.getString("exampleTitle"));
		list.setSelectionModel(new DefaultListSelectionModel() {
			private static final long serialVersionUID = 1L;

			@Override
			public void setSelectionInterval(int from, int to) {
				if (to >= 0 && to < rows.size() && rows.get(to) instanceof Example) { // a click on a heading does nothing
					super.setSelectionInterval(to, to);
				}
			}
		});
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> l, Object row, int i, boolean selected, boolean focus) {
				boolean example = row instanceof Example;
				String text = example ? ((Example) row).getName() : row instanceof Group ? ((Group) row).getName() : row.toString();
				super.getListCellRendererComponent(l, text, i, selected && example, focus && example);
				setBorder(BorderFactory.createEmptyBorder(example ? 4 : 10, example ? 14 : 6, 4, 6));
				if (!example) {
					muted(this);
					if (row instanceof Group) {
						strong(this);
					}
				}
				return this;
			}
		});
		list.addListSelectionListener(e -> showSelected());
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				int i = list.locationToIndex(e.getPoint());
				// not on a heading, nor on the empty space under the last row
				if (e.getClickCount() == 2 && i >= 0 && i == list.getSelectedIndex() && list.getCellBounds(i, i).contains(e.getPoint())) {
					openSelected();
				}
			}
		});
		// the arrows move in the list from the search field too, and step over the headings
		for (JComponent c : new JComponent[] { search, list }) {
			bind(c, KeyEvent.VK_DOWN, 1);
			bind(c, KeyEvent.VK_UP, -1);
		}
		openButton.setText(resource.getString("galleryOpen"));
		openButton.addActionListener(e -> openSelected());

		JPanel left = new JPanel(new BorderLayout(0, 8));
		left.add(search, BorderLayout.NORTH);
		JScrollPane pane = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		pane.setPreferredSize(new Dimension(290, 360));
		left.add(pane, BorderLayout.CENTER);
		strong(name);
		wrapped(description).setColumns(28);
		description.setRows(4);
		description.getAccessibleContext().setAccessibleName(resource.getString("exampleDescription"));
		muted(fileName);
		JPanel text = new JPanel(new BorderLayout(0, 6));
		text.add(name, BorderLayout.NORTH);
		text.add(description, BorderLayout.CENTER);
		text.add(fileName, BorderLayout.SOUTH);
		JPanel right = new JPanel(new BorderLayout());
		right.setBorder(BorderFactory.createEmptyBorder(6, 4, 0, 4));
		right.add(text, BorderLayout.NORTH);
		root.add(left, BorderLayout.WEST);
		root.add(right, BorderLayout.CENTER);
		fill();
	}

	private void bind(JComponent c, int key, int step) {
		String action = "example" + step;
		c.getInputMap().put(KeyStroke.getKeyStroke(key, 0), action);
		c.getActionMap().put(action, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				move(step);
			}
		});
	}

	/** Selects the next example above or below, stepping over headings; stays at either end. */
	void move(int step) {
		int i = list.getSelectedIndex() + step;
		while (i >= 0 && i < rows.size() && !(rows.get(i) instanceof Example)) {
			i += step;
		}
		if (i >= 0 && i < rows.size()) {
			list.setSelectedIndex(i);
			list.ensureIndexIsVisible(i);
		}
	}

	/** Shows what matches the search, and keeps the chosen example if it still does; else chooses the first. */
	private void fill() {
		Object selected = list.getSelectedValue();
		String query = search.getText();
		list.clearSelection();
		rows.clear();
		int first = -1;
		int again = -1;
		for (Group group : groups) {
			boolean heading = false;
			for (Example example : group.getExamples()) {
				if (!example.matches(query)) {
					continue;
				}
				if (!heading) {
					rows.addElement(group);
					heading = true;
				}
				first = first < 0 ? rows.size() : first;
				again = example == selected ? rows.size() : again;
				rows.addElement(example);
			}
		}
		if (first < 0) {
			rows.addElement(MessageFormat.format(resource.getString("exampleNoMatch"), query.trim()));
		} else {
			list.setSelectedIndex(again < 0 ? first : again);
			list.ensureIndexIsVisible(again < 0 ? 0 : again);
		}
		showSelected();
	}

	private void showSelected() {
		Example example = selected();
		name.setText(example == null ? " " : example.getName());
		description.setText(example == null ? "" : example.getDescription());
		// a folder without a list shows the file name as the name: once is enough
		fileName.setText(example == null || example.getName().equals(example.getFile().getName()) ? " " : example.getFile().getName());
		openButton.setEnabled(example != null);
	}

	private void openSelected() {
		Example example = selected();
		if (example != null) {
			dispose();
			opener.accept(example);
		}
	}

	/** @return the chosen example; null if nothing matches the search */
	Example selected() {
		Object row = list.getSelectedValue();
		return row instanceof Example ? (Example) row : null;
	}

	/** Test hook: the rows as shown, headings included. */
	JList<Object> exampleList() {
		return list;
	}

	/** Test hook: the search field. */
	JTextField search() {
		return search;
	}

	/** Test hook: Open, or Open from Gallery without examples. */
	JButton openButton() {
		return openButton;
	}

	static <T extends JComponent> T muted(T c) {
		c.setForeground(UIManager.getColor("Label.disabledForeground"));
		return c;
	}

	static <T extends JComponent> T strong(T c) {
		c.setFont(c.getFont().deriveFont(Font.BOLD));
		return c;
	}

	/** Makes a text area look like a label that wraps. */
	private static JTextArea wrapped(JTextArea area) {
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setBorder(null);
		area.setFont(UIManager.getFont("Label.font"));
		return area;
	}
}
