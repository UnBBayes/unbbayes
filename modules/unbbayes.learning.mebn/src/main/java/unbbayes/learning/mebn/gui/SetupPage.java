package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.text.DefaultFormatterFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.draw.CanvasPalette;

/** <i>Set up</i> of a check of the learner (#3024): the model to recover, how much data to draw from it, the seed and the run's folder. */
final class SetupPage extends JPanel {

	private static final long serialVersionUID = 1L;

	interface Actions {
		void changeModel();

		void changePopulation();

		void changeFolder();

		/** Asks the program again. */
		void tryAgain();

		/** The seed is another, and with it the folder. */
		void seedChanged();
	}

	/** The reasons that the window has words for, by their codes in python/mebn-learning/docs/e2e.md. */
	static final List<String> REASONS = Arrays.asList("own-instances", "parent-is-given", "no-stated-variable", "no-column", "pairs-not-given", "no-link",
			"several-chains", "chain-too-long");

	private final DataWords say;
	private final CheckSetup setup;
	private final Actions actions;
	private final JPanel sheet = new StartPage.Sheet();
	private final JSpinner seed;
	private JLabel folder;

	SetupPage(DataWords say, CheckSetup setup, Actions actions) {
		super(new BorderLayout());
		this.say = say;
		this.setup = setup;
		this.actions = actions;
		setOpaque(false);
		seed = seed();
		Ui.pad(sheet, 16, 18, 14, 18);
		JScrollPane scroll = new JScrollPane(sheet);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		refresh();
	}

	/** Shows what is chosen, and what the program said about it. */
	void refresh() {
		String focused = Ui.focusedIn(sheet);
		CanvasPalette p = Ui.palette();
		sheet.removeAll();
		sheet.add(Ui.column(Ui.text(say.get("setup.title"), Font.BOLD, Ui.TITLE, p.text()), Ui.gap(3), Ui.text(say.get("setup.line"), Font.PLAIN, Ui.BODY, p.mutedText())),
				BorderLayout.NORTH);
		JPanel halves = Ui.panel(new GridLayout(1, 2, 14, 0));
		halves.add(half(model(), population()));
		EarlierRuns earlier = setup.getEarlier();
		halves.add(earlier != null && earlier.isWorthShowing() ? half(seedAndFolder(), moreData(earlier)) : half(seedAndFolder()));
		JPanel top = Ui.panel(new BorderLayout());
		top.add(halves, BorderLayout.NORTH);
		sheet.add(top);
		sheet.revalidate();
		sheet.repaint();
		Component again = focused == null || focused.isEmpty() ? null : Ui.named(sheet, focused);
		if (again != null) {
			again.requestFocusInWindow();
		}
	}

	/** @return what the status line says */
	String status() {
		if (setup.isBusy()) {
			return say.get("setup.reading");
		}
		CheckSetup.Problem model = setup.getModelProblem(), population = setup.getPopulationProblem();
		if (model != null) {
			return say.get(model.refused ? "setup.modelBad" : "setup.modelNotRead");
		}
		if (population != null) {
			return say.get(population.refused ? "setup.populationBad" : "setup.populationNotRead");
		}
		List<String> problems = setup.request().problems();
		if (!problems.isEmpty()) {
			return say.get("problemPopulation".equals(problems.get(0)) ? "setup.populationFirst" : problems.get(0));
		}
		return say.get(setup.isNothingToLearn() ? "setup.nothing" : !setup.isReady() ? "setup.populationBad" : "setup.ready");
	}

	/** @return whether a run can start */
	boolean canStart() {
		return setup.isReady() && setup.request().problems().isEmpty();
	}

	/** Takes a seed that is still being typed. @return whether it is one */
	boolean commit() {
		try {
			seed.commitEdit();
			return true;
		} catch (ParseException e) {
			return false;
		}
	}

	private static JPanel half(JComponent... cards) {
		JPanel all = null;
		for (int i = cards.length - 1; i >= 0; i--) { // each as wide as the half
			JPanel one = Ui.panel(new BorderLayout(0, 14));
			one.add(cards[i], BorderLayout.NORTH);
			if (all != null) {
				one.add(all);
			}
			all = one;
		}
		return all;
	}

	private static JLabel head(String s) {
		return Ui.text(s, Font.BOLD, Ui.SECTION, Ui.palette().text());
	}

	private static JLabel flowing(String name, String text, boolean warning) {
		JLabel l = Ui.flowing(text, Font.PLAIN, Ui.BODY, warning ? Ui.palette().warning() : Ui.palette().text());
		l.setName(name);
		return l;
	}

