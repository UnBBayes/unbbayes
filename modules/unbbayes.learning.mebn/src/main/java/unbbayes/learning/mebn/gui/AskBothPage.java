package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.mebn.gui.AskBothModel.Answers;
import unbbayes.learning.mebn.gui.AskBothModel.Question;

/**
 * Asks the original and the learned model of a check the same question (#3024; picture 15 of docs/design/mebn-learning-0.3.md): the questions on the left,
 * the two answers side by side on the right. All it shows is {@link AskBothModel}'s, in the words of {@link AskBothWords}.
 */
final class AskBothPage extends JPanel implements AskModel.Listener {

	private static final long serialVersionUID = 1L;

	private static final int ROW = 32, MATCHES = 6;

	private final AskBothWords say;
	private final AskBothModel model;
	private final JPanel list = Ui.panel(new BorderLayout()), answerArea = Ui.panel(new BorderLayout()), form;
	private final JButton another;
	private final JComboBox<String> attribute;
	private final JTextField thing = new JTextField(9);
	private final JLabel found = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
	private final DefaultListModel<String> names = new DefaultListModel<String>();
	private final JList<String> matches = new JList<String>(names);
	private final JScrollPane matchesPane = new JScrollPane(matches);
	private ComparePage.Rows questions;
	/** The rows of {@link #questions}. */
	private List<List<String>> cells;
	/** The page selects a row itself; that isn't the user choosing. */
	private boolean filling;

	/** The parts of the window's bottom line. */
	final JLabel status = Ui.status();
	final JButton cancel, copy, ask;

