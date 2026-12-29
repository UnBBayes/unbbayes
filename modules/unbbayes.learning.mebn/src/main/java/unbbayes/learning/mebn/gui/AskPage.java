package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.mebn.gui.AskModel.Doing;
import unbbayes.learning.mebn.gui.AskResult.Cases;
import unbbayes.learning.mebn.gui.AskResult.Value;
import unbbayes.learning.mebn.gui.AskTables.Table;
import unbbayes.learning.mebn.gui.AskWords.Line;

/**
 * Asks the learned model about one column of one row (#3023; pictures 12 and 25 of docs/design/mebn-learning-0.3.md): the question and what is known on
 * the left, the answer on the right. All it shows is {@link AskModel}'s, in the words of {@link AskWords}; {@link #refresh} puts it up to date.
 */
final class AskPage extends JPanel implements AskModel.Listener {

	private static final long serialVersionUID = 1L;

	private static final int ROW = 32, KNOWN_ROWS = 8, MATCHES = 6;

	/** What the page needs from the window. */
	interface Actions extends Copier {
		void backToData();
	}

	/** Puts a text in the clipboard. */
	interface Copier {
		/** @return whether the text is in the clipboard now */
		boolean copy(String text);
	}

	private final AskWords say;
	private final AskModel model;
	private final JPanel fields = Ui.panel(new GridBagLayout()), knownArea = Ui.panel(new BorderLayout()), answerArea = Ui.panel(new BorderLayout());
	private final List<JTextField> keys = new ArrayList<JTextField>();
	private final JLabel ofThis = Ui.body(" "), rows = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
	private final JComboBox<String> column;
	private final JButton data;
	private final DefaultListModel<String> found = new DefaultListModel<String>();
	private final JList<String> matches = new JList<String>(found);
	private final JScrollPane matchesPane = new JScrollPane(matches);
	private final Known known;
	private final JLabel knownLine, knownNote, onlyValue, inTables;
	private final JPanel beyond = Ui.panel(new BorderLayout(8, 0));
	private final JComponent onlyValueGap = Ui.gap(5);
	private final JButton reset;
	private Table fieldsOf;
	/** The fields get what the model has; that isn't the user typing or choosing. */
	private boolean filling;

	/** The parts of the window's bottom line. */
	final JLabel status = Ui.status();
	final JButton cancel, copy, ask;

