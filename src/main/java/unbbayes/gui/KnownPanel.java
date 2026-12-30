package unbbayes.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Container;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Problem;
import unbbayes.actions.NumberAnswer;
import unbbayes.actions.NumberOrStates;
import unbbayes.controller.SENController;
import unbbayes.controller.WindowAnswer;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.NumberPicture;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.PercentText;

/**
 * What is believed about one number of a compiled network, and what the user knows about it (#4031, docs/design/numeric-nodes.md,
 * <i>Beliefs</i>): its curve with the one from before any evidence, its average, the chance of a value or more, and <i>Nothing yet</i>,
 * <i>It is</i> and <i>From ... to</i>.
 * <p>
 * It has no numbers of its own: they come from the {@link WindowAnswer}, as those on the card do. What was typed is used on
 * <i>Enter</i> or when the field is left. If it can't be used, it stays in the field, marked, with the reason below it, and the evidence
 * from before stays too.
 * <p>
 * It is an ordinary panel. {@link NumberAnswerPanel} gives it to other programs, to look only. {@link NumberWindow} shows it in Core 4.x. {@link BeliefDetails} shows it in Core 5.0 (#2989), as wide as the panel beside the
 * canvas, which has a title, a cross and a place of its own for {@link #getClose() why the numbers are close}.
 */
