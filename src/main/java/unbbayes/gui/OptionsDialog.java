package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.NetworkController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NamesPreference;
import unbbayes.gui.NetworkOptions.Algorithm;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.table.GUIPotentialTableFactoryImpl;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The options of a network in Core 5.0 (#3000): those of {@link GlobalOptionsDialog}, on four pages, and the decimals of the
 * percentages. See "Options" in docs/design/core-5.md. Nothing changes before <i>OK</i>, also not with <i>Restore defaults</i>.
 * @see NetworkWindow#showOptions()
 */
final class OptionsDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private static final int WIDTH = 700, HEIGHT = 470;

	private final ResourceBundle words = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final NetworkWindow window;
	private final transient NetworkController controller;
	private final transient NetworkOptions options;

	private final CardLayout cards = new CardLayout();
	private final JPanel pages = new JPanel(cards);
	private final Map<JRadioButton, Algorithm> algorithms = new LinkedHashMap<JRadioButton, Algorithm>();
	/** What the settings of each algorithm said when this window opened. */
	private final transient Map<Algorithm, FieldValues> before = new LinkedHashMap<Algorithm, FieldValues>();
	/** The algorithm that the network has; null if it isn't one of these. */
	private final transient Algorithm current;
	private final JPanel settings = column();
	/** Why the settings of the algorithm can't be used. */
	private final JTextArea settingsProblem = message("settingsProblem");
	private final JTextArea decimalsProblem = message("decimalsProblem");
	private final JCheckBox grouped, firstColumn, paged, fullNames, log;
	private final JTextField decimals = new JTextField(3);
	private final JButton ok;

	private final transient DocumentListener follow = new DocumentListener() {
		@Override
		public void insertUpdate(DocumentEvent e) {
			check();
		}

		@Override
		public void removeUpdate(DocumentEvent e) {
			check();
		}

		@Override
		public void changedUpdate(DocumentEvent e) {
			check();
		}
	};

	/** Builds the window; it is not shown. */
	OptionsDialog(Window owner, NetworkWindow window, NetworkOptions options) {
		super(owner, ModalityType.APPLICATION_MODAL);
		this.window = window;
		this.controller = window.getController();
		this.options = options;
		setTitle(words.getString("optionsTitle"));
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				cancel();
			}
		});

		grouped = check("grouped", "optionsGroupHeaders", controller.getSENController().isToGroupCPTHeaders());
		firstColumn = check("firstColumn", "optionsFirstColumn", window.getNetWindowEdition().isUseFloatingColumn());
		paged = check("paged", "optionsPaged", options.isPaged());
		paged.addItemListener(e -> followPaged());
		fullNames = check("fullNames", "optionsFullNames", NamesPreference.isFull());
		log = check("log", "optionsCreateLog", controller.getSingleEntityNetwork().isCreateLog());

		current = findAlgorithms();
		addPage("optionsCalculation", calculationPage());
		addPage("optionsTables", page("optionsHowTablesLook", grouped, firstColumn, paged));
		addPage("optionsNames", page("optionsHowNamesLook", namesRow(), decimalsRow(), decimalsProblem));
		addPage("optionsLog", page("optionsWhatToLog", log));

		ok = button("ok", "optionsOk", this::accept);
		JButton restore = button("restore", "optionsRestore", this::restoreDefaults);
		restore.putClientProperty("JButton.buttonType", "borderless");
		restore.setForeground(UIManager.getColor("Component.linkColor"));
		JPanel answers = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		answers.add(button("cancel", "cancelLabel", this::cancel));
		answers.add(ok);
		JPanel below = new JPanel(new BorderLayout());
		below.add(restore, BorderLayout.LINE_START);
		below.add(answers, BorderLayout.CENTER);

		JLabel heading = heading(getTitle(), 16);
		heading.setBorder(space(0, 8, 10, 0));
		JPanel content = new JPanel(new BorderLayout(UIScale.scale(14), UIScale.scale(8)));
		content.setBorder(space(14, 12, 12, 12));
		content.add(heading, BorderLayout.NORTH);
		content.add(listOfPages(), BorderLayout.LINE_START);
		content.add(pages, BorderLayout.CENTER);
		content.add(below, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(ok);
		getRootPane().registerKeyboardAction(e -> cancel(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
				JComponent.WHEN_IN_FOCUSED_WINDOW);

		followPaged();
		check();
		pack();
		setSize(UIScale.scale(WIDTH), UIScale.scale(HEIGHT));
		setMinimumSize(new Dimension(UIScale.scale(WIDTH), UIScale.scale(320)));
		setLocationRelativeTo(owner);
	}

	/** @return whether this is a network's window whose options can be changed now; not while it calculates */
	static boolean canOpen(Component window) {
		return window instanceof NetworkWindow && ((NetworkWindow) window).getNetWindowEdition() != null
				&& ((NetworkWindow) window).getGraphPane() != null && !((NetworkWindow) window).isCompiling();
	}

	// ---- the pages ----

	private JList<String> listOfPages() {
		final String[] keys = {"optionsCalculation", "optionsTables", "optionsNames", "optionsLog"};
		String[] names = new String[keys.length];
		for (int i = 0; i < keys.length; i++) {
			names[i] = words.getString(keys[i]);
		}
		final JList<String> list = new JList<String>(names);
		list.setName("pages");
		list.getAccessibleContext().setAccessibleName(words.getString("optionsPages"));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new PageName());
		list.setFixedCellHeight(UIScale.scale(25));
		list.setFixedCellWidth(UIScale.scale(150));
		list.setBackground(UIManager.getColor("Panel.background"));
		list.setSelectedIndex(0);
		list.addListSelectionListener(e -> {
			if (list.isSelectionEmpty()) { // ⌘ and a click take the selection away
				list.setSelectedIndex(Math.max(0, list.getLeadSelectionIndex()));
			}
			cards.show(pages, keys[list.getSelectedIndex()]);
		});
		return list;
	}

	private void addPage(String key, JComponent page) {
		JScrollPane scroll = new JScrollPane(page);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		pages.add(scroll, key);
	}

	private JPanel page(String question, JComponent... parts) {
		JPanel page = new Page();
		addTo(page, heading(words.getString(question), 13), 10);
		for (JComponent part : parts) {
			addTo(page, part, 6);
		}
		return page;
	}

	/** Puts the algorithms of the window into {@link #algorithms}. @return the one that the network has, or null */
	private Algorithm findAlgorithms() {
		if (options.isSection()) {
			return null; // no other algorithm, and no settings
		}
		IInferenceAlgorithm now = controller.getInferenceAlgorithm();
		Algorithm found = null;
		ButtonGroup group = new ButtonGroup();
		for (Algorithm each : options.getAlgorithms()) {
			// the same class is the same algorithm, as in UnBBayes 4
			boolean chosen = found == null && now != null
					&& now.getClass().equals(each.panel.getInferenceAlgorithm().getClass());
			JRadioButton choice = new JRadioButton(each.getName(), chosen);
			choice.putClientProperty("html.disable", Boolean.TRUE); // a plug-in's name is text, never markup
			choice.addItemListener(e -> {
				if (choice.isSelected()) {
					showSettings();
				}
			});
			group.add(choice);
			algorithms.put(choice, each);
			if (chosen) {
				found = each;
			}
			if (each.isCoreJunctionTree()) {
				JunctionTreeOptionPanel own = (JunctionTreeOptionPanel) each.panel;
				own.getUseSoftEvidenceCheckBox().setText(words.getString("optionsSoftEvidence"));
				own.getShowJTStructureCheckBox().setText(words.getString("optionsShowJunctionTree"));
			}
			FieldValues said = FieldValues.of(each.panel);
			before.put(each, said);
			for (JTextComponent field : said.getTexts()) {
				field.getDocument().addDocumentListener(follow);
			}
		}
		return found;
	}

	private JPanel calculationPage() {
		if (options.isSection()) {
			JLabel now = new JLabel(String.valueOf(controller.getInferenceAlgorithm().getName()));
			now.setName("sectionAlgorithm");
			now.putClientProperty("html.disable", Boolean.TRUE);
			JTextArea why = message("sectionTogether");
			why.setText(words.getString("optionsSection"));
			why.setVisible(true);
			return page("optionsHowToCalculate", now, why);
		}
		JPanel page = page("optionsHowToCalculate");
		for (Map.Entry<JRadioButton, Algorithm> each : algorithms.entrySet()) {
			addTo(page, new Choice(each.getKey(), each.getValue().getLine(words)), 4);
		}
		addTo(page, settings, 0);
		showSettings();
		return page;
	}

	/** @return the algorithm that is chosen here, or null */
	private Algorithm getChosen() {
		for (Map.Entry<JRadioButton, Algorithm> each : algorithms.entrySet()) {
			if (each.getKey().isSelected()) {
				return each.getValue();
			}
		}
		return null;
	}

	private void showSettings() {
		settings.removeAll();
		Algorithm chosen = getChosen();
		if (chosen != null && chosen.panel.getComponentCount() > 0) {
			settings.add(Box.createVerticalStrut(UIScale.scale(14)));
			addTo(settings, heading(chosen.isCoreJunctionTree() ? words.getString("optionsJunctionTreeSettings")
					: MessageFormat.format(words.getString("optionsSettings"), chosen.getName()), 13), 6);
			SwingUtilities.updateComponentTreeUI(chosen.panel); // the theme may have changed since it was shown last
			JPanel asItIs = new JPanel(new BorderLayout());
			asItIs.add(chosen.panel, BorderLayout.LINE_START);
			addTo(settings, asItIs, 4);
		}
		addTo(settings, settingsProblem, 0);
		settings.revalidate();
		settings.repaint();
		if (ok != null) { // null while the window is built
			check();
		}
	}

	/** The box, and below it that it isn't only for this network, unlike the others. */
	private JComponent namesRow() {
		String line = MessageFormat.format(words.getString("optionsFullNamesLine"), words.getString("viewMenu"),
				words.getString("namesOnNodes"));
		fullNames.getAccessibleContext().setAccessibleDescription(line);
		JPanel row = new JPanel(new BorderLayout(0, UIScale.scale(1)));
		row.add(fullNames, BorderLayout.NORTH);
		row.add(lineBelow(line, fullNames, UIManager.getIcon("CheckBox.icon")), BorderLayout.CENTER);
		return row;
	}

	private JComponent decimalsRow() {
		decimals.setName("decimals");
		decimals.setText(String.valueOf(options.getDecimals()));
		decimals.getDocument().addDocumentListener(follow);
		JLabel label = new JLabel(words.getString("optionsDecimals"));
		label.setLabelFor(decimals);
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
		row.add(label);
		row.add(Box.createHorizontalStrut(UIScale.scale(8)));
		row.add(decimals);
		return row;
	}

	/** A table in pages has neither grouped headers nor a first column that stays. */
	private void followPaged() {
		grouped.setEnabled(!paged.isSelected());
		firstColumn.setEnabled(!paged.isSelected());
	}

	// ---- what is valid ----

	/** Turns <i>OK</i> on or off, and says at the field why. */
	private void check() {
		String wrongDecimals = readDecimals() < 0 ? words.getString("optionsDecimalsWrong") : null;
		mark(decimals, wrongDecimals);
		say(decimalsProblem, wrongDecimals);

		String wrongSetting = null;
		Algorithm chosen = getChosen();
		if (chosen != null) {
			for (JTextComponent field : chosen.defaults.getTexts()) {
				String wrong = chosen.defaults.lostItsNumber(field) ? words.getString("optionsNumberWrong") : null;
				mark(field, wrong);
				wrongSetting = wrong == null ? wrongSetting : wrong;
			}
		}
		say(settingsProblem, wrongSetting);

		String why = wrongSetting != null ? wrongSetting : wrongDecimals;
		ok.setEnabled(why == null);
		ok.setToolTipText(why); // the field may be on another page
		ok.getAccessibleContext().setAccessibleDescription(why);
	}

	/** @return the decimals that are typed, or -1 if they aren't a whole number from 0 to 4 */
	private int readDecimals() {
		String text = decimals.getText().trim();
		return text.matches("[0-9]") && Integer.parseInt(text) <= PercentText.MOST_DECIMALS ? Integer.parseInt(text) : -1;
	}

	private static void mark(JTextComponent field, String wrong) {
		field.putClientProperty("JComponent.outline", wrong == null ? null : CanvasPalette.current().warning());
		field.getAccessibleContext().setAccessibleDescription(wrong == null ? field.getToolTipText() : wrong);
	}

	private static void say(JTextArea message, String text) {
		message.setText(text == null ? "" : text);
		message.setForeground(CanvasPalette.current().warning());
		message.setVisible(text != null);
	}

	// ---- the buttons ----

	/** Only fills in the fields; <i>OK</i> uses them, and <i>Cancel</i> takes them back. */
	private void restoreDefaults() {
		for (Map.Entry<JRadioButton, Algorithm> each : algorithms.entrySet()) {
			each.getValue().defaults.restore();
			if (each.getValue().isCoreJunctionTree()) {
				each.getKey().setSelected(true);
			}
		}
		grouped.setSelected(options.defaultGrouped);
		firstColumn.setSelected(options.defaultFirstColumn);
		paged.setSelected(options.defaultPaged);
		fullNames.setSelected(true); // as before anybody chooses
		log.setSelected(options.defaultLog);
		decimals.setText("1");
		check();
	}

	private void cancel() {
		for (Map.Entry<Algorithm, FieldValues> each : before.entrySet()) {
			each.getKey().takeBack(); // each, because Restore defaults changes those that aren't on the screen too
			each.getValue().restore();
		}
		close();
	}

	/** Uses what is chosen and closes. If the algorithm can't be used, nothing changes and the window stays open. */
	private void accept() {
		Algorithm chosen = getChosen();
		// without a change Core's own junction tree isn't set again: that would compile a compiled network again. A plug-in's
		// panel may hold more than its fields say, so its algorithm always is
		boolean calculates = chosen != null
				&& (chosen != current || !chosen.isCoreJunctionTree() || !before.get(chosen).isUnchanged());
		if (calculates) {
			if (controller.getSENController().refusesChoice(chosen.panel.getInferenceAlgorithm())) {
				return; // a message said why
			}
			try {
				chosen.panel.commitChanges();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not use the settings of " + chosen.getName(), e);
				say(settingsProblem, MessageFormat.format(words.getString("optionsNotUsed"),
						e.getMessage() == null ? e.toString() : e.getMessage()));
				settings.revalidate();
				return;
			}
		}
		controller.getSingleEntityNetwork().setCreateLog(log.isSelected());
		controller.getSENController().setToGroupCPTHeaders(grouped.isSelected());
		window.getNetWindowEdition().setUseFloatingColumn(firstColumn.isSelected() && !paged.isSelected());
		if (paged.isSelected() != options.isPaged()) {
			controller.getSENController().setGUIPotentialTableFactory(
					paged.isSelected() ? new PagedGUIPotentialTableFactoryImpl() : new GUIPotentialTableFactoryImpl());
		}
		if (fullNames.isSelected() != NamesPreference.isFull()) {
			NamesMenu.choose(fullNames.isSelected());
		}
		window.setDecimals(readDecimals());
		close();
		if (calculates) { // last, because it may calculate and show messages
			NetworkBeliefs beliefs = window.getBeliefs();
			if (beliefs != null && beliefs.isOpen()) {
				beliefs.setInferenceAlgorithm(chosen.panel.getInferenceAlgorithm());
			} else {
				controller.setInferenceAlgorithm(chosen.panel.getInferenceAlgorithm());
			}
		}
	}

	/** The settings stay with the network's window, so they must not keep this one. */
	private void close() {
		for (FieldValues each : before.values()) {
			for (JTextComponent field : each.getTexts()) {
				field.getDocument().removeDocumentListener(follow);
			}
		}
		settings.removeAll();
		for (Algorithm each : before.keySet()) {
			if (each.panel.getParent() != null) {
				each.panel.getParent().remove(each.panel);
			}
		}
		dispose();
	}

	// ---- parts ----

	private JCheckBox check(String name, String key, boolean selected) {
		JCheckBox box = new JCheckBox(words.getString(key), selected);
		box.setName(name);
		return box;
	}

	private JButton button(String name, String key, Runnable action) {
		JButton button = new JButton(words.getString(key));
		button.setName(name);
		button.addActionListener(e -> action.run());
		return button;
	}

	private static JLabel heading(String text, float size) {
		JLabel heading = new JLabel(text);
		heading.putClientProperty("html.disable", Boolean.TRUE);
		heading.setFont(PartButton.font(Font.BOLD, size));
		return heading;
	}

	/** A text that takes as many lines as it needs, and is hidden while it has nothing to say. */
	private static JTextArea message(String name) {
		JTextArea message = new JTextArea();
		message.setName(name);
		message.setEditable(false);
		message.setFocusable(false);
		message.setOpaque(false);
		message.setLineWrap(true);
		message.setWrapStyleWord(true);
		message.setFont(UIManager.getFont("Label.font"));
		message.setBorder(BorderFactory.createEmptyBorder());
		message.setSize(UIScale.scale(400), Short.MAX_VALUE); // so that the wrapped text knows its height
		message.setVisible(false);
		return message;
	}

	private static javax.swing.border.Border space(int top, int left, int bottom, int right) {
		return BorderFactory.createEmptyBorder(UIScale.scale(top), UIScale.scale(left), UIScale.scale(bottom), UIScale.scale(right));
	}

	/** @return a small grey line that starts below the button's text */
	private static JLabel lineBelow(String line, AbstractButton button, Icon icon) {
		JLabel below = new JLabel(line);
		below.putClientProperty("html.disable", Boolean.TRUE);
		below.setFont(PartButton.font(Font.PLAIN, 12));
		below.setForeground(CanvasPalette.current().mutedText());
		below.setToolTipText(line.startsWith("<") ? null : line); // whole, if it is cut
		below.setMinimumSize(new Dimension(0, below.getPreferredSize().height));
		int indent = button.getInsets().left + icon.getIconWidth() + button.getIconTextGap();
		below.setBorder(BorderFactory.createEmptyBorder(0, indent, 0, 0));
		return below;
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		return column;
	}

	private static void addTo(JPanel column, JComponent part, int below) {
		part.setAlignmentX(Component.LEFT_ALIGNMENT);
		column.add(part);
		column.add(Box.createVerticalStrut(UIScale.scale(below)));
	}

	/** Paints a rounded box behind what is chosen. */
	private static void paintChosen(Graphics g0, JComponent c) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(CanvasPalette.current().selectionFill());
		int arc = UIScale.scale(12);
		g.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), arc, arc);
		g.dispose();
	}

	/** A page is as wide as the window, so that long lines are cut; only a plug-in's wide settings make it scroll sideways. */
	private static final class Page extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Page() {
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return getParent() == null || getParent().getWidth() >= getMinimumSize().width;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/** An algorithm: its name, and below it the line that says what it is good for. A click anywhere on it chooses it. */
	private static final class Choice extends JPanel {
		private static final long serialVersionUID = 1L;

		private final JRadioButton choice;

		Choice(final JRadioButton choice, String line) {
			super(new BorderLayout(0, UIScale.scale(1)));
			this.choice = choice;
			setOpaque(false);
			setBorder(space(6, 8, 6, 8));
			choice.setOpaque(false);
			choice.setFont(PartButton.font(Font.BOLD, 13));
			choice.addItemListener(e -> repaint());
			add(choice, BorderLayout.NORTH);
			if (line != null) {
				JLabel below = lineBelow(line, choice, UIManager.getIcon("RadioButton.icon"));
				add(below, BorderLayout.CENTER);
				choice.getAccessibleContext().setAccessibleDescription(line);
				below.addMouseListener(chooses());
			}
			addMouseListener(chooses());
		}

		/** On the line too: its tooltip takes the mouse. */
		private MouseAdapter chooses() {
			return new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					choice.setSelected(true);
					choice.requestFocusInWindow();
				}
			};
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			if (choice.isSelected()) {
				paintChosen(g, this);
			}
		}
	}

	/** The name of a page in the list: chosen as in the list of nodes, with the outline of the keyboard's focus inside it. */
	private static final class PageName extends DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;

		private boolean chosen, focused;

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
			super.getListCellRendererComponent(list, value, index, false, false);
			chosen = isSelected;
			focused = cellHasFocus;
			setOpaque(false);
			setFont(PartButton.font(isSelected ? Font.BOLD : Font.PLAIN, 13));
			setForeground(CanvasPalette.current().text());
			setBorder(space(0, 8, 0, 8));
			return this;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			if (chosen) {
				paintChosen(g0, this);
			}
			super.paintComponent(g0);
			if (focused) {
				Graphics2D g = (Graphics2D) g0.create();
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g.setColor(CanvasPalette.current().text());
				int line = UIScale.scale(2), arc = UIScale.scale(12);
				g.setStroke(new BasicStroke(line));
				g.drawRoundRect(line / 2, line / 2, getWidth() - line, getHeight() - line, arc, arc);
				g.dispose();
			}
		}
	}
}