	AskBothPage(final AskBothWords say, final AskPage.Copier copier) {
		super(new BorderLayout());
		this.say = say;
		this.model = say.model;
		setOpaque(false);
		setName("askBothPage");
		final CanvasPalette p = Ui.palette();
		status.setName("status");
		cancel = AskPage.button(Ui.button(say.words.getString("cancel")), "cancel", new Runnable() {
			public void run() {
				model.cancel();
			}
		});
		copy = AskPage.button(Ui.button(say.say("copy")), "copyAnswers", new Runnable() {
			public void run() {
				boolean copied = copier.copy(say.copy());
				status.setForeground(copied ? p.mutedText() : p.warning());
				status.setText(say.say(copied ? "copied" : "copyFailed"));
			}
		});
		ask = AskPage.button(Ui.primary(say.say("ask")), "main", new Runnable() {
			public void run() {
				model.ask();
			}
		});
		another = AskPage.button(Ui.button(say.say("new")), "newQuestion", new Runnable() {
			public void run() {
				openForm(null);
			}
		});
		attribute = Ui.combo("askBothAttribute", say.say("attribute"));
		for (String a : model.attributes()) {
			attribute.addItem(a);
		}
		attribute.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				showMatches();
			}
		});
		prepareThings();
		JButton close = AskPage.button(Ui.button(say.words.getString("cancel")), "closeQuestion", new Runnable() {
			public void run() {
				closeForm();
			}
		});
		form = Ui.column(Ui.row(8, attribute, Ui.push(), close), Ui.gap(6), Ui.row(8, label(), thing), Ui.gap(4), found, Ui.gap(4), matchesPane);
		form.setName("askBothForm");
		form.setVisible(false);
		another.setVisible(!model.attributes().isEmpty());
		JPanel left = Ui.card(false, Ui.text(say.say("questions"), Font.BOLD, Ui.SECTION, p.text()), Ui.gap(8), list, Ui.gap(10), another, form);
		answerArea.setName("askBothAnswers");
		JPanel both = Ui.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.fill = GridBagConstraints.BOTH;
		c.weighty = 1;
		c.weightx = .36;
		c.insets = new Insets(0, 0, 0, 14);
		both.add(AskPage.narrow(left), c);
		c.weightx = .64;
		c.insets = new Insets(0, 0, 0, 0);
		both.add(AskPage.narrow(answerArea), c);
		JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
		sheet.setLayout(new BorderLayout(0, 12));
		sheet.add(Ui.column(Ui.flowing(PageWords.html(say.say("title")), Font.BOLD, Ui.TITLE, p.text()), Ui.gap(3), Ui.flowing(PageWords.html(say.say("line")), Font.PLAIN, Ui.BODY, p.mutedText())),
				BorderLayout.NORTH);
		sheet.add(both);
		JScrollPane page = new JScrollPane(sheet);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.getVerticalScrollBar().setUnitIncrement(16);
		add(page);
		model.setListener(this);
		refresh();
	}

	// ---- a new question

	private JLabel label() {
		JLabel label = Ui.body(say.say("thing"));
		label.setLabelFor(thing);
		return label;
	}

	private void prepareThings() {
		thing.setName("askBothThing");
		thing.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		thing.setMaximumSize(new Dimension(Integer.MAX_VALUE, thing.getPreferredSize().height));
		thing.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				showMatches();
			}

			public void removeUpdate(DocumentEvent e) {
				showMatches();
			}

			public void changedUpdate(DocumentEvent e) {
				showMatches();
			}
		});
		thing.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) { // Enter: the one with this name, or the only one that matches
				String typed = thing.getText().trim();
				List<String> all = model.thingsOf((String) attribute.getSelectedItem());
				if (all.contains(typed)) {
					add(typed);
				} else if (names.size() == 1) {
					add(names.get(0));
				}
			}
		});
		thing.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
		thing.getActionMap().put("close", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				closeForm();
			}
		});
		thing.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toMatches");
		thing.getActionMap().put("toMatches", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				if (!names.isEmpty()) {
					matches.setSelectedIndex(Math.max(0, matches.getSelectedIndex()));
					matches.requestFocusInWindow();
				}
			}
		});
		found.setName("askBothFound");
		matches.setName("askBothMatches");
		matches.getAccessibleContext().setAccessibleName(say.say("matches"));
		matches.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		matches.setBackground(Ui.palette().nodeFill());
		matches.setForeground(Ui.palette().text());
		matches.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		matches.setVisibleRowCount(MATCHES);
		matches.setPrototypeCellValue("M");
		matches.setCellRenderer(new AskPage.MatchCell());
		matches.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				addSelected();
			}
		});
		matches.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "add");
		matches.getActionMap().put("add", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				addSelected();
			}
		});
		matchesPane.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		matchesPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	}

	/** Shows the fields of a new question. @param about the attribute to begin with, or null */
	void openForm(String about) {
		if (about != null) {
			attribute.setSelectedItem(about);
		}
		thing.setText("");
		showMatches();
		another.setVisible(false);
		form.setVisible(true);
		(about == null ? attribute : thing).requestFocusInWindow();
		revalidate();
	}

	private void closeForm() {
		form.setVisible(false);
		another.setVisible(true);
		another.requestFocusInWindow();
		revalidate();
	}

	/** The things whose name has the typed text; those that begin with it come first. */
	private void showMatches() {
		String typed = thing.getText().trim().toLowerCase(say.locale);
		List<String> first = new ArrayList<String>(), then = new ArrayList<String>(), all = model.thingsOf((String) attribute.getSelectedItem());
		for (String name : all) {
			int at = name.toLowerCase(say.locale).indexOf(typed);
			if (at >= 0) {
				(at == 0 ? first : then).add(name);
			}
		}
		first.addAll(then);
		names.clear();
		for (String name : first.subList(0, Math.min(MATCHES, first.size()))) {
			names.addElement(name);
		}
		Ui.flow(found, PageWords.html(first.isEmpty() ? say.say("noThing", typed) : say.say(first.size() > MATCHES ? "things" : "things.few", first.size())));
		found.setForeground(first.isEmpty() ? Ui.palette().warning() : Ui.palette().mutedText());
		matchesPane.setVisible(!names.isEmpty());
		matchesPane.setMaximumSize(new Dimension(Integer.MAX_VALUE, matchesPane.getPreferredSize().height));
		revalidate();
		repaint();
	}

	private void addSelected() {
		if (matches.getSelectedIndex() >= 0) {
			add(matches.getSelectedValue());
		}
	}

	private void add(String name) {
		closeForm();
		model.add((String) attribute.getSelectedItem(), name);
		(ask.isEnabled() ? ask : another).requestFocusInWindow(); // the fields are gone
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
		showQuestions();
		answerArea.removeAll();
		answerArea.add(Ui.column(answers().toArray(new JComponent[0])), BorderLayout.NORTH);
		boolean busy = model.getWorking() != null, onAsk = ask.isFocusOwner() || copy.isFocusOwner(), onCancel = cancel.isFocusOwner();
		status.setForeground(Ui.palette().mutedText());
		status.setText(say.status());
		cancel.setVisible(busy);
		if (busy && onAsk) {
			cancel.requestFocusInWindow(); // a button that is off or gone would keep the keyboard from the window
		}
		ask.setEnabled(model.canAsk());
		copy.setEnabled(say.canCopy());
		if (!busy && (onCancel || onAsk && !ask.isEnabled() && !copy.isEnabled())) {
			(copy.isEnabled() ? copy : ask.isEnabled() ? ask : questions).requestFocusInWindow();
		}
		revalidate();
		repaint();
	}

	/** The table is built again only for another question on the list, so that it keeps the keyboard. */
	private void showQuestions() {
		final List<Question> all = model.getQuestions();
		if (questions == null || cells.size() != all.size()) {
			cells = new ArrayList<List<String>>();
			for (Question q : all) {
				cells.add(say.cells(q));
			}
			boolean focused = questions != null && questions.isFocusOwner();
			questions = new ComparePage.Rows("askBothQuestions", say.say("questions"), Arrays.asList(say.say("head.question"), PageWords.format(say.words, say.locale, "compare.head.apart")), cells, null, null,
					PageWords.format(say.words, say.locale, "compare.tip"), 1);
			questions.setRowHeight(ROW);
			questions.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
				public void valueChanged(ListSelectionEvent e) {
					if (!filling && !e.getValueIsAdjusting() && questions.getSelectedRow() >= 0) {
						model.choose(model.getQuestions().get(questions.getSelectedRow()));
					}
				}
			});
			list.removeAll();
			list.add(ComparePage.framed(questions));
			list.setVisible(!all.isEmpty());
			if (focused) {
				questions.requestFocusInWindow();
			}
		}
		for (int i = 0; i < cells.size(); i++) {
			cells.set(i, say.cells(all.get(i)));
			for (int column = 0; column < cells.get(i).size(); column++) {
				questions.setValueAt(cells.get(i).get(column), i, column); // a screen reader reads the model
			}
		}
		int at = all.indexOf(model.getChosen());
		if (at >= 0 && questions.getSelectedRow() != at) {
			filling = true;
			questions.setRowSelectionInterval(at, at);
			filling = false;
		}
	}

	private List<JComponent> answers() {
		CanvasPalette p = Ui.palette();
		List<JComponent> parts = new ArrayList<JComponent>();
		Question q = model.getChosen();
		if (q == null) {
			parts.add(AskPage.named(Ui.card(false, muted(say.say(model.attributes().isEmpty() ? "nothing" : "choose"))), "askBothNothing"));
			return parts;
		}
		String failed = say.failed(q);
		if (failed != null) {
			parts.add(AskPage.named(Ui.card(true, AskPage.text(failed)), "askBothFailed"));
			parts.add(Ui.gap(12));
		}
		JLabel title = Ui.flowing(PageWords.html(say.name(q)), Font.BOLD, Ui.SECTION, p.text());
		title.setName("askBothQuestion");
		List<JComponent> card = new ArrayList<JComponent>(Arrays.<JComponent>asList(title, Ui.gap(3), small(say.say("alone"))));
		if (q.getAlone() != null) {
			show(card, q.getAlone());
		}
		parts.add(AskPage.named(Ui.card(false, card.toArray(new JComponent[0])), "askBothAlone"));
		parts.add(Ui.gap(12));
		card = new ArrayList<JComponent>(Arrays.<JComponent>asList(Ui.flowing(PageWords.html(say.say("known")), Font.BOLD, Ui.SECTION, p.text()), Ui.gap(3)));
		String none = say.noKnown(q);
		if (none != null) {
			card.add(muted(none));
		} else {
			JLabel values = small(say.values(q, false));
			values.setName("askBothValues");
			values.setToolTipText("<html><body style='width:360px'>" + PageWords.html(say.values(q, true)) + "</body></html>");
			card.add(values);
			show(card, q.getKnown());
		}
		parts.add(AskPage.named(Ui.card(false, card.toArray(new JComponent[0])), "askBothKnown"));
		return parts;
	}

	private void show(List<JComponent> card, Answers a) {
		card.add(Ui.gap(10));
		if (a.isFailed()) {
			card.add(Ui.flowing(PageWords.html(say.none(a)).replace("\n", " <br>"), Font.PLAIN, Ui.BODY, Ui.palette().warning()));
			return;
		}
		card.add(bars(a));
		card.add(Ui.gap(8));
		JLabel apart = small(say.apart(a));
		apart.setToolTipText(PageWords.format(say.words, say.locale, "compare.tip"));
		card.add(apart);
		if (say.leftOut(a) != null) {
			card.add(Ui.gap(8));
			card.add(Ui.flowing(PageWords.html(say.leftOut(a)).replace("\n", " <br>"), Font.PLAIN, Ui.BODY, Ui.palette().warning()));
		}
	}

	/** For each value the original's probability and the learned model's, one above the other. */
	private JPanel bars(Answers a) {
		CanvasPalette p = Ui.palette();
		JPanel all = Ui.panel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		for (int i = 0; i < a.states.size(); i++) {
			String state = a.states.get(i);
			JLabel name = Ui.text(state, Font.BOLD, Ui.BODY, p.text());
			name.setToolTipText(Ui.escaped(state));
			name.setMinimumSize(new Dimension(60, name.getPreferredSize().height));
			name.setPreferredSize(new Dimension(Math.min(name.getPreferredSize().width, 170), name.getPreferredSize().height));
			c.gridx = 0;
			c.gridy = 2 * i;
			c.gridheight = 2;
			c.weightx = 0;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.anchor = GridBagConstraints.CENTER;
			c.insets = new Insets(i == 0 ? 0 : 10, 0, 0, 18);
			all.add(name, c);
			c.gridheight = 1;
			for (int side = 0; side < 2; side++) {
				double part = (side == 0 ? a.original : a.learned).get(i);
				String model = say.say(side == 0 ? "original" : "learned"), percent = say.percent(part, 1);
				JLabel which = Ui.body(model), number = Ui.body(percent);
				which.getAccessibleContext().setAccessibleName(say.say("spoken", state, model, percent));
				int above = side == 0 && i > 0 ? 10 : 0;
				c.gridy = 2 * i + side;
				c.gridx = 1;
				c.weightx = 0;
				c.fill = GridBagConstraints.NONE;
				c.anchor = GridBagConstraints.WEST;
				c.insets = new Insets(above, 0, 2, 14);
				all.add(which, c);
				c.gridx = 2;
				c.anchor = GridBagConstraints.EAST;
				c.insets = new Insets(above, 0, 2, 10);
				all.add(number, c);
				c.gridx = 3;
				c.weightx = 1;
				c.fill = GridBagConstraints.HORIZONTAL;
				c.insets = new Insets(above, 0, 2, 20);
				all.add(new AskPage.Bar(part, side == 0 ? p.arc() : p.accent()), c);
			}
		}
		all.setMaximumSize(new Dimension(Integer.MAX_VALUE, all.getPreferredSize().height));
		return all;
	}

	private static JLabel small(String text) {
		return Ui.flowing(PageWords.html(text), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
	}

	private static JLabel muted(String text) {
		return Ui.flowing(PageWords.html(text), Font.PLAIN, Ui.BODY, Ui.palette().mutedText());
	}
}
