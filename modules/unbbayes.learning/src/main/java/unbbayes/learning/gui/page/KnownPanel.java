package unbbayes.learning.gui.page;

import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.StructureConstraints;

/**
 * The lines of <i>What you already know</i> as rows to edit: two variables, what is known about them, and a button that
 * takes the line away. Lines that can't all hold are marked, with the variables that are in the way.
 */
class KnownPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle words;
	private final KnownLines known;
	private final Supplier<List<String>> variables;
	private final Runnable changed;
	private final JPanel rows = new JPanel(new GridBagLayout());
	final List<Row> shown = new ArrayList<Row>();
	final JButton add = new JButton();
	final LearnStep.Warning warning = new LearnStep.Warning();
	/** Shows while a line has a box that nothing was chosen in */
	final LearnStep.Text unfinished = new LearnStep.Text();
	final KnownPicture picture;
	/** Where the focus was last sent; a test has no window to give it. */
	Component focused;

	/**
	 * @param known     the lines, which this panel changes
	 * @param variables the variables that are learned, asked for each time
	 * @param changed   what to do after each change
	 */
	KnownPanel(ResourceBundle words, KnownLines known, Supplier<List<String>> variables, Runnable changed) {
		super(new GridBagLayout());
		this.words = words;
		this.known = known;
		this.variables = variables;
		this.changed = changed;
		setOpaque(false);
		setName("knownPanel");

		LearnStep.Card card = new LearnStep.Card();
		rows.setOpaque(false);
		card.add(rows);
		add.setName("addLine");
		add.setText(words.getString("addLine"));
		add.addActionListener(e -> {
			known.lines.add(new KnownLines.Line());
			rebuild();
			focus(shown.get(shown.size() - 1).first);
			changed.run();
		});
		JPanel under = new JPanel(new java.awt.BorderLayout());
		under.setOpaque(false);
		under.add(add, java.awt.BorderLayout.WEST);
		card.add(under);
		unfinished.setName("unfinished");
		unfinished.setText(words.getString("knownUnfinished"));
		card.add(unfinished);
		add(card, row(0));
		warning.setName("knownWarning");
		add(warning, row(1));
		picture = new KnownPicture(words, known, this::drawn);
		add(picture, row(2));
		rebuild();
	}

	/** Shows the lines as they are now, also after the variables of the step before changed. */
	void rebuild() {
		rows.removeAll();
		shown.clear();
		List<String> names = variables.get();
		for (int i = 0; i < known.lines.size(); i++) {
			shown.add(new Row(i, known.lines.get(i), names));
		}
		mark();
		revalidate();
		repaint();
	}

	/** Sets the colours again, for a new theme. */
	void restyle() {
		mark();
	}

	/** Takes a line that was drawn on the picture; rows with nothing chosen give way to it. */
	private void drawn(KnownLines.Line line) {
		for (KnownLines.Line old : known.lines) {
			if (line.kind == old.kind && line.first.equals(old.first) && line.second.equals(old.second)) {
				return;
			}
		}
		known.lines.removeIf(old -> old.first == null && old.second == null);
		known.lines.add(line);
		rebuild();
		focus(shown.get(shown.size() - 1).first);
		changed.run();
	}

	/** Says whether the lines can all hold, and marks those that can't. */
	private void mark() {
		boolean empty = false;
		for (KnownLines.Line line : known.lines) {
			empty |= line.first == null || line.second == null;
		}
		unfinished.setVisible(empty);
		unfinished.setForeground(CanvasPalette.current().mutedText());
		List<String> names = variables.get();
		StructureConstraints facts = known.constraints(names);
		List<String> both = null;
		for (String[] arc : facts.getRequiredArcs()) {
			if (!facts.isAllowed(arc[0], arc[1])) {
				both = Arrays.asList(arc);
				break;
			}
		}
		List<String> circle = facts.getCircle();
		String problem = null;
		boolean same = false;
		for (KnownLines.Line line : known.lines) {
			same |= isOneVariable(line);
		}
		if (same) {
			problem = words.getString("knownSameVariable");
		} else if (both != null) {
			problem = MessageFormat.format(words.getString("problem.REQUIRED_AND_FORBIDDEN"), String.join(", ", both));
		} else if (!circle.isEmpty()) {
			problem = MessageFormat.format(words.getString("problem.CIRCLE_WITH_ORDER"), String.join(", ", circle));
		}
		Set<KnownLines.Line> cannotHold = new HashSet<KnownLines.Line>();
		for (Row row : shown) {
			boolean wrong = same ? isOneVariable(row.line)
					: both != null ? isAbout(row.line, names, both)
							: problem != null && KnownLines.inCircle(row.line, names, circle);
			if (wrong) {
				cannotHold.add(row.line);
			}
			for (JComponent box : new JComponent[] { row.first, row.kind, row.second }) {
				// twice the colour: FlatLaf fades a single one while the box has no focus
				Color mark = CanvasPalette.current().warning();
				box.putClientProperty("JComponent.outline", wrong ? new Color[] { mark, mark } : null);
				box.getAccessibleContext().setAccessibleDescription(wrong ? problem : null);
				box.repaint();
			}
		}
		picture.show(names, cannotHold);
		warning.setVisible(problem != null);
		warning.title.setText(words.getString(same ? "knownSameTitle" : "knownCannotHold"));
		warning.title.setForeground(CanvasPalette.current().text());
		warning.text.setText(problem == null ? "" : problem);
		warning.text.setForeground(CanvasPalette.current().text());
	}

	/** A line about one variable and itself says nothing, which the person has to hear. */
	private static boolean isOneVariable(KnownLines.Line line) {
		return line.first != null && line.first.equals(line.second) && !KnownLines.EVERY_OTHER.equals(line.first);
	}

	/** Whether the line requires or rules out this arc. */
	private static boolean isAbout(KnownLines.Line line, List<String> names, List<String> arc) {
		for (String[] pair : line.pairs(names)) {
			boolean same = line.kind == KnownLines.Kind.BEFORE ? pair[1].equals(arc.get(0)) && pair[0].equals(arc.get(1))
					: pair[0].equals(arc.get(0)) && pair[1].equals(arc.get(1));
			if (same) {
				return true;
			}
		}
		return false;
	}

	private void focus(Component component) {
		focused = component;
		component.requestFocusInWindow();
	}

	private static GridBagConstraints row(int y) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = y;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(UIScale.scale(4), 0, UIScale.scale(4), 0);
		return c;
	}

	/** One line: its three boxes and the button that takes it away. */
	final class Row {
		final KnownLines.Line line;
		final JComboBox<String> first, second;
		final JComboBox<KnownLines.Kind> kind = new JComboBox<KnownLines.Kind>(KnownLines.Kind.values());
		final JButton remove = new JButton("\u00d7");

		Row(int index, KnownLines.Line line, List<String> names) {
			this.line = line;
			int number = index + 1;
			first = side(line.first, names, "firstVariable", number, false);
			first.addActionListener(e -> {
				line.first = (String) first.getSelectedItem();
				tell(first, false);
				edited();
			});
			kind.setName("kind" + number);
			kind.setRenderer(new DefaultListCellRenderer() {
				private static final long serialVersionUID = 1L;

				@Override
				public Component getListCellRendererComponent(JList<?> list, Object value, int at, boolean picked,
						boolean focus) {
					return super.getListCellRendererComponent(list, words.getString("line." + ((KnownLines.Kind) value).name()),
							at, picked, focus);
				}
			});
			kind.setSelectedItem(line.kind);
			kind.getAccessibleContext().setAccessibleName(MessageFormat.format(words.getString("lineKind"), number));
			second = side(line.second, names, "secondVariable", number, true);
			kind.addActionListener(e -> {
				line.kind = (KnownLines.Kind) kind.getSelectedItem();
				tell(second, true);
				second.repaint();
				edited();
			});
			second.addActionListener(e -> {
				line.second = (String) second.getSelectedItem();
				tell(second, true);
				edited();
			});
			remove.setName("removeLine" + number);
			remove.putClientProperty("JButton.buttonType", "borderless");
			remove.getAccessibleContext().setAccessibleName(MessageFormat.format(words.getString("removeLine"), number));
			remove.setToolTipText(remove.getAccessibleContext().getAccessibleName());
			remove.addActionListener(e -> {
				known.lines.remove(line);
				rebuild();
				// the line that moved up, so that the keyboard goes on where it was
				focus(shown.isEmpty() ? add : shown.get(Math.min(index, shown.size() - 1)).remove);
				changed.run();
			});
			GridBagConstraints c = new GridBagConstraints();
			c.gridy = index;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(UIScale.scale(3), 0, UIScale.scale(3), UIScale.scale(8));
			c.weightx = 1;
			rows.add(first, c);
			rows.add(kind, c);
			rows.add(second, c);
			c.weightx = 0;
			c.insets = new Insets(0, 0, 0, 0);
			rows.add(remove, c);
		}

		private JComboBox<String> side(String chosen, List<String> names, String word, int number, boolean isSecond) {
			JComboBox<String> box = new JComboBox<String>(names.toArray(new String[0]));
			box.addItem(KnownLines.EVERY_OTHER);
			// a variable that was left out since stays in its line, which the step then says
			if (chosen != null && !chosen.equals(KnownLines.EVERY_OTHER) && !names.contains(chosen)) {
				box.addItem(chosen);
			}
			box.setSelectedItem(chosen);
			box.setName(word + number);
			box.setRenderer(new DefaultListCellRenderer() {
				private static final long serialVersionUID = 1L;

				@Override
				public Component getListCellRendererComponent(JList<?> list, Object value, int at, boolean picked,
						boolean focus) {
					return super.getListCellRendererComponent(list, said((String) value, isSecond), at, picked, focus);
				}
			});
			box.getAccessibleContext().setAccessibleName(MessageFormat.format(words.getString(word), number));
			// a long name must not push the other boxes off the page
			box.setPrototypeDisplayValue("Tuberculosis or Cancer");
			box.setToolTipText(chosen == null ? null : said(chosen, isSecond));
			return box;
		}

		/** What a box reads for a value. <i>Can't point to every other</i> would read as <i>to some of them</i>. */
		String said(String value, boolean isSecond) {
			if (value == null) {
				return words.getString("chooseVariable");
			}
			if (!KnownLines.EVERY_OTHER.equals(value)) {
				return value;
			}
			return words.getString(isSecond && line.kind == KnownLines.Kind.CANT ? "anyOther" : "everyOther");
		}

		private void tell(JComboBox<String> box, boolean isSecond) {
			String value = (String) box.getSelectedItem();
			box.setToolTipText(value == null ? null : said(value, isSecond));
		}

		private void edited() {
			mark();
			changed.run();
		}
	}
}