	private static JLabel muted(String name, String text) {
		JLabel l = Ui.flowing(Ui.escape(text), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
		l.setName(name);
		return l;
	}

	/** What is wrong with a file in our words, and below them the program's, which may be in another language. The file's folder is in the tooltip of its name. */
	private void problem(List<JComponent> parts, String name, CheckSetup.Problem problem, String refused, String notRead, File file) {
		parts.add(flowing(name, Ui.escape(say.get(problem.refused ? refused : notRead)), true));
		String dir = file.getAbsoluteFile().getParent(), words = dir == null ? problem.words : problem.words.replace(dir + File.separator, "");
		if (!problem.refused && problem.exit != null) {
			words = say.format("setup.ended", problem.exit.toString()) + (words.isEmpty() ? "" : "\n" + words);
		}
		if (!words.isEmpty()) {
			JLabel said = muted(name + "Words", "");
			Ui.flow(said, Ui.escape(words).replace("\n", "<br>"));
			parts.add(Ui.gap(4));
			parts.add(said);
		}
		if (!problem.refused) {
			parts.add(Ui.gap(8));
			parts.add(Ui.row(0, act(Ui.button(say.get("tryAgain")), "tryAgain", null, new Runnable() {
				public void run() {
					actions.tryAgain();
				}
			}), Ui.push()));
		}
	}

	// ---- the model

	private JPanel model() {
		List<JComponent> parts = new ArrayList<JComponent>();
		JLabel name = Ui.text(setup.getModel().getName(), Font.BOLD, Ui.BODY, Ui.palette().text());
		name.setName("model");
		name.setToolTipText(Ui.escaped(setup.getModel().getPath()));
		name.setMinimumSize(new Dimension(40, name.getPreferredSize().height));
		parts.add(head(say.get("setup.model")));
		parts.add(Ui.gap(8));
		parts.add(Ui.row(8, name, Ui.push(), act(Ui.button(say.get("setup.change")), "changeModel", say.get("setup.changeModel"), new Runnable() {
			public void run() {
				actions.changeModel();
			}
		})));
		JSONObject found = setup.getDescribed();
		if (found != null) {
			int arcs = found.getInt("arcs"), learnable = found.getInt("learnable");
			parts.add(Ui.gap(8));
			parts.add(flowing("toLearn", say.format("setup.toLearn", found.getJSONArray("attributes").length(), arcs), false));
			if (arcs > 0) {
				parts.add(Ui.gap(3));
				parts.add(flowing("learnable", learnable == arcs ? say.format("setup.all", arcs) : say.format("setup.some", learnable, arcs), false));
			}
			if (learnable < arcs) {
				JButton why = act(Ui.link(arcs - learnable == 1 ? say.get("setup.whichOne") : say.format("setup.which", arcs - learnable)), "whyNot", null, new Runnable() {
					public void run() {
						setup.reasonsOpen = !setup.reasonsOpen;
						refresh();
					}
				});
				why.getAccessibleContext().setAccessibleDescription(say.get(setup.reasonsOpen ? "detailsOpen" : "detailsClosed"));
				parts.add(Ui.gap(5));
				parts.add(why);
				if (setup.reasonsOpen) {
					parts.add(Ui.gap(5));
					parts.add(Ui.pad(flowing("reasons", reasons(found.getJSONArray("not_learnable")), false), 0, 4, 0, 0));
				}
			}
		} else if (setup.getModelProblem() != null) {
			parts.add(Ui.gap(8));
			problem(parts, "modelProblem", setup.getModelProblem(), "setup.modelBad", "setup.modelNotRead", setup.getModel());
		} else {
			parts.add(Ui.gap(8));
			parts.add(flowing("modelReading", Ui.escape(say.get("setup.reading")), false));
		}
		return Ui.card(false, parts.toArray(new JComponent[0]));
	}

	/** The arcs with the same reason together. */
	private String reasons(JSONArray arcs) {
		Map<String, StringBuilder> by = new LinkedHashMap<String, StringBuilder>();
		for (JSONObject arc : TablesCheck.objects(arcs)) {
			String code = arc.optString("code"), why = REASONS.contains(code) ? say.get("cannot." + code) : arc.optString("reason"); // a later program may have more
			StringBuilder names = by.get(why);
			if (names == null) {
				by.put(why, names = new StringBuilder());
			}
			names.append(names.length() == 0 ? "" : ", ").append(arc.isNull("parent") ? arc.optString("arc") : arc.getString("parent") + "\u00A0→\u00A0" + arc.optString("child"));
		}
		StringBuilder all = new StringBuilder();
		for (Map.Entry<String, StringBuilder> one : by.entrySet()) {
			all.append(all.length() == 0 ? "" : "<br>").append("<b>").append(Ui.escape(one.getValue().toString())).append("</b>: ").append(Ui.escape(one.getKey()));
		}
		return all.toString();
	}

	// ---- the population

	private JPanel population() {
		List<JComponent> parts = new ArrayList<JComponent>();
		parts.add(head(say.get("setup.population")));
		parts.add(Ui.gap(8));
		File file = setup.getPopulation();
		JSONObject found = setup.isWithPopulation() ? setup.getDescribed() : null;
		if (file == null) {
			parts.add(flowing("populationNone", Ui.escape(say.get("setup.populationNone")), false));
		} else if (setup.getPopulationProblem() != null) {
			problem(parts, "populationProblem", setup.getPopulationProblem(), "setup.populationRefused", "setup.populationNotRead", file);
		} else if (found != null) {
			List<Object[]> rows = new ArrayList<Object[]>();
			for (JSONObject thing : TablesCheck.objects(found.getJSONArray("things"))) {
				StringBuilder gives = new StringBuilder();
				for (Object n : thing.getJSONArray("rows")) {
					gives.append(gives.length() == 0 ? "" : " + ").append(say.number(((Number) n).intValue()));
				}
				rows.add(new Object[] { thing.getString("type"), say.number(thing.getInt("many")), gives.toString() });
			}
			parts.add(Ui.grid(new int[] { 170, 100, 140 }, 32, new Object[] { say.get("setup.things"), say.get("setup.many"), say.get("setup.rows") }, rows));
			notes(found, parts);
		}
		parts.add(Ui.gap(10));
		parts.add(Ui.row(0, act(Ui.button(say.get("setup.choosePopulation")), "changePopulation", null, new Runnable() {
			public void run() {
				actions.changePopulation();
			}
		}), Ui.push()));
		if (file != null) {
			JLabel from = muted("populationFile", say.format(found != null ? "setup.populationFrom" : "setup.populationFile", file.getName()));
			from.setToolTipText(Ui.escaped(file.getPath()));
			parts.add(Ui.gap(8));
			parts.add(from);
		}
		return Ui.card(false, parts.toArray(new JComponent[0]));
	}

	/** What the population leaves out. */
	private void notes(JSONObject found, List<JComponent> parts) {
		for (JSONObject no : TablesCheck.objects(found.optJSONArray("no_values"))) {
			parts.add(Ui.gap(8));
			parts.add(flowing("noValues", Ui.escape(say.format("setup.noValues", no.getString("variable"), no.getString("type"))), true));
		}
		List<String> notGiven = TablesCheck.strings(found.optJSONArray("not_given"));
		if (!notGiven.isEmpty()) {
			parts.add(Ui.gap(8));
			parts.add(flowing("notGiven", Ui.escape(say.format("setup.notGiven", say.listed(notGiven), notGiven.size())), false));
		}
		for (JSONObject partly : TablesCheck.objects(found.optJSONArray("partly_given"))) {
			parts.add(Ui.gap(8));
			parts.add(flowing("partlyGiven", Ui.escape(say.format("setup.partlyGiven", partly.getString("variable"), partly.getInt("given"), partly.getInt("of"))), false));
		}
	}

	// ---- the seed and the folder

	private JSpinner seed() {
		final JSpinner s = new JSpinner(new SpinnerNumberModel(Long.valueOf(setup.getSeed()), Long.valueOf(0), Long.valueOf(Long.MAX_VALUE), Long.valueOf(1)));
		JSpinner.NumberEditor editor = new JSpinner.NumberEditor(s, "0"); // no commas: it is a name, not an amount
		editor.getTextField().setFormatterFactory(new DefaultFormatterFactory(new WholeNumber()));
		editor.getTextField().setFocusLostBehavior(JFormattedTextField.COMMIT); // what is no number stays as it was typed, and nothing starts with it
		editor.getTextField().setColumns(8);
		editor.getTextField().setName("seed");
		editor.getTextField().getAccessibleContext().setAccessibleName(say.get("seed"));
		s.setEditor(editor);
		s.setName("seedSpinner");
		s.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		s.setMaximumSize(s.getPreferredSize());
		s.addChangeListener(new ChangeListener() {
			public void stateChanged(ChangeEvent e) {
				setup.setSeed(((Number) s.getValue()).longValue());
				showFolder();
				actions.seedChanged();
			}
		});
		return s;
	}

	/** Takes only a text that is a seed from its first to its last character: a number's own format reads 1,234 as 1 and drops the rest. */
	private static final class WholeNumber extends JFormattedTextField.AbstractFormatter {

		private static final long serialVersionUID = 1L;

		@Override
		public Object stringToValue(String text) throws ParseException {
			String s = text == null ? "" : text.trim();
			if (!s.matches("[0-9]+")) {
				throw new ParseException(s, 0);
			}
			try {
				return Long.valueOf(s);
			} catch (NumberFormatException e) { // too long
				throw new ParseException(s, 0);
			}
		}

		@Override
		public String valueToString(Object value) {
			return value == null ? "" : value.toString();
		}
	}

	private JPanel seedAndFolder() {
		folder = flowing("folder", "", false);
		showFolder();
		return Ui.card(false, head(say.get("seed")), Ui.gap(8), Ui.row(8, seed, act(Ui.button(say.get("setup.newSeed")), "newSeed", null, new Runnable() {
			public void run() {
				seed.setValue(Long.valueOf(1 + (long) (Math.random() * 99999)));
			}
		}), Ui.push()), Ui.gap(6), muted("seedNote", say.get("setup.seedNote")), Ui.gap(16), head(say.get("setup.keepIn")), Ui.gap(6), folder, Ui.gap(8),
				Ui.row(0, act(Ui.button(say.get("setup.change")), "changeFolder", say.get("setup.changeFolder"), new Runnable() {
					public void run() {
						actions.changeFolder();
					}
				}), Ui.push()));
	}

	private void showFolder() {
		if (folder != null) {
			Ui.path(folder, setup.getFolder().getPath());
			folder.setToolTipText(Ui.escaped(setup.getFolder().getPath()));
		}
	}

	// ---- the earlier runs

	/** <i>What more data buys</i>: how close the earlier runs on this model came, the one with the least data first. */
	private JPanel moreData(EarlierRuns earlier) {
		Long seed = earlier.seed();
		List<Object[]> rows = new ArrayList<Object[]>();
		List<JLabel> cells = new ArrayList<JLabel>();
		List<String> tips = new ArrayList<String>();
		for (EarlierRuns.One run : earlier.runs) {
			CompareWords compare = say.compare(run.results, setup.getName());
			CompareWords.Card arcs = compare.cards().get(0), probabilities = compare.cards().get(1);
			List<String> things = new ArrayList<String>();
			for (Map.Entry<String, Integer> thing : run.things.entrySet()) {
				things.add(thing.getKey() + " " + say.number(thing.getValue()));
			}
			List<Object> row = new ArrayList<Object>();
			row.add(cell(say.number(run.many(earlier.thing)), DataWords.join(things, ", "), cells, tips));
			if (seed == null) {
				row.add(cell(String.valueOf(run.seed), null, cells, tips));
			}
			row.add(cell(arcs.value, null, cells, tips));
			row.add(cell(probabilities.value, probabilities.text + ". " + compare.say("tip") + ".", cells, tips));
			rows.add(row.toArray());
		}
		CompareWords compare = say.compare(earlier.runs.get(0).results, setup.getName());
		String arcs = compare.say("arcs"), probabilities = compare.say("probabilities");
		JPanel table = seed == null ? Ui.grid(new int[] { 100, 70, 130, 110 }, 32, new Object[] { earlier.thing, say.get("seed"), arcs, probabilities }, rows)
				: Ui.grid(new int[] { 110, 140, 160 }, 32, new Object[] { earlier.thing, arcs, probabilities }, rows);
		for (int i = 0; i < cells.size(); i++) { // the grid sets its own
			if (tips.get(i) != null) {
				cells.get(i).setToolTipText(Ui.escaped(tips.get(i)));
			}
		}
		table.setName("moreData");
		return Ui.card(false, head(say.get("setup.more")), Ui.gap(6),
				flowing("moreDataLine", seed == null ? say.get("setup.more.seeds") : say.format("setup.more.seed", String.valueOf(seed)), false), Ui.gap(8), table, Ui.gap(8),
				muted("moreDataFrom", say.get("setup.more.from")));
	}

	private static JLabel cell(String text, String tip, List<JLabel> cells, List<String> tips) {
		JLabel l = Ui.text(text, Font.PLAIN, Ui.BODY, Ui.palette().text());
		cells.add(l);
		tips.add(tip);
		return l;
	}

	/** @param spoken what a screen reader calls it when its words alone don't say what it changes, or null */
	private static JButton act(JButton b, String name, String spoken, final Runnable what) {
		b.setName(name);
		if (spoken != null) {
			b.getAccessibleContext().setAccessibleName(spoken);
		}
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}
}