	AskPage(final AskWords say, final AskModel model, final Actions actions, final String source) {
		super(new BorderLayout());
		this.say = say;
		this.model = model;
		known = new Known();
		setOpaque(false);
		setName("askPage");
		final CanvasPalette p = Ui.palette();
		status.setName("status");
		cancel = button(Ui.button(say.words.getString("cancel")), "cancel", new Runnable() {
			public void run() {
				model.cancel();
			}
		});
		copy = button(Ui.button(say.say("copy")), "copyAnswer", new Runnable() {
			public void run() {
				boolean copied = actions.copy(say.copy(source));
				status.setForeground(copied ? p.mutedText() : p.warning());
				status.setText(say.say(copied ? "copied" : "copyFailed"));
			}
		});
		ask = button(Ui.primary(say.say("ask")), "main", new Runnable() {
			public void run() {
				model.ask();
			}
		});
		data = button(Ui.link(say.say("backToData")), "backToData", new Runnable() {
			public void run() {
				actions.backToData();
			}
		});
		reset = button(Ui.link(say.say("reset")), "resetKnown", new Runnable() {
			public void run() {
				known.stopEditing();
				model.reset();
			}
		});
		data.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 4));
		reset.setBorder(BorderFactory.createEmptyBorder(8, 0, 3, 4)); // air under the note above it

		column = Ui.combo("askColumn", say.say("column"));
		for (String c : model.tables.columns) {
			column.addItem(say.name(c));
		}
		column.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!filling) {
					known.stopEditing();
					model.setColumn(model.tables.columns.get(column.getSelectedIndex()));
				}
			}
		});
		ofThis.setName("askOfThis");
		rows.setName("askRows");
		prepareMatches();
		knownLine = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, p.mutedText());
		knownNote = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, p.warning());
		knownNote.setName("askKnownNote");
		knownNote.setVisible(false);
		beyond.setName("askBeyond");
		onlyValue = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, p.mutedText());
		onlyValue.setName("askOnlyValue");
		onlyValue.setVisible(false);
		onlyValueGap.setVisible(false);
		inTables = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, p.mutedText());
		inTables.setName("askInTables");
		JLabel knownTitle = Ui.text(say.say("known"), Font.BOLD, Ui.SECTION, p.text());
		knownArea.add(Ui.column(Ui.gap(14), knownTitle, Ui.gap(3), knownLine, Ui.gap(8), known.pane, knownNote, beyond, onlyValueGap, onlyValue, reset, Ui.gap(8), inTables));

		JPanel question = Ui.card(false, Ui.text(say.say("what"), Font.BOLD, Ui.SECTION, p.text()), Ui.gap(8), Ui.row(8, column, ofThis, Ui.push()), Ui.gap(8), fields, Ui.gap(4), rows, data,
				Ui.gap(4), matchesPane, knownArea);
		answerArea.setName("askAnswer");
		JPanel both = Ui.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.fill = GridBagConstraints.BOTH;
		c.weighty = 1;
		c.weightx = .47;
		c.insets = new Insets(0, 0, 0, 12);
		both.add(narrow(question), c);
		c.weightx = .53;
		c.insets = new Insets(0, 0, 0, 0);
		both.add(narrow(answerArea), c);

		JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
		sheet.add(Ui.column(Ui.text(say.say("title"), Font.BOLD, Ui.TITLE, p.text()), Ui.gap(3), Ui.flowing(PageWords.html(say.say("line")), Font.PLAIN, Ui.BODY, p.mutedText())), BorderLayout.NORTH);
		sheet.add(both);
		JScrollPane page = new JScrollPane(sheet);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.getVerticalScrollBar().setUnitIncrement(16);
		add(page);
		model.setListener(this);
		refresh();
	}

	/** The two halves share the width as their weights say, whatever is in them. */
	static JPanel narrow(JComponent part) {
		JPanel p = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(260, super.getPreferredSize().height);
			}

			@Override
			public Dimension getMinimumSize() {
				return getPreferredSize();
			}
		};
		p.setOpaque(false);
		p.add(part, BorderLayout.NORTH);
		return p;
	}

	static JButton button(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}

	// ---- the row

	/** One field for each column of the key, two in a line. */
	private void buildFields() {
		fieldsOf = model.table();
		fields.removeAll();
		keys.clear();
		GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.WEST;
		c.insets = new Insets(2, 0, 2, 8);
		for (int i = 0; i < fieldsOf.keyColumns.size(); i++) {
			final int part = i;
			final JTextField field = new JTextField(9);
			field.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			field.setName("askKey" + i);
			field.getDocument().addDocumentListener(new DocumentListener() {
				public void insertUpdate(DocumentEvent e) {
					typed();
				}

				public void removeUpdate(DocumentEvent e) {
					typed();
				}

				public void changedUpdate(DocumentEvent e) {
					typed();
				}

				private void typed() {
					if (!filling) {
						model.type(part, field.getText());
					}
				}
			});
			field.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					chooseTyped();
				}
			});
			field.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toMatches");
			field.getActionMap().put("toMatches", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				public void actionPerformed(ActionEvent e) {
					if (matchesPane.isVisible()) {
						matches.setSelectedIndex(Math.max(0, matches.getSelectedIndex()));
						matches.requestFocusInWindow();
					}
				}
			});
			JLabel label = Ui.body(fieldsOf.keyColumns.get(i));
			label.setLabelFor(field);
			label.setMinimumSize(new Dimension(20, label.getPreferredSize().height)); // a long name gives way to the field
			c.gridx = i % 2 * 2;
			c.gridy = i / 2;
			c.weightx = 0;
			c.fill = GridBagConstraints.NONE;
			fields.add(label, c);
			c.gridx++;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			fields.add(field, c);
			keys.add(field);
		}
		fields.setMaximumSize(new Dimension(Integer.MAX_VALUE, fields.getPreferredSize().height));
	}

	/** Enter: the row with this key, or the only one that matches. */
	private void chooseTyped() {
		if (model.getRow() >= 0) {
			return;
		}
		int row = model.isKeyComplete() ? model.table().row(model.getTyped()) : -1;
		if (row < 0 && model.isAnythingTyped() && model.matching().count == 1) {
			row = model.matching().rows.get(0);
		}
		if (row >= 0) {
			model.choose(row);
		}
	}

	private void prepareMatches() {
		matches.setName("askMatches");
		matches.getAccessibleContext().setAccessibleName(say.say("matches"));
		matches.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		matches.setBackground(Ui.palette().nodeFill());
		matches.setForeground(Ui.palette().text());
		matches.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		matches.setVisibleRowCount(MATCHES);
		matches.setPrototypeCellValue("M"); // the height; the width is the card's
		matches.setCellRenderer(new MatchCell());
		matches.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				chooseMatch();
			}
		});
		matches.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "chooseMatch");
		matches.getActionMap().put("chooseMatch", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				chooseMatch();
			}
		});
		matchesPane.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		matchesPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	}

	/** A name on the list of those that match what is typed. */
	static final class MatchCell extends javax.swing.DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
			putClientProperty("html.disable", Boolean.TRUE);
			super.getListCellRendererComponent(list, value, index, selected, focus);
			setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
			return this;
		}
	}

	private void chooseMatch() {
		int at = matches.getSelectedIndex();
		if (at >= 0 && model.getRow() < 0) {
			boolean focused = matches.isFocusOwner();
			model.choose(model.matching().rows.get(at));
			if (focused) {
				keys.get(0).requestFocusInWindow(); // the list is gone
			}
		}
	}

	// ---- putting it up to date

	@Override
	public void changed() {
		refresh();
	}

	@Override
	public void tick() {
		status.setText(say.status());
	}

	private void refresh() {
		boolean chosen = model.getRow() >= 0;
		if (fieldsOf != model.table()) {
			buildFields();
		}
		filling = true;
		column.setSelectedIndex(model.tables.columns.indexOf(model.getColumn()));
		for (int i = 0; i < keys.size(); i++) {
			if (!keys.get(i).getText().equals(model.getTyped().get(i))) {
				keys.get(i).setText(model.getTyped().get(i));
			}
		}
		filling = false;
		ofThis.setText(say.say("ofThis", model.table().name));
		Ui.flow(rows, PageWords.html(say.rows()));
		boolean leftOut = say.isLeftOut();
		rows.setForeground(leftOut || !chosen && model.isAnythingTyped() && model.matching().count == 0 ? Ui.palette().warning() : Ui.palette().mutedText());
		data.setVisible(leftOut);
		found.clear();
		if (!chosen) {
			for (int row : model.matching().rows) {
				found.addElement(say.key(model.getColumn(), row));
			}
		}
		matchesPane.setVisible(!found.isEmpty());
		matchesPane.setMaximumSize(new Dimension(Integer.MAX_VALUE, matchesPane.getPreferredSize().height));
		knownArea.setVisible(model.getKnown() != null);
		if (model.getKnown() != null) {
			Ui.flow(knownLine, PageWords.html(say.knownLine()));
			Ui.flow(inTables, PageWords.html(say.inTables()));
			known.refresh();
			showBeyond();
			reset.setVisible(model.isAnythingChanged());
		}
		answerArea.removeAll();
		answerArea.add(Ui.column(answer().toArray(new JComponent[0])), BorderLayout.NORTH);

		boolean busy = model.getDoing() != Doing.NOTHING, onAsk = ask.isFocusOwner() || copy.isFocusOwner(), onCancel = cancel.isFocusOwner();
		status.setForeground(model.getAnswer() != null && model.getAnswer().leftOut > 0 ? Ui.palette().warning() : Ui.palette().mutedText());
		status.setText(say.status());
		cancel.setVisible(busy);
		if (busy && onAsk) {
			cancel.requestFocusInWindow(); // a button that is off or gone would keep the keyboard from the window
		}
		ask.setEnabled(model.canAsk());
		copy.setEnabled(model.getAnswer() != null);
		if (!busy && onCancel) {
			(ask.isEnabled() ? ask : keys.get(0)).requestFocusInWindow();
		}
		revalidate();
		repaint();
	}

	/** A known number that is beyond the data: good to know, and no warning, because the answer comes all the same. */
	private void showBeyond() {
		beyond.removeAll();
		List<String> lines = say.beyondData();
		if (!lines.isEmpty()) {
			List<JComponent> parts = new ArrayList<JComponent>();
			for (String line : lines) {
				parts.add(Ui.gap(4));
				parts.add(Ui.flowing(PageWords.html(line), Font.PLAIN, Ui.SMALL, Ui.palette().text()));
			}
			JLabel sign = new JLabel(Ui.info());
			sign.setVerticalAlignment(JLabel.TOP);
			sign.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
			beyond.add(sign, BorderLayout.WEST);
			beyond.add(Ui.column(parts.toArray(new JComponent[0])));
		}
		beyond.setVisible(!lines.isEmpty());
	}

	// ---- the answer

	private List<JComponent> answer() {
		CanvasPalette p = Ui.palette();
		List<JComponent> parts = new ArrayList<JComponent>();
		String failed = say.failed();
		if (failed != null) {
			parts.add(named(Ui.card(true, text(failed)), "askFailed"));
			return parts;
		}
		AskResult a = model.getAnswer();
		if (a == null) {
			parts.add(named(Ui.card(false, Ui.flowing(PageWords.html(say.nothingYet()), Font.PLAIN, Ui.BODY, p.mutedText())), "askNothing"));
			return parts;
		}
		if (say.isDoubted()) {
			parts.add(named(Ui.card(true, text(say.quality())), "askWarning"));
			parts.add(Ui.gap(12));
		}
		JLabel headline = Ui.flowing(PageWords.html(say.headline()), Font.BOLD, 24, p.text());
		headline.setName("askHeadline");
		List<JComponent> card = new ArrayList<JComponent>(Arrays.asList(Ui.flowing(PageWords.html(say.asked()), Font.BOLD, Ui.SECTION, p.text()), Ui.gap(4), headline, Ui.gap(10), bars(say.lines()), Ui.gap(8)));
		for (String line : say.answerLines()) {
			JLabel l = Ui.flowing(PageWords.html(line), Font.PLAIN, Ui.SMALL, p.mutedText());
			l.setToolTipText(say.allOthers() == null ? null : "<html><body style='width:300px'>" + PageWords.html(say.allOthers()) + "</body></html>");
			card.add(l);
			card.add(Ui.gap(3));
		}
		parts.add(named(Ui.card(false, card.toArray(new JComponent[0])), "askResult"));
		List<Line> before = say.before();
		if (before != null || say.noBefore() != null) {
			parts.add(Ui.gap(12));
			JComponent what = before == null ? text(say.noBefore()) : bars(before);
			parts.add(named(Ui.card(false, title("before"), Ui.gap(6), what, Ui.gap(8), Ui.flowing(before == null ? "" : PageWords.html(say.say("before.line")), Font.PLAIN, Ui.SMALL, p.mutedText())), "askBefore"));
		}
		parts.add(Ui.gap(12));
		card = new ArrayList<JComponent>(Arrays.<JComponent>asList(title("trust"), Ui.gap(6)));
		if (!say.isDoubted()) {
			card.add(text(say.quality()));
			card.add(Ui.gap(3));
		}
		card.add(text(say.say("notTest")));
		if (a.cases != null && !a.cases.isEmpty()) {
			card.add(Ui.gap(8));
			card.add(title("cases"));
			for (Cases c : a.cases) {
				card.add(Ui.gap(3));
				card.add(Ui.flowing(PageWords.html(say.cases(c)), Font.PLAIN, Ui.BODY, c.low ? p.warning() : p.text()));
				if (say.noCaseLikeIt(c) != null) {
					card.add(Ui.gap(2));
					card.add(text(say.noCaseLikeIt(c)));
				}
			}
		}
		if (say.warnings() != null) {
			card.add(Ui.gap(8));
			card.add(text(say.warnings()));
		}
		parts.add(named(Ui.card(false, card.toArray(new JComponent[0])), "askTrust"));
		return parts;
	}

	private JLabel title(String key) {
		return Ui.text(say.say(key), Font.BOLD, Ui.SECTION, Ui.palette().text());
	}

	static JLabel text(String text) {
		return Ui.flowing(PageWords.html(text), Font.PLAIN, Ui.BODY, Ui.palette().text());
	}

	static JPanel named(JPanel card, String name) {
		card.setName(name);
		return card;
	}

	/** The states with their probabilities, and a bar for each. */
	private JPanel bars(List<Line> lines) {
		JPanel all = Ui.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = 0;
		for (final Line line : lines) {
			CanvasPalette p = Ui.palette();
			JLabel name = Ui.text(line.name, line.first ? Font.BOLD : Font.PLAIN, Ui.BODY, p.text()), percent = Ui.text(line.percent, line.first ? Font.BOLD : Font.PLAIN, Ui.BODY, p.text());
			name.setToolTipText(line.name.startsWith("<html>") ? null : line.name);
			name.getAccessibleContext().setAccessibleName(say.say("lineSpoken", line.name, line.percent));
			name.setMinimumSize(new Dimension(60, name.getPreferredSize().height));
			name.setPreferredSize(new Dimension(Math.min(name.getPreferredSize().width, 190), name.getPreferredSize().height));
			c.gridx = 0;
			c.weightx = 0;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(4, 0, 4, 12);
			all.add(name, c);
			c.gridx = 1;
			c.fill = GridBagConstraints.NONE;
			c.anchor = GridBagConstraints.EAST;
			c.insets = new Insets(4, 0, 4, 8);
			all.add(percent, c);
			c.gridx = 2;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(4, 0, 4, 0);
			all.add(new Bar(line.part, line.first ? p.accent() : p.mutedText()), c);
			c.gridy++;
		}
		all.setMaximumSize(new Dimension(Integer.MAX_VALUE, all.getPreferredSize().height));
		return all;
	}

	/** A probability as a bar. */
	static final class Bar extends JComponent {
		private static final long serialVersionUID = 1L;

		private final double part;
		private final Color color;

		Bar(double part, Color color) {
			this.part = part;
			this.color = color;
			setPreferredSize(new Dimension(60, 9));
			setMinimumSize(new Dimension(30, 9));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = Ui.smooth(g0);
			g.setColor(Ui.palette().divider());
			g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), 9, 8, 8));
			g.setColor(color);
			if (part > 0) {
				g.fill(new RoundRectangle2D.Double(0, 0, Math.max(3, getWidth() * part), 9, 8, 8));
			}
			g.dispose();
		}
	}

	// ---- what is known

	/** The known values. Space ticks and unticks the row, Enter or F2 changes its value. */
	private final class Known extends JTable {
		private static final long serialVersionUID = 1L;

		private static final int VALUE = 1, USE = 2;

		private final JScrollPane pane;

		Known() {
			super(new AbstractTableModel() {
				private static final long serialVersionUID = 1L;

				public int getRowCount() {
					return model == null || model.getKnown() == null ? 0 : model.getKnown().known.size();
				}

				public int getColumnCount() {
					return 3;
				}

				@Override
				public String getColumnName(int column) {
					return say.say(column == 0 ? "head.column" : column == VALUE ? "head.value" : "head.use");
				}

				public Object getValueAt(int row, int column) {
					Value v = model.getKnown().known.get(row);
					return column == 0 ? say.place(v) : column == VALUE ? say.value(v) : (Object) model.isUsed(v);
				}
			});
			setName("askKnown");
			getAccessibleContext().setAccessibleName(say.say("known"));
			setRowHeight(ROW);
			setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			setShowGrid(false);
			setIntercellSpacing(new Dimension(0, 0));
			setBackground(Ui.palette().nodeFill());
			getTableHeader().setReorderingAllowed(false);
			getTableHeader().setDefaultRenderer(new Ui.HeadCell());
			setDefaultRenderer(Object.class, new Cell());
			getColumnModel().getColumn(USE).setCellRenderer(new Tick());
			getColumnModel().getColumn(VALUE).setCellEditor(new Editor());
			getColumnModel().getColumn(USE).setMinWidth(58);
			getColumnModel().getColumn(USE).setMaxWidth(70);
			putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
			putClientProperty("JTable.autoStartsEdit", Boolean.FALSE);
			setSurrendersFocusOnKeystroke(true);
			setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null); // Tab leaves the table
			setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
			addFocusListener(Ui.repainter(this));
			addFocusListener(new java.awt.event.FocusAdapter() {
				@Override
				public void focusGained(java.awt.event.FocusEvent e) {
					selectOne();
				}
			});
			key(KeyEvent.VK_SPACE, "tick", new Runnable() {
				public void run() {
					if (getSelectedRow() >= 0) {
						tick(getSelectedRow());
					}
				}
			});
			key(KeyEvent.VK_ENTER, "edit", new Runnable() {
				public void run() {
					edit();
				}
			});
			key(KeyEvent.VK_F2, "edit", null);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					int row = rowAtPoint(e.getPoint());
					if (row >= 0 && columnAtPoint(e.getPoint()) == USE) {
						tick(row);
					}
				}
			});
			pane = new JScrollPane(this) {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getPreferredSize() {
					Insets i = getInsets();
					return new Dimension(200, getTableHeader().getPreferredSize().height + Math.min(KNOWN_ROWS, getRowCount()) * ROW + i.top + i.bottom);
				}

				@Override
				public Dimension getMaximumSize() {
					return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
				}
			};
			pane.setColumnHeaderView(getTableHeader());
			pane.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
			pane.getViewport().setBackground(Ui.palette().nodeFill());
		}

		private void key(int code, String name, final Runnable what) {
			getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(code, 0), name);
			if (what != null) {
				getActionMap().put(name, new AbstractAction() {
					private static final long serialVersionUID = 1L;

					public void actionPerformed(ActionEvent e) {
						if (!isEditing()) {
							what.run();
						} else if ("edit".equals(getValue(NAME))) {
							stopEditing();
						}
					}
				});
				getActionMap().get(name).putValue(AbstractAction.NAME, name);
			}
		}

		/** With the keyboard here, a row is always selected: Space and Enter are about it. */
		private void selectOne() {
			if (getSelectedRow() < 0 && getRowCount() > 0) {
				setRowSelectionInterval(0, 0);
			}
		}

		private void edit() {
			if (getSelectedRow() >= 0 && editCellAt(getSelectedRow(), VALUE)) {
				getEditorComponent().requestFocusInWindow();
			}
		}

		private void tick(int row) {
			stopEditing();
			Value v = model.getKnown().known.get(row);
			model.use(v, !model.isUsed(v));
		}

		void stopEditing() {
			if (isEditing() && !getCellEditor().stopCellEditing()) {
				getCellEditor().cancelCellEditing();
			}
		}

		/** The list can have changed: the row that was selected stays so, wherever it is now. */
		void refresh() {
			int at = getSelectedRow();
			String id = selected;
			((AbstractTableModel) getModel()).fireTableDataChanged();
			List<Value> all = model.getKnown().known;
			for (int i = 0; i < all.size(); i++) {
				if (all.get(i).id().equals(id)) {
					at = i;
				}
			}
			if (at >= 0 && at < all.size()) {
				setRowSelectionInterval(at, at);
			} else if (isFocusOwner()) {
				selectOne();
			}
			fit(0, 24);
			fit(VALUE, 34);
			pane.setVisible(!all.isEmpty());
			knownNote.setVisible(false);
			Set<String> parts = new LinkedHashSet<String>();
			for (Value v : all) {
				if (model.changeOf(v).state != null && model.tables.isPart(v.column)) {
					parts.add(say.name(v.column));
				}
			}
			if (!parts.isEmpty()) {
				Ui.flow(onlyValue, PageWords.html(say.say("onlyValue", say.names(parts))));
			}
			onlyValue.setVisible(!parts.isEmpty());
			onlyValueGap.setVisible(!parts.isEmpty());
		}

		/** The two texts share the width as they need it, so that two keys that only differ at the end can be told apart. */
		private void fit(int column, int margin) {
			int widest = 60;
			for (int row = 0; row < getRowCount(); row++) {
				widest = Math.max(widest, getFontMetrics(Ui.font(Font.BOLD, Ui.BODY)).stringWidth(getValueAt(row, column).toString()));
			}
			getColumnModel().getColumn(column).setMinWidth(Math.min(110, widest + margin)); // also in a small window
			getColumnModel().getColumn(column).setPreferredWidth(widest + margin);
		}

		/** The {@link Value#id} of the selected row. */
		private String selected;

		@Override
		public void valueChanged(javax.swing.event.ListSelectionEvent e) {
			super.valueChanged(e);
			int row = getSelectedRow();
			if (model != null && model.getKnown() != null && row >= 0 && row < model.getKnown().known.size()) {
				selected = model.getKnown().known.get(row).id();
			}
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return column == VALUE;
		}

		/** The user picked a state, or typed a number. */
		@Override
		public void setValueAt(Object wanted, int row, int column) {
			Value v = model.getKnown().known.get(row);
			String text = wanted == null ? "" : wanted.toString();
			Editor editor = (Editor) getColumnModel().getColumn(VALUE).getCellEditor();
			if (text.equals(editor.first)) {
				return;
			}
			int state = editor.box.isEditable() ? say.stateNames(v.column).indexOf(text) : editor.box.getSelectedIndex();
			Double number = state >= 0 ? null : say.typedNumber(text);
			state = number == null ? state : model.getKnown().states.get(v.column).of(number);
			if (state >= 0) {
				model.set(v, state, number);
			} else {
				Ui.flow(knownNote, PageWords.html(say.say("notValue", text, say.name(v.column))));
				knownNote.setVisible(true);
			}
		}

		@Override
		public String getToolTipText(MouseEvent e) {
			int row = rowAtPoint(e.getPoint()), column = columnAtPoint(e.getPoint());
			if (row < 0 || column == USE) {
				return null;
			}
			Value v = model.getKnown().known.get(row);
			String text = column == 0 ? v.column + " (" + say.key(v.column, v.row) + ")" : say.value(v);
			return "<html>" + PageWords.html(text) + (isIdle(v) ? "<br>" + PageWords.html(say.say("idleTip")) : "") + "</html>";
		}

		/** The grey in words, also for a screen reader; null for a row that isn't grey for this reason. */
		private String idleTip(Value v) {
			return isIdle(v) ? say.say("idleTip") : null;
		}

		/** Given to the model, but it can't change the answer. */
		private boolean isIdle(Value v) {
			return model.isUsed(v) && !v.used;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			if (isFocusOwner() && getSelectedRow() >= 0) {
				Graphics2D g = Ui.smooth(g0);
				g.setColor(Ui.palette().text());
				g.setStroke(new java.awt.BasicStroke(2f));
				g.draw(new RoundRectangle2D.Double(1, getSelectedRow() * ROW + 1, getWidth() - 2, ROW - 2, 6, 6));
				g.dispose();
			}
		}

		private javax.swing.border.Border line(int row) {
			return BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, row + 1 < getRowCount() ? 1 : 0, 0, Ui.palette().divider()), BorderFactory.createEmptyBorder(0, 10, 0, 6));
		}

		private final class Cell extends DefaultTableCellRenderer {
			private static final long serialVersionUID = 1L;
			private boolean value;

			@Override
			public Component getTableCellRendererComponent(JTable table, Object text, boolean selected, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE);
				super.getTableCellRendererComponent(table, text, false, false, row, column);
				Value v = model.getKnown().known.get(row);
				value = column == VALUE;
				getAccessibleContext().setAccessibleDescription(idleTip(v));
				setFont(Ui.font(value && model.changeOf(v).state != null ? Font.BOLD : Font.PLAIN, Ui.BODY));
				setForeground(!model.isUsed(v) || !v.used ? Ui.palette().mutedText() : Ui.palette().text());
				setBackground(Ui.palette().nodeFill());
				setBorder(BorderFactory.createCompoundBorder(line(row), BorderFactory.createEmptyBorder(0, 0, 0, value ? 14 : 0)));
				return this;
			}

			/** A small arrow says that the value can be changed. */
			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				if (value) {
					Graphics2D g = Ui.smooth(g0);
					double x = getWidth() - 13, y = getHeight() / 2.0 - 1.5;
					Path2D arrow = new Path2D.Double();
					arrow.moveTo(x - 4, y - 1);
					arrow.lineTo(x, y + 3);
					arrow.lineTo(x + 4, y - 1);
					g.setColor(Ui.palette().mutedText());
					g.setStroke(Ui.line(1.4f));
					g.draw(arrow);
					g.dispose();
				}
			}
		}

		private final class Tick extends JCheckBox implements TableCellRenderer {
			private static final long serialVersionUID = 1L;

			Tick() {
				setBorderPainted(true);
			}

			public Component getTableCellRendererComponent(JTable table, Object on, boolean selected, boolean focus, int row, int column) {
				setSelected(Boolean.TRUE.equals(on));
				setBackground(Ui.palette().nodeFill());
				setBorder(line(row));
				getAccessibleContext().setAccessibleName(say.say("head.use") + ", " + say.place(AskPage.this.model.getKnown().known.get(row)));
				getAccessibleContext().setAccessibleDescription(idleTip(AskPage.this.model.getKnown().known.get(row)));
				return this;
			}
		}

		/** The states of the column; for numbers the user can also type one. */
		private final class Editor extends DefaultCellEditor {
			private static final long serialVersionUID = 1L;

			private final JComboBox<String> box;
			/** What was there at first: leaving it is no change. */
			private String first;

			@SuppressWarnings("unchecked")
			Editor() {
				super(Ui.combo("askValue", say.say("head.value")));
				box = (JComboBox<String>) getComponent();
				setClickCountToStart(1);
			}

			@Override
			public Component getTableCellEditorComponent(JTable table, Object value, boolean selected, int row, int column) {
				Value v = model.getKnown().known.get(row);
				List<String> names = say.stateNames(v.column);
				boolean numbers = model.getKnown().states.get(v.column).isNumbers();
				super.getTableCellEditorComponent(table, value, selected, row, column);
				box.setModel(new DefaultComboBoxModel<String>(names.toArray(new String[0])));
				box.setEditable(numbers);
				first = names.get(model.stateOf(v));
				box.setSelectedIndex(model.stateOf(v));
				return box;
			}
		}
	}
}