final class KnownPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Where the evidence about the number goes, and who refuses it. */
	interface Evidence {

		/** @return what the user has said about the number, also if the numbers don't count it yet; null for nothing */
		NumericFinding getWanted(ProbabilisticNode number);

		/** @return null, or why this isn't used. Who finds that out only later calls {@link KnownPanel#refused} */
		String observe(ProbabilisticNode number, NumericFinding finding);

		/** @return whether the last refusal was because the ends of a range make a table too large */
		boolean isRefusedAsTooLarge();
	}

	private static final int WIDE = 290;
	/** Beside the canvas, until it has its width. */
	private static final int NARROW = 254;
	/** The widest field there, so that both ends of a range fit in a line. */
	private static final int FIELD = 50, LIST = 60;
	private static final int TALL = 130;

	private final transient SENController controller;
	private final transient Evidence evidence;
	/** whether it is part of the panel beside the canvas */
	private final boolean beside;
	/** whether nothing can be observed in it: it has no question, and says itself why the numbers are close */
	private final boolean lookOnly;
	/** called when what is shown needs another height */
	private final transient Runnable resized;
	private transient ProbabilisticNode node;
	/** what was typed after <i>Chance of</i>, for each number while the window is open */
	private final transient Map<Node, String> asked = new IdentityHashMap<Node, String>();

	private final JLabel title = new JLabel();
	private final Picture picture = new Picture();
	private final JLabel note = new JLabel();
	private final Text sentence = new Text("knownSentence", false);
	private final Text why = new Text("knownWhy", true);
	/** only for steps: what a value counts as */
	private final Text counts = new Text("knownCounts", true);
	/** if nearly all of the answer is in one wide step */
	private final JLabel farOff = new JLabel(DistributionPanel.word("knownFarOff"));
	private final Text farOffWhy = new Text("knownFarOffWhy", false);
	private final JButton addSteps = DistributionPanel.link("knownAddSteps", "knownAddSteps");
	/** below that button if a later round was canceled, until the next answer */
	private final Text someSteps = new Text("knownSomeSteps", false);
	private int someStepsFor;
	private transient ProbabilisticNode someStepsOf;
	private final JPanel chanceRow = row();
	private final JLabel chance = new JLabel();
	/** beside the canvas, the line for the chance if a long unit leaves no room for it */
	private final JPanel chanceBelow = row();
	private final JRadioButton nothing = radio("knownNothing");
	private final JRadioButton value = radio("knownValue");
	private final JRadioButton range = radio("knownFrom");
	private final JLabel asks;
	private final JPanel question = new JPanel();
	private final Text refusal = new Text("knownRefusal", false);
	/** The last reason that {@link #refusal} got from {@link #say}. */
	private transient String refusalShown;
	/** Why a number that the panel no longer shows couldn't be observed. */
	private transient String refusedElsewhere;
	/** What the rows were made for, see {@link #rowsKey()}. */
	private transient String rowsFor;
	private final JButton swap = DistributionPanel.link("knownSwap", "knownSwap");
	/** the nearest range that needs no other steps */
	private final JButton wider = DistributionPanel.link("knownWider", "knownSwap");
	private transient NumericFinding fits;
	private final JLabel closeTitle = new JLabel();
	private final Text closeWhy = new Text("knownCloseWhy", true);

	/** a text field, or for a number that has only steps a list of their ends */
	private JComponent from = new JTextField();
	private JComponent to = new JTextField();
	private JComponent limit = new JTextField();
	private JTextField is = new JTextField();

	/** what the fields show */
	private transient NumericFinding shown;
	/** the choice and the texts that were used last, so that they aren't tried twice, for example when the focus leaves after Enter */
	private String tried;
	/** what the calculation refused last, and for which answer of the window; null if nothing was, or after that */
	private transient NumericFinding refusedFinding;
	private int refusedFor;
	private String[] close = { null, null };
	/** whether the sentence below the question is about <i>Add steps there</i>; the next answer takes it away */
	private boolean isAboutSteps;
	/** after that, a field that loses the focus because it is removed changes nothing */
	private boolean closed;
	/** while the program fills the fields */
	private boolean filling;

	/** @param moreSteps cuts the step that holds nearly all of the answer about a number, and returns null or why it can't */
	KnownPanel(SENController controller, Function<ProbabilisticNode, String> moreSteps, Runnable close, Runnable resized) {
		this(controller, new Evidence() {
			@Override
			public NumericFinding getWanted(ProbabilisticNode number) {
				return controller.getAnswer().getObserved(number);
			}

			@Override
			public String observe(ProbabilisticNode number, NumericFinding finding) {
				return controller.observe(number, finding);
			}

			@Override
			public boolean isRefusedAsTooLarge() {
				return controller.isRefusedAsTooLarge();
			}
		}, moreSteps, close, resized);
	}

	/** A panel that shows the answer and takes no evidence, as wide as what holds it. */
	static KnownPanel toLookAt(SENController controller, Runnable resized) {
		return new KnownPanel(controller, null, number -> null, null, resized);
	}

	/** @param close for the cross and <i>Esc</i>; null if it is part of the panel beside the canvas */
	KnownPanel(SENController controller, Evidence evidence, Function<ProbabilisticNode, String> moreSteps, Runnable close, Runnable resized) {
		this.controller = controller;
		this.lookOnly = evidence == null;
		this.evidence = lookOnly ? new Evidence() {
			@Override
			public NumericFinding getWanted(ProbabilisticNode number) {
				return controller.getAnswer().getObserved(number);
			}

			@Override
			public String observe(ProbabilisticNode number, NumericFinding finding) {
				throw new IllegalStateException("This panel only shows the answer");
			}

			@Override
			public boolean isRefusedAsTooLarge() {
				return false;
			}
		} : evidence;
		this.beside = close == null;
		this.resized = resized;
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		setOpaque(false);
		int edge = UIScale.scale(12);
		if (!beside) {
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), edge, edge, edge));
		}
		title.setName("knownTitle");
		title.setIcon(new CurveIcon());
		title.setIconTextGap(UIScale.scale(6));
		JPanel top = row();
		if (!beside) {
			JButton cross = DistributionPanel.cross("knownClose", "knownClose.close");
			cross.addActionListener(e -> close.run());
			top.add(title);
			top.add(Box.createHorizontalGlue());
			top.add(cross);
		} else if (lookOnly) {
			top.add(title);
			top.add(Box.createHorizontalGlue());
		}
		note.setName("knownNote");
		farOff.setName("knownFarOff");
		chance.setName("knownChanceIs");
		swap.addActionListener(e -> swap());
		wider.addActionListener(e -> observe(fits, from, to));
		addSteps.addActionListener(e -> {
			String refused = moreSteps.apply(node);
			if (refused != null) {
				say(refused);
				isAboutSteps = true;
				refusedFor = getAnswer().getRenewals();
			}
		});
		closeTitle.setName("knownCloseTitle");
		question.setLayout(new BoxLayout(question, BoxLayout.PAGE_AXIS));
		question.setOpaque(false);
		asks = new JLabel(DistributionPanel.word("knownQuestion"));
		ButtonGroup one = new ButtonGroup();
		one.add(nothing);
		one.add(value);
		one.add(range);
		nothing.addActionListener(e -> commit(true));
		value.addActionListener(e -> chosen(is));
		range.addActionListener(e -> chosen(from));
		for (JComponent each : new JComponent[] { top, picture, note, farOff, farOffWhy, addSteps, someSteps, sentence, why, chanceRow, chanceBelow, asks, question, refusal, swap, wider, closeTitle, closeWhy }) {
			each.setAlignmentX(LEFT_ALIGNMENT);
			int above = each == asks || each == closeTitle ? beside ? 22 : 10 : each == picture || each == question || each == note ? 2 : 6;
			if (each != top && each != picture) {
				each.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(above), 0, 0, 0));
			}
			if (!lookOnly || each != addSteps && each != someSteps && each != asks && each != question && each != refusal && each != swap
					&& each != wider) {
				add(each);
			}
		}
		asks.setName("knownQuestion");
		if (beside) {
			return; // Esc belongs to the window
		}
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
		getActionMap().put("close", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				close.run();
			}
		});
	}

	ProbabilisticNode getNode() {
		return node;
	}

	/** Puts the chance at the end of its line, or below it. */
	private void placeChance() {
		if (!beside || node == null) {
			return;
		}
		chance.getParent().remove(chance);
		int needed = chanceRow.getPreferredSize().width + chance.getFontMetrics(plain().deriveFont(Font.BOLD)).stringWidth(
				new PercentText(1, locale()).format(1)) + UIScale.scale(6);
		if (needed <= textWidth()) {
			chanceRow.add(chance);
		} else {
			chanceBelow.add(chance);
		}
		chanceBelow.setVisible(chanceRow.isVisible() && chance.getParent() == chanceBelow);
	}

	private int textWidth() {
		return !beside ? UIScale.scale(WIDE) : getWidth() > 0 ? getWidth() : UIScale.scale(NARROW);
	}

	/** Beside the canvas, the heights of the texts follow from the width of the panel. */
	@Override
	public void setBounds(int x, int y, int width, int height) {
		boolean other = width != getWidth();
		super.setBounds(x, y, width, height);
		if (beside && other) {
			placeChance();
			revalidate();
		}
	}

	/** Shows another number. What was typed about the one before, and not used, is gone. */
	void show(ProbabilisticNode number) {
		node = number;
		makeRows();
		fill();
		showAnswer();
	}

	/** Shows the present answer. A text that couldn't be used stays while the evidence about this number is the same. */
	void refresh() {
		if (getAnswer().getNumberBefore(node) != null && !rowsKey().equals(rowsFor)) {
			asked.remove(node); // it was a value of the old scale
			show(node); // its unit, type or steps were changed in Model
		} else if (shown != evidence.getWanted(node)) {
			fill();
		} else if (refusedFinding != null && refusedFor != getAnswer().getRenewals()) {
			// the reason came from the evidence of another answer. The text isn't used, so it stays marked; Enter tries it again
			String still = controller.whyNever(node, refusedFinding);
			refusedFinding = null;
			tried = null;
			refusalShown = still == null ? null : withUnits(still);
			refusal.say(still == null ? "" : "! " + refusalShown);
			refusal.setVisible(still != null);
			wider.setVisible(false);
		} else if (isAboutSteps && refusedFor != getAnswer().getRenewals()) {
			say(null);
		}
		showAnswer();
	}

	void focusFirst() {
		is.requestFocusInWindow();
	}

	/** The user canceled <i>Add steps there</i> when some steps were in place already. Nothing went wrong, so it is ordinary text. */
	void saySomeSteps() {
		someSteps.say(DistributionPanel.word("knownSomeSteps"));
		someSteps.setVisible(true);
		someStepsFor = getAnswer().getRenewals();
		someStepsOf = node;
		resized.run();
	}

	private WindowAnswer getAnswer() {
		return controller.getAnswer();
	}

	private NumericType getType() {
		return node.getNumericPart().getType();
	}

	private static Locale locale() {
		return Locale.getDefault();
	}

	/** @return whether only the probability of each step is known, so that a range can only end where a step does */
	private boolean isOfSteps() {
		NumberAnswer before = getAnswer().getNumberBefore(node);
		return before != null && before.getLikelyStep() != null;
	}

	// ---- the fields

	/** @return the unit, the kind of number and, if only steps can be asked for, where they end */
	private String rowsKey() {
		String key = getType().getUnit() + " " + getType().isWhole();
		return isOfSteps() ? key + ends(0) + ends(1) + ends(2) : key;
	}

	private void makeRows() {
		rowsFor = rowsKey();
		boolean steps = isOfSteps();
		String unit = getType().getUnit();
		is = field("knownIs", 5);
		from = steps ? list("knownFrom", ends(0)) : field("knownFrom", 5);
		to = steps ? list("knownTo", ends(1)) : field("knownTo", 5);
		limit = steps ? list("knownLimit", ends(2)) : field("knownLimit", 5);
		describe(is, "knownValue", unit);
		describe(from, "knownFrom", unit);
		describe(to, "knownTo", unit);
		describe(limit, "knownChance", unit);
		JPanel first = row();
		put(first, nothing);
		JPanel valueRow = row();
		put(valueRow, value, is);
		JPanel rangeRow = row();
		put(rangeRow, range, from, new JLabel(DistributionPanel.word("knownTo")), to);
		if (unit != null) {
			put(valueRow, new JLabel(unit));
			put(rangeRow, new JLabel(unit));
		}
		question.removeAll();
		question.add(first);
		if (steps) { // first what fits the steps
			question.add(rangeRow);
			question.add(valueRow);
			counts.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(24), 0, 0));
			question.add(counts);
		} else {
			question.add(valueRow);
			question.add(rangeRow);
		}
		for (Component each : question.getComponents()) {
			((JComponent) each).setAlignmentX(LEFT_ALIGNMENT);
		}
		chanceRow.removeAll();
		put(chanceRow, new JLabel(DistributionPanel.word("knownChance")), limit,
				new JLabel(unit == null ? DistributionPanel.word("knownOrMore") : GraphPane.text("knownOrMoreUnit", unit)));
		chanceRow.add(Box.createHorizontalGlue());
		chanceRow.add(chance);
		if (beside) {
			useFont(this);
		}
	}

	/** @return the text with each unit on the line of its number */
	private String withUnits(String text) {
		String unit = getType().getUnit();
		return unit == null ? text : text.replaceAll("(?<=\\d) (?=" + Pattern.quote(unit) + ")", "\u00a0");
	}

	private static JPanel row() {
		JPanel row = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		row.setLayout(new BoxLayout(row, BoxLayout.LINE_AXIS));
		row.setOpaque(false);
		return row;
	}

	private static void put(JPanel row, JComponent... parts) {
		for (JComponent each : parts) {
			if (row.getComponentCount() > 0) {
				row.add(Box.createHorizontalStrut(UIScale.scale(6)));
			}
			row.add(each);
		}
		row.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, UIScale.scale(3), 0));
	}

	/** @return the font of the panel beside the canvas, or of the small window */
	private Font plain() {
		return beside ? PartButton.font(Font.PLAIN, 13) : UIManager.getFont("Label.font");
	}

	/** Beside the canvas, all words have the size of that panel. */
	private void useFont(Container in) {
		for (Component each : in.getComponents()) {
			if (each instanceof JLabel || each instanceof JRadioButton || each instanceof JTextField || each instanceof JComboBox) {
				each.setFont(plain());
			} else if (each instanceof JPanel) {
				useFont((Container) each);
			}
		}
	}

	private static JRadioButton radio(String key) {
		JRadioButton radio = new JRadioButton(DistributionPanel.word(key));
		radio.setName(key + "Choice");
		radio.setOpaque(false);
		return radio;
	}

	private static void describe(JComponent field, String key, String unit) {
		field.getAccessibleContext().setAccessibleName(DistributionPanel.word(key) + (unit == null ? "" : ", " + unit));
	}

	private JTextField field(String name, int columns) {
		JTextField field = new JTextField(columns) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				Dimension size = super.getPreferredSize();
				return beside ? new Dimension(UIScale.scale(FIELD), size.height) : size;
			}

			@Override
			public Dimension getMaximumSize() {
				return getPreferredSize();
			}
		};
		field.setName(name);
		field.setFont(plain());
		field.setMinimumSize(field.getPreferredSize());
		field.addActionListener(e -> used(field, true));
		field.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				// from one end to the other, the range isn't complete yet
				boolean between = field == from && e.getOppositeComponent() == to || field == to && e.getOppositeComponent() == from;
				if (!e.isTemporary() && !between) {
					used(field, false);
				}
			}
		});
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				typed(field);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				typed(field);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// not in a plain text
			}
		});
		return field;
	}

	private JComboBox<String> list(String name, List<String> ends) {
		JComboBox<String> list = new JComboBox<String>(ends.toArray(new String[0])) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				Dimension size = super.getPreferredSize();
				return beside ? new Dimension(Math.min(size.width, UIScale.scale(LIST)), size.height) : size;
			}

			@Override
			public Dimension getMaximumSize() {
				return getPreferredSize();
			}
		};
		list.setName(name);
		list.addActionListener(e -> {
			if (!filling) {
				keepOrder(list);
				typed(list);
				used(list, true);
			}
		});
		return list;
	}

	/** In lists, the other end moves on, so that every choice is a range. */
	private void keepOrder(JComboBox<?> changed) {
		if (changed == limit) {
			return;
		}
		int first = ((JComboBox<?>) from).getSelectedIndex();
		int last = ((JComboBox<?>) to).getSelectedIndex();
		if (first > last) { // the same place in both lists is one step
			filling = true;
			((JComboBox<?>) (changed == from ? to : from)).setSelectedIndex(changed == from ? first : last);
			filling = false;
		}
	}

	/**
	 * @param which 0: where each step begins, 1: where each one ends, 2: where two meet
	 * @return in words that {@link #textOf} gives back; empty for an end that isn't there
	 */
	private List<String> ends(int which) {
		BinEdges steps = node.getNumericPart().getEdges();
		double[] shownSteps = getAnswer().getNumberBefore(node).getValues(); // without the steps outside that have no probability
		List<String> ends = new ArrayList<String>();
		int last = shownSteps.length - 1;
		for (int i = which == 0 ? 0 : 1; i <= (which == 1 ? last : last - 1); i++) {
			double end = shownSteps[i];
			ends.add(!steps.isEdge(end) ? "" : NumberTexts.typed(which == 1 && getType().isWhole() ? end - 1 : end));
		}
		return ends;
	}

	private static String textOf(JComponent field) {
		if (field instanceof JComboBox) {
			Object chosen = ((JComboBox<?>) field).getSelectedItem();
			return chosen == null ? "" : chosen.toString();
		}
		return ((JTextField) field).getText().trim();
	}

	private static void setText(JComponent field, String text) {
		if (field instanceof JComboBox) {
			((JComboBox<?>) field).setSelectedItem(text);
		} else {
			((JTextField) field).setText(text);
		}
	}

	/** The fields get what is observed now. */
	private void fill() {
		shown = evidence.getWanted(node);
		write(shown);
		say(null);
	}

	private void write(NumericFinding shown) {
		filling = true;
		boolean isValue = shown != null && shown.isValue();
		(shown == null ? nothing : isValue ? value : range).setSelected(true);
		is.setText(isValue ? NumberTexts.typed(shown.getLow()) : "");
		if (from instanceof JTextField) {
			setText(from, shown == null || isValue ? "" : NumberTexts.typed(shown.getLow()));
			setText(to, shown == null || isValue ? "" : NumberTexts.typed(shown.getHigh()));
		} else {
			JComboBox<?> ends = (JComboBox<?>) to;
			((JComboBox<?>) from).setSelectedIndex(0);
			ends.setSelectedIndex(ends.getItemCount() - 1);
			if (shown != null && !isValue) {
				setText(from, NumberTexts.typed(shown.getLow())); // an open end isn't in the list: the outer one stays
				setText(to, NumberTexts.typed(shown.getHigh()));
			}
		}
		String was = asked.get(node);
		setText(limit, was != null ? was : firstLimit());
		filling = false;
		tried = present();
	}

	/** @return the first limit that another node uses; for a number that has only steps, where the last one begins; empty if there is none */
	private String firstLimit() {
		BinEdges steps = node.getNumericPart().getEdges();
		for (int i = 1; i < steps.getBinCount(); i++) {
			if (steps.getOrigin(i) == BinEdges.Origin.THRESHOLD) {
				return NumberTexts.typed(steps.getEdge(i));
			}
		}
		int ends = limit instanceof JComboBox ? ((JComboBox<?>) limit).getItemCount() : 0;
		return ends == 0 ? "" : ((JComboBox<?>) limit).getItemAt(ends - 1).toString();
	}

	/** Typing chooses the line that the field is in. */
	private void typed(JComponent field) {
		if (filling || field == limit) {
			return;
		}
		(field == is ? value : range).setSelected(true);
	}

	private void chosen(JComponent field) {
		field.requestFocusInWindow();
		if (!textOf(field).isEmpty()) {
			commit(true);
		}
	}

	/**
	 * <i>Enter</i>, or the field was left.
	 * @param again whether something that was refused is tried again
	 */
	private void used(JComponent field, boolean again) {
		if (closed) {
			return;
		}
		if (field == limit) {
			asked.put(node, textOf(limit));
			showChance();
		} else {
			commit(again);
		}
	}

	private String present() {
		return nothing.isSelected() ? "" : value.isSelected() ? "= " + textOf(is) : "from " + textOf(from) + " to " + textOf(to);
	}

	// ---- observing

	/**
	 * Uses what was typed and not used yet, as if its field was left. Call it before the panel shows something else.
	 *
	 * @return why what the fields have for this number isn't used, or null if nothing is wrong with it
	 */
	String leave() {
		if (node == null) {
			return null;
		}
		ProbabilisticNode left = node;
		refusedElsewhere = null;
		asked.put(node, textOf(limit));
		commit(false);
		return node != left ? refusedElsewhere : refusal.isVisible() ? refusalShown : null;
	}

	/** What is typed now isn't used, also when its field loses the focus because the panel goes away. */
	void forgetTyped() {
		tried = present();
	}

	/** From now on nothing is used, also when a field loses the focus because it is removed. */
	void close() {
		closed = true;
	}

	/** @param again whether something that was refused is tried again: other evidence may have changed, or it was only canceled */
	private void commit(boolean again) {
		String now = present();
		if (closed || now.equals(tried) && !(again && refusal.isVisible())) {
			return;
		}
		tried = now;
		if (nothing.isSelected()) {
			observe(null);
		} else if (value.isSelected()) {
			Problem wrong = CaseLines.problemOf(textOf(is), getType().isWhole(), locale());
			if (wrong != null) {
				say(DistributionPanel.word("numberProblem." + wrong), is);
			} else {
				observe(NumericFinding.value(CaseLines.read(textOf(is), locale())), is);
			}
		} else {
			commitRange();
		}
	}

	private void commitRange() {
		boolean noFrom = textOf(from).isEmpty();
		boolean noTo = textOf(to).isEmpty();
		for (JComponent each : new JComponent[] { from, to }) {
			boolean mayBeEmpty = each instanceof JComboBox || (each == from ? !noTo : !noFrom);
			Problem wrong = CaseLines.problemOf(textOf(each), getType().isWhole(), locale());
			if (wrong != null && !(wrong == Problem.EMPTY && mayBeEmpty)) {
				say(DistributionPanel.word("numberProblem." + wrong), each);
				return;
			}
		}
		double low = noFrom ? Double.NEGATIVE_INFINITY : CaseLines.read(textOf(from), locale());
		double high = noTo ? Double.POSITIVE_INFINITY : CaseLines.read(textOf(to), locale());
		if (low > high) {
			say(DistributionPanel.word("knownOrder"), from, to);
			swap.setVisible(true);
			resized.run();
			return;
		}
		// a real number from 88 to 88 is one value
		observe(low == high && !getType().isWhole() ? NumericFinding.value(low) : NumericFinding.range(low, high), from, to);
	}

	private void observe(NumericFinding finding, JComponent... fields) {
		ProbabilisticNode about = node;
		String refused = evidence.observe(about, finding);
		if (node != about) {
			refusedElsewhere = refused; // the update has put another number into the panel, which has nothing to do with this
		} else if (refused != null) {
			sayRefused(finding, refused, fields);
		} else {
			fill();
			showAnswer();
		}
	}

	/** A calculation that took a while has refused this. The fields show what was observed before, and get the refused text again. */
	void refused(NumericFinding finding, String why) {
		write(finding);
		sayRefused(finding, why, finding.isValue() ? new JComponent[] { is } : new JComponent[] { from, to });
	}

	private void sayRefused(NumericFinding finding, String why, JComponent... fields) {
		say(why, fields);
		refusedFinding = finding;
		refusedFor = getAnswer().getRenewals();
		fits = evidence.isRefusedAsTooLarge() ? ofWholeSteps(finding) : null;
		if (fits != null && (fits.getLow() != finding.getLow() || fits.getHigh() != finding.getHigh())) {
			wider.setText(GraphPane.text("knownUse", NumberTexts.observed(fits, getType())));
			wider.setVisible(true);
			resized.run();
		}
	}

	/** @return the smallest range that has this one and ends where steps do; null for a value, and if that is every number */
	private NumericFinding ofWholeSteps(NumericFinding finding) {
		if (finding.isValue()) {
			return null;
		}
		BinEdges steps = node.getNumericPart().getEdges();
		int more = getType().isWhole() ? 1 : 0;
		int first = 0;
		int last = steps.getBinCount();
		while (first < last - 1 && steps.getEdge(first + 1) <= finding.getLow()) {
			first++;
		}
		while (last > first + 1 && steps.getEdge(last - 1) >= finding.getHigh() + more) {
			last--;
		}
		return first == 0 && last == steps.getBinCount() ? null : NumericFinding.range(first == 0 ? Double.NEGATIVE_INFINITY : steps.getEdge(first),
				last == steps.getBinCount() ? Double.POSITIVE_INFINITY : steps.getEdge(last) - more);
	}

	private void swap() {
		String first = textOf(from);
		filling = true;
		setText(from, textOf(to));
		setText(to, first);
		filling = false;
		commit(true);
	}

	/** @param refused why it isn't used, or null. The fields get an outline */
	private void say(String refused, JComponent... fields) {
		refusedFinding = null;
		isAboutSteps = false;
		for (JComponent each : new JComponent[] { is, from, to }) {
			boolean wrong = refused != null && java.util.Arrays.asList(fields).contains(each);
			each.putClientProperty("JComponent.outline", wrong ? CanvasPalette.current().warning() : null);
			each.getAccessibleContext().setAccessibleDescription(wrong ? refused : null);
		}
		refusal.setVisible(refused != null);
		refusal.setForeground(CanvasPalette.current().warning());
		refusalShown = refused == null ? null : withUnits(refused);
		refusal.say(refused == null ? "" : "! " + refusalShown);
		swap.setVisible(false);
		wider.setVisible(false);
		resized.run();
	}

	// ---- the answer

	private void showAnswer() {
		WindowAnswer answer = getAnswer();
		NumberAnswer now = answer.getNumber(node);
		NumberAnswer before = answer.getNumberBefore(node);
		NumericFinding counted = answer.getObserved(node); // the fields can be ahead of it, until the next update
		boolean isValue = counted != null && counted.isValue();
		if (before != null && now != null && before.isLike(now)) {
			before = null;
		}
		title.setText(node.getLabel());
		title.setFont(getFont().deriveFont(Font.BOLD, getFont().getSize2D() + 2));
		if (beside) {
			asks.setFont(PartButton.font(Font.BOLD, 13));
			asks.setForeground(CanvasPalette.current().text());
			note.setFont(PartButton.font(Font.PLAIN, 12));
		}
		picture.set(now, before, isValue ? counted : null);
		showNote(isValue ? null : now, before);
		String says = NumberTexts.sentence(now, before, counted, getType());
		sentence.say(withUnits(says));
		picture.getAccessibleContext().setAccessibleName(node.getLabel());
		picture.getAccessibleContext().setAccessibleDescription(sentence.getText());
		boolean steps = isOfSteps();
		why.setVisible(steps && !isValue);
		boolean typedValue = shown != null && shown.isValue();
		counts.say(!typedValue ? DistributionPanel.word("knownCounts") : steps ? GraphPane.text("knownCountsAs", withUnits(stepOf(shown.getLow()))) : "");
		why.say(!steps ? "" : DistributionPanel.word(NumberOrStates.hasShares(node) ? "knownShares" : "knownOnlySteps"));
		chanceRow.setVisible(!isValue && !(limit instanceof JComboBox && ((JComboBox<?>) limit).getItemCount() == 0));
		showChance();
		placeChance();
		boolean wide = !isValue && now != null && now.getWideStep() != null;
		showWideStep(now, wide);
		showClose(now, wide);
		revalidate();
		resized.run();
	}

	private void showNote(NumberAnswer now, NumberAnswer before) {
		note.setForeground(CanvasPalette.current().mutedText());
		note.setIcon(null);
		if (before != null && before.isComplete()) {
			note.setIcon(new DashIcon());
			note.setText(DistributionPanel.word("knownBefore"));
		} else if (now != null && now.isComplete() && now.getKind() != NumberAnswer.Kind.STEPS
				&& (now.getLow() > getType().getLow() || now.getHigh() < getType().getHigh())) {
			String unit = getType().getUnit() == null ? "" : " " + getType().getUnit();
			note.setText(GraphPane.text(now.getKind() == NumberAnswer.Kind.CURVE ? "knownPart" : "curvePart", NumberTexts.end(now, now.getLow()),
					NumberTexts.end(now, now.getHigh()) + unit));
		} else {
			note.setText("");
		}
		note.setVisible(!note.getText().isEmpty());
	}

	/** @return the step that holds a value: <i>5 to 10</i>. */
	private String stepOf(double at) {
		BinEdges steps = node.getNumericPart().getEdges();
		int i = steps.binOf(at);
		double low = steps.getEdge(i);
		double high = steps.getEdge(i + 1) - (getType().isWhole() ? 1 : 0);
		return low == high ? NumberTexts.typed(low) : NumberTexts.observed(NumericFinding.range(low, high), getType());
	}

	private void showChance() {
		String text = textOf(limit);
		Problem wrong = CaseLines.problemOf(text, getType().isWhole(), locale());
		boolean marked = wrong != null && wrong != Problem.EMPTY;
		limit.putClientProperty("JComponent.outline", marked ? CanvasPalette.current().warning() : null);
		chance.setFont(plain().deriveFont(marked ? Font.PLAIN : Font.BOLD));
		chance.setForeground(marked ? CanvasPalette.current().warning() : null);
		String is = marked ? DistributionPanel.word("numberProblem." + wrong)
				: wrong != null ? "" : new PercentText(1, locale()).format(getAnswer().getChanceFrom(node, CaseLines.read(text, locale())));
		chance.setText(is);
		chance.setToolTipText(marked ? is : null);
		limit.getAccessibleContext().setAccessibleDescription(is);
	}

	private void showWideStep(NumberAnswer now, boolean wide) {
		farOff.setVisible(wide);
		farOff.setFont(getFont().deriveFont(Font.BOLD));
		farOff.setForeground(CanvasPalette.current().warning());
		farOffWhy.setVisible(wide);
		someSteps.setVisible(someSteps.isVisible() && wide && someStepsFor == getAnswer().getRenewals() && someStepsOf == node);
		addSteps.setVisible(wide && controller.canAddStepsThere(node));
		farOffWhy.say(wide ? withUnits(NumberTexts.wideStepWhy(now)) : "");
	}

	/** @param wide whether something stronger is said already */
	private void showClose(NumberAnswer now, boolean wide) {
		NumericFinding shown = getAnswer().getObserved(node);
		String about = null;
		String reason = wide ? null : split(shown);
		if (!wide && getAnswer().isApproximate(node)) {
			about = DistributionPanel.word("knownClose");
			String close = precision(getAnswer(), node); // the ends of the evidence aren't why it is close
			reason = close == null ? reason : reason == null ? close : close + " " + reason;
		} else if (!wide) {
			String[] loose = shown == null ? NumberTexts.looseEnds(now) : null; // else 9 of 10 isn't there
			about = loose == null ? null : loose[0];
			reason = loose == null ? reason : loose[1];
		}
		close = new String[] { about, reason };
		closeTitle.setVisible(about != null && (!beside || lookOnly));
		closeTitle.setText(about);
		closeTitle.setFont(getFont().deriveFont(Font.BOLD));
		closeWhy.setVisible(reason != null && (!beside || lookOnly));
		closeWhy.say(reason == null ? "" : reason);
	}

	/** @return the title and the sentences that say why the numbers are close, each null for none. Beside the canvas they stand elsewhere */
	String[] getClose() {
		return close;
	}

	/** @return why the numbers of a node are close: which formula uses the value of which number; null if that isn't why */
	static String precision(WindowAnswer answer, Node node) {
		AnswerPrecision precision = answer.getPrecision(node);
		if (precision.isExact() || !(precision.getParent() instanceof ProbabilisticNode)) {
			return null;
		}
		ProbabilisticNode used = (ProbabilisticNode) precision.getParent();
		String steps = String.valueOf(used.getNumericPart().getEdges().getBinCount());
		return used == node ? GraphPane.text("knownCloseItself", node.getLabel(), steps)
				: GraphPane.text("knownCloseOf", precision.getChild().getLabel(), used.getLabel(), steps);
	}

	/** @return that an observed range ends inside a step, so that the calculation has more of them; or null */
	private String split(NumericFinding shown) {
		if (shown == null || shown.isValue()) {
			return null;
		}
		List<String> ends = new ArrayList<String>();
		int more = getType().isWhole() ? 1 : 0;
		if (isInside(shown.getLow())) {
			ends.add(NumberTexts.typed(shown.getLow()));
		}
		if (isInside(shown.getHigh() + more)) {
			ends.add(NumberTexts.typed(shown.getHigh()));
		}
		return ends.isEmpty() ? null : GraphPane.text(ends.size() == 1 ? "knownSplitOne" : "knownSplitTwo", ends.toArray());
	}

	private boolean isInside(double end) {
		return end > getType().getLow() && end < getType().getHigh() && !node.getNumericPart().getEdges().isEdge(end);
	}

	// ---- parts

	/** A text that is as wide as the panel, with some words in bold. It can be selected and copied. */
	private final class Text extends JTextPane {

		private static final long serialVersionUID = 1L;

		private final boolean small;

		Text(String name, boolean small) {
			this.small = small;
			setName(name);
			setEditable(false);
			setFocusable(false);
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
			putClientProperty(HONOR_DISPLAY_PROPERTIES, true);
		}

		void say(String text) {
			setFont(beside && small ? PartButton.font(Font.PLAIN, 12) : plain());
			setMargin(new java.awt.Insets(0, 0, 0, 0));
			if (small) {
				setForeground(CanvasPalette.current().mutedText());
			}
			setText("");
			SimpleAttributeSet style = new SimpleAttributeSet();
			for (String part : text.split("(?=[" + NumberTexts.BOLD + NumberTexts.PLAIN + "])")) {
				if (part.startsWith(NumberTexts.BOLD) || part.startsWith(NumberTexts.PLAIN)) {
					StyleConstants.setBold(style, part.startsWith(NumberTexts.BOLD));
					part = part.substring(1);
				}
				try {
					getDocument().insertString(getDocument().getLength(), part, style);
				} catch (BadLocationException e) {
					throw new IllegalStateException(e); // the end is always there
				}
			}
		}

		/** @see WrappedText#getFontMetrics */
		@Override
		public java.awt.FontMetrics getFontMetrics(Font font) {
			return beside ? WrappedText.trueMetrics(font) : super.getFontMetrics(font);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D own = (Graphics2D) g.create();
			if (beside) {
				own.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			}
			super.paintComponent(own);
			own.dispose();
		}

		@Override
		public Dimension getPreferredSize() {
			int width = textWidth();
			setSize(width, Short.MAX_VALUE); // its height comes from its width
			return new Dimension(width, super.getPreferredSize().height);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}
	}

	private final class Picture extends JComponent {

		private static final long serialVersionUID = 1L;

		private transient NumberAnswer now;
		private transient NumberAnswer before;
		private transient NumericFinding value;

		Picture() {
			setName("knownPicture");
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(textWidth(), UIScale.scale(TALL));
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		void set(NumberAnswer isNow, NumberAnswer was, NumericFinding observed) {
			now = isNow;
			before = was;
			value = observed;
			repaint();
		}

		@Override
		public javax.accessibility.AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJComponent() {
					private static final long serialVersionUID = 1L;

					@Override
					public javax.accessibility.AccessibleRole getAccessibleRole() {
						return javax.accessibility.AccessibleRole.CANVAS;
					}
				};
			}
			return accessibleContext;
		}

		@Override
		protected void paintComponent(Graphics g) {
			Color fill = beside ? CanvasPalette.current().nodeFill() : UIManager.getColor("Panel.background");
			NumberPicture.paintLarge((Graphics2D) g, now, before, value, new Rectangle(1, UIScale.scale(4), getWidth() - 2, getHeight() - UIScale.scale(4)),
					CanvasPalette.current(), fill);
		}
	}

	/** The small curve that stands for a number, as in the list of nodes. */
	private static final class CurveIcon implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			EvidenceTreeCellRenderer.paintCurve(g2, x, y + getIconHeight() / 2.0, CanvasPalette.current().badge(NodeStyle.Kind.CHANCE));
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return EvidenceTreeCellRenderer.GLYPH_SIZE;
		}

		@Override
		public int getIconHeight() {
			return EvidenceTreeCellRenderer.GLYPH_SIZE;
		}
	}

	/** The dashed line of the picture, before its words. */
	private static final class DashIcon implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setColor(CanvasPalette.current().mutedText());
			g2.setStroke(new java.awt.BasicStroke(1.25f, java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_ROUND, 1, new float[] { 4, 3 }, 0));
			g2.drawLine(x, y + getIconHeight() / 2, x + getIconWidth(), y + getIconHeight() / 2);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return 25;
		}

		@Override
		public int getIconHeight() {
			return 10;
		}
	}
}
