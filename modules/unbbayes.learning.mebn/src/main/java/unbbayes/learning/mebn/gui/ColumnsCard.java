package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.json.JSONObject;

import unbbayes.draw.CanvasPalette;

/**
 * What stands in place of a page until the user answers it: on Columns (#3019, #3030) <i>Learning settings…</i> or the question before a long run, and on
 * Review the one before it is learned again (#3022). Esc goes back. It is part of the window, not a dialog, so it can't take the focus from another program.
 */
abstract class ColumnsCard extends JPanel {

	private static final long serialVersionUID = 1L;

	final DataWords say;
	final ColumnWords words;
	private JButton main;

	private ColumnsCard(DataWords say, ColumnWords words, final Runnable back) {
		super(new BorderLayout());
		this.say = say;
		this.words = words;
		setOpaque(false);
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "back");
		getActionMap().put("back", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				back.run();
			}
		});
	}

	/** @return the button that Ctrl+Enter presses */
	JButton getMain() {
		return main;
	}

	/** @return what gets the keyboard when the card opens */
	abstract Component first();

	/** The program said how long learning takes, or the theme changed. */
	abstract void refresh();

	final void show(final int width, JButton primary, JComponent... parts) {
		main = primary;
		removeAll();
		JPanel card = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(width, super.getPreferredSize().height); // as high as its text is now
			}
		};
		card.setOpaque(false);
		card.add(Ui.pad(Ui.card(false, parts), 18, 20, 18, 20));
		JPanel left = Ui.panel(new BorderLayout());
		left.add(card, BorderLayout.WEST);
		add(Ui.pad(left, 24, 24, 0, 24), BorderLayout.NORTH);
		revalidate();
		repaint();
	}

	static JButton act(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}

	private static JLabel title(String s) {
		JLabel l = Ui.text(s, Font.BOLD, Ui.TITLE - 2, Ui.palette().text());
		l.setName("cardTitle");
		return l;
	}

	/** <i>Learning settings…</i>. Nothing changes before OK. */
	static final class Settings extends ColumnsCard {

		private static final long serialVersionUID = 1L;

		interface Actions {
			void use(LearnSettings settings);

			/** Works out the time with these, which aren't used yet. */
			void time(LearnSettings settings);

			void cancel();
		}

		private final LearnSettings before;
		private final TimeCheck time;
		private final JRadioButton two = new JRadioButton(), three = new JRadioButton(), bdeu1 = new JRadioButton(), cell1 = new JRadioButton();
		private final JCheckBox most = new JCheckBox();
		/** What the user wants, also while no link can use it. */
		private boolean mostCommon;
		private final JTextField cases, seed;
		private JButton ok;
		/** The dates that order the rows, or null. */
		private final JSONObject date;
		private final List<String> units = new ArrayList<String>();
		private JComboBox<String> unit;
		private JSpinner test;
		private JLabel of;

		/** @param date the column of dates to test on, as check.json has it, or null */
		Settings(DataWords say, ColumnWords words, LearnSettings before, JSONObject date, TimeCheck time, final Actions actions) {
			super(say, words, new Runnable() {
				public void run() {
					actions.cancel();
				}
			});
			this.before = before;
			this.time = time;
			this.date = date;
			setName("settingsCard");
			CanvasPalette p = Ui.palette();
			ButtonGroup group = new ButtonGroup(), priors = new ButtonGroup();
			for (JRadioButton b : new JRadioButton[] { two, three, bdeu1, cell1 }) {
				(b == two || b == three ? group : priors).add(b);
				b.setOpaque(false);
				b.setFont(Ui.font(Font.PLAIN, Ui.BODY));
				b.setForeground(p.text());
			}
			two.setName("parents2");
			three.setName("parents3");
			(before.getParents() == LearnSettings.MOST_PARENTS ? three : two).setSelected(true);
			bdeu1.setName("priorBDeu1");
			bdeu1.setText(say.format("priorUsual", LearnSettings.BDEU1));
			cell1.setName("priorCell1");
			cell1.setText(LearnSettings.CELL1);
			cell1.getAccessibleContext().setAccessibleDescription(say.get("priorFewer") + " " + say.get("priorPerson"));
			for (JRadioButton b : new JRadioButton[] { bdeu1, cell1 }) {
				b.getAccessibleContext().setAccessibleName(say.get("prior") + ": " + b.getText());
			}
			(LearnSettings.CELL1.equals(before.getPrior()) ? cell1 : bdeu1).setSelected(true);
			mostCommon = before.isMostCommon();
			most.setName("mostCommon");
			most.setOpaque(false);
			most.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			most.setForeground(p.text());
			most.setText(say.get("mostCommon"));
			most.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					mostCommon = most.isSelected();
					actions.time(before.withMostCommon(mostCommon));
					refresh();
				}
			});
			cases = field("fewestCases", before.getFewestCases());
			seed = field("seed", before.getSeed());
			ok = act(Ui.primary(say.get("ok")), "main", new Runnable() {
				public void run() {
					actions.use(chosen());
				}
			});
			List<JComponent> parts = new ArrayList<JComponent>();
			parts.add(title(say.get("settingsTitle")));
			parts.add(Ui.gap(16));
			parts.add(Ui.text(say.get("mostParents"), Font.BOLD, Ui.BODY, p.text()));
			parts.add(Ui.gap(6));
			parts.add(two);
			parts.add(Ui.gap(4));
			parts.add(three);
			parts.add(Ui.pad(Ui.column(Ui.caption(say.get("parentsThree"))), 1, 24, 0, 0));
			parts.add(Ui.gap(12));
			parts.add(most);
			parts.add(Ui.gap(14));
			parts.add(Ui.text(say.get("prior"), Font.BOLD, Ui.BODY, p.text()));
			parts.add(Ui.gap(6));
			parts.add(bdeu1);
			parts.add(Ui.gap(4));
			parts.add(cell1);
			parts.add(Ui.pad(Ui.column(Ui.caption(say.get("priorFewer")), Ui.gap(2), Ui.caption(say.get("priorPerson"))), 1, 24, 0, 0));
			parts.add(Ui.gap(14));
			parts.add(Ui.row(18, labelled("fewestCases", cases), labelled("seed", seed), Ui.push()));
			JComponent periods = periods();
			if (periods != null) {
				parts.add(Ui.gap(14));
				parts.add(periods);
			}
			parts.add(Ui.gap(18));
			parts.add(Ui.row(10, Ui.push(), act(Ui.button(say.get("cancel")), "cancelSettings", new Runnable() {
				public void run() {
					actions.cancel();
				}
			}), ok));
			refresh();
			show(500, ok, parts.toArray(new JComponent[0]));
		}

		private JComponent labelled(String key, JTextField field) {
			JLabel l = Ui.caption(say.get(key));
			l.setLabelFor(field);
			return Ui.column(l, Ui.gap(3), field);
		}

		private JTextField field(String name, long value) {
			JTextField f = new JTextField(Long.toString(value), 14);
			f.setName(name);
			f.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			f.setMaximumSize(f.getPreferredSize());
			f.getAccessibleContext().setAccessibleName(say.get(name));
			f.getDocument().addDocumentListener(new DocumentListener() {
				public void insertUpdate(DocumentEvent e) {
					check();
				}

				public void removeUpdate(DocumentEvent e) {
					check();
				}

				public void changedUpdate(DocumentEvent e) {
					check();
				}
			});
			return f;
		}

		private void check() {
			ok.setEnabled(number(cases) >= 0 && number(seed) >= 0);
		}

		/** @return a whole number that isn't negative, or -1 */
		private static long number(JTextField f) {
			String s = f.getText().trim();
			return s.matches("[0-9]{1,9}") ? Long.parseLong(s) : -1;
		}

		private JSONObject by(String period) {
			return date.getJSONObject("by").getJSONObject(period);
		}

		/** <i>Test on the last 3 months of 12</i>, or null when there is nothing to choose. */
		private JComponent periods() {
			DefaultComboBoxModel<String> names = new DefaultComboBoxModel<String>();
			for (String u : new String[] { "month", "week", "day" }) {
				if (date != null && date.optJSONObject("by") != null && date.getJSONObject("by").optJSONObject(u) != null && by(u).optInt("periods") > 1) {
					units.add(u);
					names.addElement(say.get("period." + u));
				}
			}
			if (units.isEmpty()) {
				return null;
			}
			unit = new JComboBox<String>(names);
			unit.setName("period");
			unit.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			unit.getAccessibleContext().setAccessibleName(say.get("periods"));
			unit.setMaximumSize(unit.getPreferredSize());
			test = new JSpinner();
			test.setName("testPeriods");
			test.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			of = Ui.body("");
			int at = Math.max(0, units.indexOf(before.getPeriod() != null ? before.getPeriod() : date.optString("proposed")));
			unit.setSelectedIndex(at);
			counted(before.getPeriod() != null ? before.getTestPeriods() : 0);
			unit.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					counted(0);
				}
			});
			return Ui.row(8, Ui.body(say.get("periods")), test, unit, of, Ui.push());
		}

		private void counted(int n) {
			JSONObject now = by(units.get(unit.getSelectedIndex()));
			int most = now.getInt("periods") - 1, usual = Math.max(1, Math.min(most, now.optInt("test", 1)));
			test.setModel(new SpinnerNumberModel(n < 1 || n > most ? usual : n, 1, most, 1));
			test.setMaximumSize(new Dimension(70, test.getPreferredSize().height));
			of.setText(say.format("periodsOf", most + 1));
		}

		private LearnSettings chosen() {
			LearnSettings s = before.withParents(three.isSelected() ? LearnSettings.MOST_PARENTS : LearnSettings.FEWEST_PARENTS).withMostCommon(mostCommon)
					.withPrior(cell1.isSelected() ? LearnSettings.CELL1 : LearnSettings.BDEU1).withCasesAndSeed((int) number(cases), number(seed));
			if (unit == null) {
				return s;
			}
			String u = units.get(unit.getSelectedIndex());
			int n = (Integer) test.getValue();
			return u.equals(date.optString("proposed")) && n == by(u).optInt("test") ? s.withPeriods(null, 0)
					: s.withDate(TablesCheck.nameOf(date)).withPeriods(u, n);
		}

		@Override
		Component first() {
			return two.isSelected() ? two : three;
		}

		@Override
		void refresh() {
			two.setText(words.parents(time, LearnSettings.FEWEST_PARENTS));
			three.setText(words.parents(time, LearnSettings.MOST_PARENTS));
			boolean possible = time.getEstimate() == null || time.getEstimate().isMostCommonPossible();
			most.setEnabled(possible);
			most.setSelected(possible && mostCommon);
			most.setToolTipText(say.get(possible ? "mostCommonTip" : "mostCommonNone"));
			most.getAccessibleContext().setAccessibleDescription(most.getToolTipText());
		}
	}

	/** The question on the page Review before everything is learned again with a change to the model. Nothing has changed yet. */
	static final class Again extends ColumnsCard {

		private static final long serialVersionUID = 1L;

		interface Actions {
			/** @return why it can't be learned now, or null */
			String problem();

			/** @return how long it takes, or what is waited for */
			String time();

			boolean canLearn();

			void learn();

			/** @return whether something about the tables must be decided on the page Data first */
			boolean mustDecide();

			void openData();

			void back();
		}

		private final Actions actions;
		private final JLabel time;
		private final JButton back, learn;

		/**
		 * @param title the question
		 * @param lines what it means, each a paragraph
		 * @param backTo what the button that goes back says
		 */
		Again(DataWords say, ColumnWords words, String title, List<String> lines, String backTo, final Actions actions) {
			super(say, words, new Runnable() {
				public void run() {
					actions.back();
				}
			});
			this.actions = actions;
			setName("againCard");
			CanvasPalette p = Ui.palette();
			List<JComponent> parts = new ArrayList<JComponent>();
			JLabel head = Ui.wrapped(title, 370, Ui.TITLE - 2, p.text());
			head.setFont(Ui.font(Font.BOLD, Ui.TITLE - 2));
			head.setName("cardTitle");
			parts.add(head);
			parts.add(Ui.gap(12));
			int i = 0;
			for (String s : lines) {
				JLabel l = Ui.wrapped(s, 350, Ui.BODY, p.text());
				l.setName("line" + i++);
				parts.add(l);
				parts.add(Ui.gap(8));
			}
			time = Ui.wrapped(" ", 350, Ui.BODY, p.text());
			time.setName("againTime");
			parts.add(time);
			parts.add(Ui.gap(18));
			back = act(Ui.button(backTo), "backToReview", new Runnable() {
				public void run() {
					actions.back();
				}
			});
			learn = act(Ui.primary(say.get("again.learn")), "main", new Runnable() {
				public void run() {
					if (actions.mustDecide()) {
						actions.openData();
					} else {
						actions.learn();
					}
				}
			});
			parts.add(Ui.row(10, Ui.push(), back, learn));
			refresh();
			show(520, learn, parts.toArray(new JComponent[0]));
		}

		@Override
		Component first() {
			return learn.isEnabled() ? learn : back;
		}

		@Override
		void refresh() {
			String problem = actions.problem();
			time.setText(Ui.wrapped(problem == null ? actions.time() : problem, 350, Ui.BODY, Ui.palette().text()).getText());
			time.setForeground(problem == null ? Ui.palette().text() : Ui.palette().warning());
			learn.setText(say.get(actions.mustDecide() ? "again.openData" : "again.learn"));
			learn.setEnabled(actions.mustDecide() || actions.canLearn());
		}
	}

	/** The question after <b>Learn</b> when the run would be long, or need much of the computer's memory. Nothing has started yet. */
	static final class Question extends ColumnsCard {

		private static final long serialVersionUID = 1L;

		interface Actions {
			void learn();

			void useTwo();

			void back();
		}

		Question(DataWords say, ColumnWords words, TimeCheck.Estimate estimate, int parents, final Actions actions) {
			super(say, words, new Runnable() {
				public void run() {
					actions.back();
				}
			});
			setName("questionCard");
			CanvasPalette p = Ui.palette();
			boolean three = parents == LearnSettings.MOST_PARENTS, large = estimate.isTooLarge(parents), large2 = !estimate.isTooLong(parents) || estimate.seconds(parents) < 0;
			String needs = say.format("memoryAbout", words.memory(estimate.bytes(parents)));
			List<String> lines = new ArrayList<String>();
			if (three) {
				double two = estimate.seconds(LearnSettings.FEWEST_PARENTS);
				lines.add(two < 0 ? say.get("longWithThreeOnly") : say.format("longWithThree", words.time(two)));
			} else {
				lines.add(say.get("longFewer"));
			}
			if (large) {
				String computer = estimate.computer() < 0 ? "" : say.format("largeComputer", words.memory(estimate.computer()));
				lines.add((large2 ? computer : say.format("largeText", needs) + " " + computer).trim());
			}
			lines.add(say.get("longStop"));
			List<JComponent> parts = new ArrayList<JComponent>();
			parts.add(title(large2 ? say.format("largeTitle", needs) : say.format("longTitle", words.time(estimate.seconds(parents)))));
			parts.add(Ui.gap(12));
			int i = 0;
			for (String s : lines) {
				if (!s.isEmpty()) {
					JLabel l = Ui.wrapped(s, 350, Ui.BODY, p.text());
					l.setName("line" + i++);
					parts.add(l);
					parts.add(Ui.gap(8));
				}
			}
			parts.add(Ui.gap(10));
			JButton back = act(Ui.button(say.get("backToColumns")), "backToColumns", new Runnable() {
				public void run() {
					actions.back();
				}
			});
			JButton go = act(Ui.primary(say.get(three ? "learnWithThree" : "learnAnyway")), "main", new Runnable() {
				public void run() {
					actions.learn();
				}
			});
			parts.add(!three ? Ui.row(10, Ui.push(), back, go) : Ui.row(10, Ui.push(), back, act(Ui.button(say.get("useTwo")), "useTwo", new Runnable() {
				public void run() {
					actions.useTwo();
				}
			}), go));
			show(520, go, parts.toArray(new JComponent[0]));
		}

		@Override
		Component first() {
			return getMain();
		}

		@Override
		void refresh() {
			// it is about the numbers it was opened with
		}
	}
}
