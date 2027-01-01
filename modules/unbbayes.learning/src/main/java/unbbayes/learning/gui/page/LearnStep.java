package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import unbbayes.learning.StructureConstraints;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.BiFunction;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.api.LearningMethod;
import unbbayes.learning.api.LearningProblem;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.LearningSettings;
import unbbayes.learning.api.LearningScore;
import unbbayes.learning.api.LearningSetting;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Step 3 of <i>Learn a network</i>, <i>How should it learn?</i> ({@code docs/design/learning-2.md}): the method with its
 * settings, the score in words, <i>Check how often each arc comes back</i> and, for K2, the order.
 * <p>
 * The data and the variables come from the steps before, as a builder to fill in. <i>What you already know</i> is a
 * card here, and a page of its own that <i>Back</i> leaves.
 * <p>
 * <b>Not yet public API:</b> it may change until Learning 2.0 ships.
 */
public class LearnStep implements LearningStep {

	private static final LearningMethod[] MAIN = { LearningMethod.GES, LearningMethod.AVERAGED_TABU, LearningMethod.K2,
			LearningMethod.PC_STABLE };
	private static final LearningMethod[] OTHERS = { LearningMethod.MMHC, LearningMethod.TABU,
			LearningMethod.HILL_CLIMBING, LearningMethod.B };

	/** The narrowest step that has the card beside the methods, as the panel of <i>Variables</i> */
	private static final int NARROWEST_BESIDE = 700;

	private final ResourceBundle words;
	private final Supplier<LearningRequest.Builder> data;
	final LearnChoices choices = new LearnChoices();

	private final Page page = new Page();
	private final JLabel title = new JLabel();
	private final Text subtitle = new Text();
	private final Map<LearningMethod, MethodRow> methods = new EnumMap<LearningMethod, MethodRow>(LearningMethod.class);
	private final JButton moreMethods = link("moreMethods");
	private final JPanel otherMethods = column();
	private final Card orderCard = new Card();
	private final JPanel chips = new JPanel(new WrapLayout());
	private final JButton earlier = new JButton(), later = new JButton(), recommendedMethod = new JButton(),
			orderRight = new JButton();
	private final Warning orderWarning = new Warning();
	private final JLabel scoreName = new JLabel();
	private final Text scoreText = new Text();
	private final JComboBox<LearningScore> scores = new JComboBox<LearningScore>();
	private final JButton moreSettings = link("moreSettings");
	private final JCheckBox check = new JCheckBox();
	private final Text checkText = new Text();
	private final Map<LearningSetting, Field> fields = new EnumMap<LearningSetting, Field>(LearningSetting.class);
	private final JCheckBox turning = new JCheckBox(), noLimit = new JCheckBox();
	private final JPanel more = column();
	private final JPanel checkArea = column();
	private final JButton useRecommended = link("useRecommended");

	/** Narrow beside the methods, and as tall as its sentences need at that width */
	private final Card knownCard = new Card() {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(300), super.getPreferredSize().height);
		}
	};
	private final JButton addKnown = new JButton();
	private final JLabel[] knownNames = { new JLabel(), new JLabel(), new JLabel() },
			knownCounts = { new JLabel(), new JLabel(), new JLabel() };
	private final Text knownAbout = new Text(), knownLine = new Text(),
			orderFirst = new Text();
	private final JLabel knownTitle = new JLabel();
	KnownPanel knownPanel;
	private boolean showOthers, showMore, updating, knowing;
	private String selected;
	private RunningView view;
	/** What a run that ended well learned, and its network while no window has it. */
	private LearningResult learned;
	private ProbabilisticNetwork unopened;
	/** For a classifier: what was predicted when the run started. The data and the variables don't tell. */
	private String learnedFor;
	private BiConsumer<ProbabilisticNetwork, LearningRequest> opener = (network, request) -> { };
	private final JButton toChoices = new JButton();
	private Runnable whenLearned = () -> { };
	/** Makes the view of a run; a test makes one that runs on its thread. */
	BiFunction<LearningRequest, RunningView.Outcome, RunningView> views;
	private Runnable changed = () -> { };
	/** Where the focus was last sent; a test has no window to give it. */
	Component focused;

	/**
	 * @param words the page's words
	 * @param data  a new builder with the data and the chosen variables of the steps before; asked for each time, and
	 *              null while no data is read
	 */
	public LearnStep(ResourceBundle words, Supplier<LearningRequest.Builder> data) {
		this.words = words;
		this.data = data;
		choices.pointSeparatesThousands = "pt".equals(words.getLocale().getLanguage());
		this.views = (request, outcome) -> new RunningView(words, request, outcome);
		build();
		refresh();
	}

	/** Sets the arcs a classifier has to have; <i>What you already know</i> is then off, as it can't obey more. */
	void forClassifier(Supplier<String> predicted, Function<List<String>, StructureConstraints> arcs) {
		choices.first = predicted;
		choices.fixed = arcs;
		refresh();
	}

	@Override
	public String name() {
		return words.getString("learnStep");
	}

	@Override
	public JComponent component() {
		page.themed = this::themed;
		return page.scroll;
	}

	@Override
	public String line() {
		return words.getString("method." + choices.method.name());
	}

	@Override
	public boolean back() {
		if (!knowing) {
			return false;
		}
		showChoices();
		focus(addKnown);
		return true;
	}

	@Override
	public String problem() {
		LearningSetting wrong = choices.firstWrong();
		if (wrong != null) {
			return MessageFormat.format(words.getString("fieldWrong"), words.getString("setting." + wrong.name()),
					message(choices.wrong(wrong)));
		}
		LearningRequest request = request();
		if (request == null) {
			return words.getString("problem.NO_ROWS");
		}
		LearningProblem problem = LearnChoices.stops(request);
		if (problem == null) {
			return null;
		}
		int parents = 0;
		for (String[] arc : request.getKnowledge().getRequiredArcs()) {
			if (problem.getVariables().contains(arc[1])) {
				parents++;
			}
		}
		String one = parents == 1 && problem.getKind() == LearningProblem.Kind.TABLE_TOO_LARGE ? ".one" : "";
		return MessageFormat.format(words.getString("problem." + problem.getKind().name() + one),
				String.join(", ", problem.getVariables()), parents);
	}

	@Override
	public void onChange(Runnable run) {
		changed = run;
	}

	/**
	 * @return the request of the choices as they are now, meaningful only while {@link #problem()} is null; null while no
	 *         data is read
	 */
	public LearningRequest request() {
		LearningRequest.Builder builder = data.get();
		return builder == null ? null : choices.applyTo(builder).build();
	}

	/** Reads the data again, after an earlier step changed. */
	public void reload() {
		if (knowing) {
			knownPanel.rebuild();
		}
		refresh();
	}

	/**
	 * A run that learned something stays, so going back from <i>Review</i> loses nothing. After any other run that ended,
	 * or once the data or the variables changed, the choices come back.
	 */
	@Override
	public void shown() {
		if (view == null) {
			reload();
		} else if (!view.isRunning() && result() == null) {
			showChoices();
		}
	}

	/** @param then what to do each time a network is learned, such as saying so when the tab isn't in front */
	public void whenLearned(Runnable then) {
		whenLearned = then;
	}

	@Override
	public String status() {
		if (view != null) {
			return view.isRunning() ? words.getString("running.keepWorking") : "";
		}
		LearningRequest request = request();
		if (request == null) {
			return null;
		}
		if (knowing && !request.getKnowledge().isEmpty()) {
			return knownStatus(request.getVariables());
		}
		if (choices.method == LearningMethod.K2 && !choices.isOrderSet(request.getVariables())) {
			return words.getString("status.order");
		}
		return new MessageFormat(words.getString("status.rows"), words.getLocale())
				.format(new Object[] { request.getData().getCaseCount() });
	}

	/**
	 * @return what the last run that ended well learned; null if there was none, or if the data or the variables changed
	 *         in an earlier step since
	 */
	LearningResult result() {
		if (learned == null) {
			return null;
		}
		LearningRequest now = request(), then = learned.getRequest();
		return now != null && now.getData() == then.getData() && now.getVariables().equals(then.getVariables())
				&& Objects.equals(learnedFor, predicted()) ? learned : null;
	}

	/** <i>Learn the network</i>, <i>Cancel</i> while it learns, then <i>Back to the choices</i>. */
	@Override
	public Action mainAction() {
		boolean choosing = view == null, busy = busy(), done = !choosing && !busy && learned != null;
		Action action = new AbstractAction(
				words.getString(choosing ? "learn" : busy ? "cancel" : done ? "openNetwork" : "backToChoices")) {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (choosing) {
					learn();
				} else if (busy) {
					view.cancel();
				} else if (done) {
					open();
				} else {
					showChoices();
				}
			}
		};
		if (choosing) {
			String problem = problem();
			action.setEnabled(problem == null);
			action.putValue(Action.SHORT_DESCRIPTION, problem);
		}
		return action;
	}

	/** Before anything is learned there is nothing to review: the design has only Back and Learn there. */
	@Override
	public boolean offersNext() {
		return result() != null;
	}

	@Override
	public boolean busy() {
		return view != null && view.isRunning();
	}

	@Override
	public boolean hasChanges() {
		if (keptState != null) {
			return !keptState.equals(choices.state());
		}
		// what the person chose or typed would be lost too, whether or not it was learned from
		return view != null || !choices.isRecommended()
				|| choices.known.lines.stream().anyMatch(line -> line.first != null || line.second != null);
	}

	@Override
	public void kept() {
		keptState = choices.state();
	}

	@Override
	public void lost() {
		keptState = null;
	}

	/** The choices when their network was opened; null before that, and again once it learns anew. */
	private String keptState;

	@Override
	public void close() {
		if (view != null) {
			view.cancel();
		}
	}

	/** Sets what <i>Open the network</i> does with a learned network and what it was learned from. */
	public void onOpen(BiConsumer<ProbabilisticNetwork, LearningRequest> opener) {
		this.opener = opener;
	}

	/** What the person changed in <i>Review</i> makes another network; this gives it, or null without a change. */
	private Supplier<ProbabilisticNetwork> reviewed = () -> null;

	void onReviewed(Supplier<ProbabilisticNetwork> supplier) {
		reviewed = supplier;
	}

	/** Each time a network of its own: a window that has one changes it. */
	private void open() {
		ProbabilisticNetwork network = reviewed.get();
		network = network != null ? network : unopened != null ? unopened : learned.createNetwork();
		unopened = null;
		opener.accept(network, asDone(learned));
	}

	/** After <i>Stop here</i> an averaged method used fewer resamples, and only that many lead to the same network again. */
	static LearningRequest asDone(LearningResult result) {
		LearningRequest request = result.getRequest();
		int done = result.getResamplesUsed() + result.getResamplesFailed();
		return done > 0 && done < request.getResamples() ? request.toBuilder().resamples(done).build() : request;
	}

	/** <i>Learn again…</i>: the choices as they are, after a run that ended. */
	public void learnAgain() {
		if (view != null && !view.isRunning()) {
			showChoices();
		}
	}

	/** The request of a settings file that was opened, as the steps make it; null without one. */
	private LearningRequest fromFile;
	private final Text settingsSaid = new Text();
	/** One warning box a note */
	private final JPanel settingsNotes = new JPanel(new GridBagLayout()); // each as tall as its words

	/**
	 * Shows the choices of a settings file that was opened.
	 *
	 * @param request what the file asks for
	 * @param said    where the choices come from
	 * @param notes   what differs from when they were saved, each on its own line
	 */
	public void openSettings(LearningRequest request, String said, List<String> notes) {
		choices.fill(request);
		showChoices();
		fromFile = request();
		settingsSaid.setText(said);
		settingsNotes.removeAll();
		for (String note : notes) {
			Warning box = new Warning();
			box.title.setVisible(false);
			box.text.setText(note);
			GridBagConstraints place = new GridBagConstraints();
			place.gridx = 0;
			place.weightx = 1;
			place.fill = GridBagConstraints.HORIZONTAL;
			place.insets = new Insets(settingsNotes.getComponentCount() == 0 ? 0 : UIScale.scale(8), 0, 0, 0);
			settingsNotes.add(box, place);
		}
		changed.run();
		refresh();
	}

	/** The line goes when the person changes one of the choices. */
	private void followSettings() {
		LearningRequest now = fromFile == null ? null : request();
		settingsSaid.setVisible(now != null && !settingsSaid.getText().isEmpty() && LearningSettings.hasSameChoices(fromFile, now));
		settingsNotes.setVisible(settingsNotes.getComponentCount() > 0);
	}

	/** Learns from the choices as they are now. */
	private String predicted() {
		return choices.first == null ? null : choices.first.get();
	}

	private void learn() {
		learnedFor = predicted();
		view = views.apply(request(), new RunningView.Outcome() {
			@Override
			public void learned(LearningResult result, ProbabilisticNetwork network) {
				learned = result;
				unopened = network;
				toChoices.setVisible(true); // the main button now opens the network
				changed.run(); // the step Review will take the result (#1096)
				whenLearned.run();
			}

			@Override
			public void cancelled() {
				showChoices();
			}
		});
		show(view);
		keptState = null; // what it finds now is in no network yet
		view.start();
		changed.run();
	}

	/**
	 * Sets the colours of a new theme, which the look and feel doesn't know about; also on the parts that are out of the
	 * window just now, which the change doesn't reach.
	 */
	private void themed() {
		for (JComponent part : new JComponent[] { page, knownPanel, knownTitle, knownLine, toChoices }) {
			if (!SwingUtilities.isDescendingFrom(part, page.scroll)) {
				SwingUtilities.updateComponentTreeUI(part);
			}
		}
		knownPanel.restyle();
		refresh();
	}

	private void showChoices() {
		view = null;
		knowing = false;
		learned = null;
		unopened = null;
		page.scroll.setViewportView(page);
		refresh();
	}

	private void show(RunningView running) {
		knowing = false;
		JPanel room = showInRoom(running);
		toChoices.setVisible(false);
		room.add(left(toChoices), BorderLayout.SOUTH);
		running.onStateChange(changed::run);
	}

	private JPanel showInRoom(JComponent content) {
		JPanel room = new Room();
		room.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(20), UIScale.scale(20), UIScale.scale(20),
				UIScale.scale(20)));
		room.add(content);
		page.scroll.setViewportView(room);
		return room;
	}

	/** Opens the page of <i>What you already know</i>, with one empty line when there is none. */
	private void showKnown() {
		if (choices.known.lines.isEmpty()) {
			choices.known.lines.add(new KnownLines.Line());
		}
		knownPanel.rebuild();
		JPanel column = column();
		column.add(knownTitle);
		column.add(knownLine);
		column.add(knownPanel);
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(column, BorderLayout.NORTH);
		knowing = true;
		// the title stands where the title of the choices does
		showInRoom(top).setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16) - UIScale.scale(3), UIScale.scale(20),
				UIScale.scale(12), UIScale.scale(20)));
		focus(knownPanel.shown.get(0).first);
		refresh();
	}

	private String knownStatus(List<String> variables) {
		List<String> parts = new ArrayList<String>();
		for (KnownLines.Kind kind : KnownLines.Kind.values()) {
			int count = choices.known.count(kind, variables);
			if (count > 0) {
				parts.add(new MessageFormat(words.getString("known.status." + kind.name()), words.getLocale())
						.format(new Object[] { count }));
			}
		}
		return String.join(", ", parts) + ".";
	}

	private void buildKnown() {
		knownPanel = new KnownPanel(words, choices.known, () -> {
			LearningRequest request = request();
			return request == null ? Collections.<String>emptyList() : request.getVariables();
		}, this::refresh);
		knownTitle.setName("knownQuestion");
		knownTitle.setText(words.getString("knownQuestion"));
		knownCard.setName("knownCard");
		knownCard.add(heading(words.getString("knownTitle")));
		knownAbout.setText(words.getString("knownAbout"));
		knownCard.add(knownAbout);
		for (KnownLines.Kind kind : KnownLines.Kind.values()) {
			int i = kind.ordinal();
			knownNames[i].setText(words.getString("known.name." + kind.name()));
			knownCounts[i].setName("known." + kind.name());
			knownNames[i].setLabelFor(knownCounts[i]);
			JPanel line = new JPanel(new BorderLayout(UIScale.scale(12), 0));
			line.setOpaque(false);
			line.add(knownNames[i], BorderLayout.CENTER);
			line.add(knownCounts[i], BorderLayout.EAST);
			knownCard.add(line);
		}
		addKnown.setName("addKnown");
		addKnown.addActionListener(e -> showKnown());
		knownCard.add(left(addKnown));
	}

	private void showCard(List<String> variables, CanvasPalette palette) {
		knownTitle.setFont(font(Font.BOLD, 6f));
		knownTitle.setForeground(palette.text());
		LearningRequest learned = request();
		boolean drawable = learned != null && learned.getVariables().size() <= KnownPicture.MOST_VARIABLES;
		knownLine.setText(words.getString("knownLine") + (drawable ? " " + words.getString("knownDraw") : ""));
		knownLine.setForeground(palette.mutedText());
		knownAbout.setForeground(palette.mutedText());
		boolean any = false;
		for (KnownLines.Kind kind : KnownLines.Kind.values()) {
			int i = kind.ordinal(), count = choices.known.count(kind, variables);
			any |= count > 0;
			knownCounts[i].setText(count > 0 ? NumberFormat.getIntegerInstance(words.getLocale()).format(count)
					: words.getString(kind == KnownLines.Kind.BEFORE ? "known.nothing" : "known.none"));
			knownNames[i].setForeground(palette.text());
			knownCounts[i].setForeground(palette.mutedText());
			knownCounts[i].getAccessibleContext()
					.setAccessibleName(knownNames[i].getText() + ": " + knownCounts[i].getText());
		}
		addKnown.setText(words.getString(any ? "changeKnown" : "addKnown"));
		if (choices.fixed != null) {
			knownAbout.setText(words.getString("knownOffClassifier"));
			addKnown.setEnabled(false);
			addKnown.getParent().setVisible(false);
			for (JLabel name : knownNames) {
				name.getParent().setVisible(false);
			}
		}
	}

	private String message(LearnChoices.Wrong wrong) {
		return MessageFormat.format(words.getString(wrong.key), wrong.argument);
	}

	private void build() {
		page.setName("learnStep");
		toChoices.setText(words.getString("backToChoices"));
		toChoices.setName("toChoices");
		toChoices.putClientProperty(FlatClientProperties.STYLE, "buttonType:borderless;foreground:$Component.linkColor");
		toChoices.addActionListener(e -> {
			showChoices();
			changed.run();
		});
		title.setText(words.getString("learnQuestion"));
		title.setName("learnQuestion");
		subtitle.setName("learnLine");

		Card methodCard = new Card();
		methodCard.add(heading(words.getString("method")));
		ButtonGroup group = new ButtonGroup();
		for (LearningMethod method : MAIN) {
			methodCard.add(methodRow(method, group));
		}
		for (LearningMethod method : OTHERS) {
			otherMethods.add(methodRow(method, group));
		}
		moreMethods.addActionListener(e -> {
			showOthers = !showOthers;
			refresh();
		});
		methodCard.add(left(moreMethods));
		methodCard.add(otherMethods);
		// these belong to the choice of the method, so they need no More settings
		for (LearningSetting setting : new LearningSetting[] { LearningSetting.SHARE_TO_KEEP, LearningSetting.LEAST_GAIN,
				LearningSetting.SIGNIFICANCE }) {
			methodCard.add(field(setting));
		}
		noLimit.setName("noLimit");
		noLimit.setText(words.getString("noLimit"));
		noLimit.setOpaque(false);
		noLimit.addActionListener(e -> {
			choices.noLimit = noLimit.isSelected();
			refresh();
		});
		methodCard.add(left(noLimit));

		buildOrderCard();

		Card settings = new Card();
		JPanel top = new JPanel(new GridBagLayout());
		top.setOpaque(false);
		scoreName.setText(words.getString("score"));
		scoreName.setLabelFor(scores);
		scores.setName("score");
		scores.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
					boolean focus) {
				Object shown = value == null ? "" : words.getString("score." + ((LearningScore) value).name());
				return super.getListCellRendererComponent(list, shown, index, isSelected, focus);
			}
		});
		scores.addActionListener(e -> {
			if (!updating && scores.getSelectedItem() != null) {
				choices.score = (LearningScore) scores.getSelectedItem();
				refresh();
			}
		});
		GridBagConstraints line = new GridBagConstraints();
		line.anchor = GridBagConstraints.BASELINE_LEADING;
		line.insets = new Insets(0, 0, 0, UIScale.scale(12));
		top.add(scoreName, line);
		top.add(scores, line);
		line.weightx = 1;
		line.fill = GridBagConstraints.HORIZONTAL;
		top.add(scoreText, line);
		moreSettings.addActionListener(e -> {
			showMore = !showMore;
			refresh();
		});
		line.weightx = 0;
		line.fill = GridBagConstraints.NONE;
		line.insets = new Insets(0, 0, 0, 0);
		top.add(moreSettings, line);
		settings.add(top);
		check.setName("checkShares");
		check.setText(words.getString("checkShares"));
		check.setOpaque(false);
		check.addActionListener(e -> {
			choices.checkShares = check.isSelected();
			refresh();
		});
		checkArea.add(left(check));
		JPanel under = fill(checkText);
		under.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(24), 0, 0));
		checkArea.add(under);
		settings.add(checkArea);
		for (LearningSetting setting : LearnChoices.MORE) {
			if (setting == LearningSetting.TURNING) {
				turning.setName("turning");
				turning.setText(words.getString("setting.TURNING"));
				turning.setOpaque(false);
				turning.addActionListener(e -> {
					choices.turning = turning.isSelected();
					refresh();
				});
				more.add(left(turning));
			} else {
				more.add(field(setting));
			}
		}
		useRecommended.setText(words.getString("useRecommended"));
		useRecommended.addActionListener(e -> {
			choices.useRecommended();
			refresh();
			focus(moreSettings);
		});
		useRecommended.setName("useRecommended");
		more.add(left(useRecommended));
		settings.add(more);

		page.addRow(title);
		page.addRow(subtitle);
		settingsSaid.setName("settingsSaid");
		settingsSaid.setVisible(false);
		settingsNotes.setName("settingsNotes");
		settingsNotes.setOpaque(false);
		settingsNotes.setVisible(false);
		page.addRow(settingsSaid);
		page.addRow(settingsNotes);
		buildKnown();
		// in a narrow window the card goes below the methods
		JPanel beside = new JPanel(new GridBagLayout()) {
			private static final long serialVersionUID = 1L;
			private boolean below;

			@Override
			public void doLayout() {
				boolean narrow = getWidth() < UIScale.scale(NARROWEST_BESIDE);
				if (narrow != below) {
					below = narrow;
					GridBagLayout layout = (GridBagLayout) getLayout();
					GridBagConstraints c = layout.getConstraints(knownCard);
					c.gridx = narrow ? 0 : GridBagConstraints.RELATIVE;
					c.gridy = narrow ? 1 : GridBagConstraints.RELATIVE;
					c.weightx = narrow ? 1 : 0;
					c.insets = narrow ? new Insets(UIScale.scale(8), 0, 0, 0) : new Insets(0, UIScale.scale(12), 0, 0);
					layout.setConstraints(knownCard, c);
					revalidate();
				}
				super.doLayout();
			}
		};
		beside.setOpaque(false);
		GridBagConstraints side = new GridBagConstraints();
		side.fill = GridBagConstraints.HORIZONTAL;
		side.anchor = GridBagConstraints.NORTH;
		side.weightx = 1;
		beside.add(methodCard, side);
		side.weightx = 0;
		side.insets = new Insets(0, UIScale.scale(12), 0, 0);
		beside.add(knownCard, side);
		page.addRow(beside);
		page.addRow(orderCard);
		page.addRow(settings);
		page.finish();
	}

	private void buildOrderCard() {
		orderCard.setName("orderCard");
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(heading(words.getString("orderTitle")), BorderLayout.CENTER);
		JPanel move = row(FlowLayout.RIGHT);
		earlier.setName("earlier");
		earlier.setText(words.getString("moveEarlier"));
		earlier.addActionListener(e -> move(-1, earlier));
		later.setName("later");
		later.setText(words.getString("moveLater"));
		later.addActionListener(e -> move(1, later));
		move.add(earlier);
		move.add(later);
		top.add(move, BorderLayout.EAST);
		orderCard.add(top);
		orderFirst.setName("orderFirst");
		orderCard.add(orderFirst);
		chips.setName("order");
		chips.setOpaque(false);
		flush(chips);
		AbstractAction up = action(-1), down = action(1);
		chips.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, InputEvent.ALT_DOWN_MASK), "earlier");
		chips.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK), "later");
		chips.getActionMap().put("earlier", up);
		chips.getActionMap().put("later", down);
		orderCard.add(chips);
		orderWarning.setName("orderWarning");
		orderWarning.title.setText(words.getString("orderNotSetTitle"));
		orderWarning.text.setText(words.getString("orderNotSet"));
		orderCard.add(orderWarning);
		JPanel answers = row(FlowLayout.LEFT);
		flush(answers);
		recommendedMethod.setName("useRecommendedMethod");
		recommendedMethod.setText(words.getString("useRecommendedMethod"));
		recommendedMethod.addActionListener(e -> {
			choose(LearningMethod.GES);
			focus(methods.get(LearningMethod.GES).button);
		});
		orderRight.setName("orderRight");
		orderRight.setText(words.getString("orderRight"));
		orderRight.addActionListener(e -> {
			choices.setOrder(choices.order(variables()));
			refresh();
		});
		answers.add(recommendedMethod);
		answers.add(orderRight);
		orderCard.add(answers);
	}

	private AbstractAction action(final int by) {
		return new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				move(by, null);
			}
		};
	}

	private List<String> variables() {
		LearningRequest.Builder builder = data.get();
		return builder == null ? Collections.<String>emptyList() : builder.build().getVariables();
	}

	/** @param pressed the button that was pressed, which keeps the focus while it is on; null for the keys */
	private void move(int by, JButton pressed) {
		List<String> order = choices.order(variables());
		int from = order.indexOf(selected), to = from + by;
		if (from < 0 || to < 0 || to >= order.size()) {
			return;
		}
		order.add(to, order.remove(from));
		choices.setOrder(order);
		refresh();
		if (pressed != null && pressed.isEnabled()) {
			focus(pressed);
		} else {
			focusSelected();
		}
	}

	private void focusSelected() {
		for (Component chip : chips.getComponents()) {
			if (((JToggleButton) chip).isSelected()) {
				focus(chip);
			}
		}
	}

	private void focus(Component component) {
		focused = component;
		component.requestFocusInWindow();
	}

	private void choose(LearningMethod method) {
		choices.method = method;
		refresh();
	}

	private JPanel methodRow(LearningMethod method, ButtonGroup group) {
		MethodRow row = new MethodRow(method);
		group.add(row.button);
		methods.put(method, row);
		return row;
	}

	private JPanel field(LearningSetting setting) {
		Field field = new Field(setting);
		fields.put(setting, field);
		return field;
	}

	/** Shows the choices as they are, and tells the page. */
	private void refresh() {
		updating = true;
		try {
			show();
		} finally {
			updating = false;
		}
		page.revalidate();
		page.repaint();
		changed.run();
	}

	private void show() {
		CanvasPalette palette = CanvasPalette.current();
		LearningRequest.Builder builder = data.get();
		LearningRequest built = builder == null ? null : builder.build();
		List<String> variables = built == null ? Collections.<String>emptyList() : built.getVariables();
		choices.gapsStopTheCheck = false;
		for (String variable : variables) {
			if (built.getData().getMissingCount(variable) > 0) {
				choices.gapsStopTheCheck = true;
			}
		}
		LearningMethod method = choices.method;
		boolean k2 = method == LearningMethod.K2;

		title.setFont(font(Font.BOLD, 6f));
		title.setForeground(palette.text());

		boolean lines = built != null && (choices.fixed != null || !choices.known.constraints(variables).isEmpty());
		showCard(variables, palette);
		for (MethodRow row : methods.values()) {
			row.show(palette, lines);
		}
		boolean otherChosen = false;
		for (LearningMethod other : OTHERS) {
			otherChosen |= other == method;
		}
		otherMethods.setVisible(showOthers || otherChosen);
		moreMethods.setVisible(!otherChosen);
		moreMethods.setText(words.getString(showOthers ? "fewerMethods" : "moreMethods"));

		orderCard.setVisible(k2 && !variables.isEmpty());
		if (k2) {
			showOrder(variables, palette);
		}

		List<LearningScore> offered = LearnChoices.scores(method);
		scores.removeAllItems();
		for (LearningScore score : offered) {
			scores.addItem(score);
		}
		boolean scored = !offered.isEmpty();
		if (scored) {
			scores.setSelectedItem(choices.score());
			scoreText.setText(words.getString("scoreText." + choices.score().name()));
		}
		scoreName.setVisible(scored);
		scores.setVisible(scored);
		scoreText.setVisible(scored);
		scoreName.setFont(font(Font.BOLD, 1f));
		scoreName.setForeground(palette.text());
		scoreText.setForeground(palette.mutedText());
		scores.getAccessibleContext().setAccessibleDescription(scored ? scoreText.getText() : null);

		checkArea.setVisible(!method.isAveraged() && choices.fixed == null);
		check.setSelected(choices.checkShares && !choices.gapsStopTheCheck);
		check.setEnabled(!choices.gapsStopTheCheck);
		check.setForeground(palette.text());
		int resamples = choices.wrong(LearningSetting.RESAMPLES) == null
				? Integer.parseInt(choices.text(LearningSetting.RESAMPLES).trim())
				: Integer.parseInt(choices.recommended(LearningSetting.RESAMPLES));
		checkText.setText(choices.gapsStopTheCheck ? words.getString("checkGaps")
				: MessageFormat.format(words.getString("checkSharesText"), resamples));
		checkText.setForeground(palette.mutedText());
		check.getAccessibleContext().setAccessibleDescription(checkText.getText());

		for (Field field : fields.values()) {
			field.show(palette);
		}
		turning.setVisible(choices.uses(LearningSetting.TURNING));
		turning.setSelected(choices.turning);
		turning.setForeground(palette.text());
		noLimit.getParent().setVisible(choices.uses(LearningSetting.LIMIT_SPARSE_TESTS));
		noLimit.setSelected(choices.noLimit);
		noLimit.setForeground(palette.text());

		int changedCount = choices.changedCount();
		moreSettings.setText(showMore ? words.getString("fewerSettings")
				: changedCount == 0 ? words.getString("moreSettings")
						: MessageFormat.format(words.getString("moreSettingsChanged"), changedCount));
		more.setVisible(showMore);
		useRecommended.getParent().setVisible(choices.hasChangedSettings());
		showLine(variables, palette);
		for (JButton link : new JButton[] { moreMethods, moreSettings, useRecommended }) {
			link.setForeground(palette.accent());
		}
	}

	/** The line under the title, which has to be true in every case. */
	private void showLine(List<String> variables, CanvasPalette palette) {
		String stops = problem();
		String line = stops != null ? stops
				: words.getString(choices.method == LearningMethod.K2 && !choices.isOrderSet(variables) ? "needsOrder"
						: choices.isRecommended() ? "learnReady" : "choicesSet");
		followSettings();
		// where the choices come from takes this line's place, unless the line says why learning can't start as it is
		boolean needed = stops != null || choices.method == LearningMethod.K2 && !choices.isOrderSet(variables);
		if (needed) {
			settingsSaid.setVisible(false);
		}
		subtitle.setVisible(!settingsSaid.isVisible());
		subtitle.setText(line);
		subtitle.setForeground(stops != null ? palette.warning() : palette.mutedText());
		settingsSaid.setForeground(palette.mutedText());
		for (Component box : settingsNotes.getComponents()) {
			((Warning) box).text.setForeground(palette.text());
		}
	}

	private void showOrder(List<String> variables, CanvasPalette palette) {
		List<String> order = choices.order(variables);
		if (selected == null || !order.contains(selected)) {
			selected = order.isEmpty() ? null : order.get(0);
		}
		chips.removeAll();
		ButtonGroup group = new ButtonGroup();
		for (int i = 0; i < order.size(); i++) {
			final String name = order.get(i);
			JToggleButton chip = new Chip((i + 1) + "  " + name, name.equals(selected));
			chip.setName("chip." + name);
			chip.addActionListener(e -> {
				selected = name;
				refresh();
				focusSelected();
			});
			group.add(chip);
			chips.add(chip);
		}
		int at = order.indexOf(selected);
		earlier.setEnabled(at > 0);
		later.setEnabled(at >= 0 && at < order.size() - 1);
		orderFirst.setVisible(choices.first != null);
		if (choices.first != null) {
			orderFirst.setText(MessageFormat.format(words.getString("orderPredictedFirst"), choices.first.get()));
			orderFirst.setForeground(palette.mutedText());
		}
		boolean set = choices.isOrderSet(variables);
		orderWarning.setVisible(!set);
		orderWarning.title.setForeground(palette.text());
		orderWarning.text.setForeground(palette.text());
		orderRight.setVisible(!set);
		recommendedMethod.setVisible(!set);
	}

	static Font font(int style, float more) {
		Font base = UIManager.getFont("Label.font");
		if (base == null) {
			base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		}
		return base.deriveFont(style, base.getSize2D() + more);
	}

	private static JLabel heading(String text) {
		JLabel heading = new JLabel(text) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				setForeground(CanvasPalette.current().text());
				super.paintComponent(g);
			}
		};
		heading.setFont(font(Font.BOLD, 1f));
		return heading;
	}

	private static JButton link(String name) {
		JButton link = new JButton();
		link.setName(name);
		link.putClientProperty("JButton.buttonType", "borderless");
		return link;
	}

	private static JPanel column() {
		JPanel column = new JPanel(new GridBagLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void addImpl(Component component, Object constraints, int index) {
				super.addImpl(component, below(), index);
			}
		};
		column.setOpaque(false);
		return column;
	}

	private static GridBagConstraints below() {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(UIScale.scale(3), 0, UIScale.scale(3), 0);
		return c;
	}

	private static JPanel row(int align) {
		JPanel row = new JPanel(new FlowLayout(align, UIScale.scale(6), 0));
		row.setOpaque(false);
		return row;
	}

	/** Takes away the gap that a flow leaves before its first part, so that it starts where the text above it does. */
	private static void flush(JPanel flow) {
		flow.setBorder(BorderFactory.createEmptyBorder(0, -UIScale.scale(6), 0, -UIScale.scale(6)));
	}

	private static JPanel left(JComponent component) {
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.add(component, BorderLayout.WEST);
		return row;
	}

	private static JPanel fill(JComponent component) {
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.add(component);
		return row;
	}

	/** A sentence that takes as many lines as its width asks for. */
	static final class Text extends JTextArea {
		private static final long serialVersionUID = 1L;

		Text() {
			setLineWrap(true);
			setWrapStyleWord(true);
			setEditable(false);
			setFocusable(false);
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder());
			setMinimumSize(new Dimension(UIScale.scale(80), UIScale.scale(16)));
			addComponentListener(new ComponentAdapter() {
				private int width;

				@Override
				public void componentResized(ComponentEvent e) {
					// the height follows the width
					if (getWidth() != width) {
						width = getWidth();
						revalidate();
					}
				}
			});
		}

		@Override
		public Dimension getPreferredSize() {
			// it takes the width that it is given: before it has one, a wrapping text asks for its whole length,
			// and a layout that can't give that much falls back to minimum sizes for everything beside it
			Dimension size = super.getPreferredSize();
			return new Dimension(Math.min(size.width, UIScale.scale(80)), size.height);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			setFont(LearnStep.font(Font.PLAIN, 0f));
		}
	}

	/** A method to choose: its name, and one or two lines about it. */
	private final class MethodRow extends JPanel {
		private static final long serialVersionUID = 1L;
		private final LearningMethod method;
		final JRadioButton button = new JRadioButton();
		private final Text about = new Text();

		MethodRow(LearningMethod method) {
			super(new BorderLayout());
			this.method = method;
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(8), UIScale.scale(6), UIScale.scale(8)));
			button.setName("method." + method.name());
			button.setText(words.getString("method." + method.name()));
			button.setOpaque(false);
			button.addActionListener(e -> choose(method));
			about.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(24), 0, 0));
			add(button, BorderLayout.NORTH);
			add(about, BorderLayout.CENTER);
		}

		/** @param lines whether there is something that the method has to obey */
		void show(CanvasPalette palette, boolean lines) {
			boolean off = lines && !method.obeysKnowledge();
			button.setEnabled(!off);
			button.setSelected(choices.method == method);
			button.setFont(font(Font.BOLD, 0f));
			button.setForeground(off ? palette.mutedText() : palette.text());
			String text = MessageFormat.format(words.getString("about." + method.name()), choices.averagedResamples());
			if (off) {
				text = words.getString(choices.fixed != null ? "offClassifier" : "problem.KNOWLEDGE_NOT_OBEYED") + " " + text;
			}
			about.setText(text);
			// a method that is off but not chosen stops nothing
			boolean chosen = choices.method == method;
			// on the fill of the chosen card in dark, the muted colour is hard to read
			about.setForeground(off && chosen ? palette.warning()
					: chosen && FlatLaf.isLafDark() ? palette.text() : palette.mutedText());
			button.getAccessibleContext().setAccessibleDescription(text);
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (choices.method == method) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(CanvasPalette.current().selectionFill());
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), UIScale.scale(12), UIScale.scale(12));
				g2.dispose();
			}
		}
	}

	/** A setting with a text field: its name, the field, and a line that becomes the reason when the text is wrong. */
	private final class Field extends JPanel {
		private static final long serialVersionUID = 1L;
		private final LearningSetting setting;
		private final JLabel label = new JLabel();
		private final Text hint = new Text();
		private final JTextField field = new JTextField(8);

		Field(LearningSetting setting) {
			super(new GridBagLayout());
			this.setting = setting;
			setOpaque(false);
			label.setText(words.getString("setting." + setting.name()));
			label.setLabelFor(field);
			field.setName("field." + setting.name());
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
			});
			GridBagConstraints c = new GridBagConstraints();
			c.anchor = GridBagConstraints.LINE_START;
			c.insets = new Insets(0, 0, 0, UIScale.scale(12));
			label.setPreferredSize(new Dimension(UIScale.scale(230), label.getPreferredSize().height));
			add(label, c);
			add(field, c);
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			add(hint, c);
		}

		private void typed() {
			if (!updating) {
				choices.type(setting, field.getText());
				refresh();
			}
		}

		void show(CanvasPalette palette) {
			setVisible(choices.uses(setting));
			// not while the person types in it: the text is already there
			if (!field.getText().equals(choices.text(setting))) {
				field.setText(choices.text(setting));
			}
			boolean on = choices.isOn(setting);
			field.setEnabled(on);
			label.setForeground(on ? palette.text() : palette.mutedText());
			LearnChoices.Wrong wrong = on && choices.uses(setting) ? choices.wrong(setting) : null;
			String text = wrong != null ? message(wrong) : words.getString("hint." + setting.name());
			hint.setText(text);
			hint.setForeground(wrong != null ? palette.warning() : palette.mutedText());
			field.putClientProperty("JComponent.outline", wrong != null ? "error" : null);
			field.getAccessibleContext().setAccessibleDescription(text);
		}
	}

	/** A variable in the order. The selected one is bold, filled and lined with the accent, not only another grey. */
	private static final class Chip extends JToggleButton {
		private static final long serialVersionUID = 1L;

		Chip(String text, boolean selected) {
			super(text, selected);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setOpaque(false);
			setFont(LearnStep.font(selected ? Font.BOLD : Font.PLAIN, 0f));
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(5), UIScale.scale(12), UIScale.scale(5),
					UIScale.scale(12)));
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette p = CanvasPalette.current();
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int arc = getHeight() - 2;
			g2.setColor(isSelected() ? p.selectionFill() : p.nodeFill());
			g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, arc, arc);
			g2.setColor(isSelected() ? p.accent() : p.controlOutline());
			g2.setStroke(new BasicStroke(UIScale.scale(isSelected() ? 2f : 1f)));
			g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arc, arc);
			if (isFocusOwner()) {
				g2.setColor(p.text());
				g2.setStroke(new BasicStroke(UIScale.scale(1f)));
				g2.drawRoundRect(4, 4, getWidth() - 9, getHeight() - 9, arc - 6, arc - 6);
			}
			g2.dispose();
			setForeground(p.text());
			super.paintComponent(g);
		}
	}

	/** A box with a rounded line around it. */
	static class Card extends JPanel {
		private static final long serialVersionUID = 1L;

		Card() {
			super(new GridBagLayout());
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(16), UIScale.scale(12),
					UIScale.scale(16)));
		}

		@Override
		protected void addImpl(Component component, Object constraints, int index) {
			super.addImpl(component, below(), index);
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette p = CanvasPalette.current();
			paintBox(this, g, p.nodeFill(), p.divider());
		}
	}

	static void paintBox(JComponent box, Graphics g, java.awt.Color fill, java.awt.Color line) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int arc = UIScale.scale(14);
		g2.setColor(fill);
		g2.fillRoundRect(0, 0, box.getWidth() - 1, box.getHeight() - 1, arc, arc);
		g2.setColor(line);
		g2.drawRoundRect(0, 0, box.getWidth() - 1, box.getHeight() - 1, arc, arc);
		g2.dispose();
	}

	/** A sentence that asks for attention, with a shape and words, never the colour alone. */
	static final class Warning extends JPanel {
		private static final long serialVersionUID = 1L;
		final JLabel title = new JLabel();
		final Text text = new Text();

		Warning() {
			super(new BorderLayout(0, UIScale.scale(2)));
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(12), UIScale.scale(8), UIScale.scale(12)));
			title.setFont(font(Font.BOLD, 0f));
			add(title, BorderLayout.NORTH);
			add(text, BorderLayout.CENTER);
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette p = CanvasPalette.current();
			paintBox(this, g, p.warningFill(), p.warning());
		}
	}

	/** The page: its rows one under the other, as wide as the window, and scrolled when they don't fit. */
	private static final class Page extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;
		/** What to do after a change of theme */
		Runnable themed;
		final JScrollPane scroll = new JScrollPane(this) {
			private static final long serialVersionUID = 1L;

			@Override
			public void updateUI() {
				super.updateUI();
				if (themed != null) {
					themed.run();
				}
			}
		};

		Page() {
			super(new GridBagLayout());
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(20), UIScale.scale(12),
					UIScale.scale(20)));
			scroll.setBorder(BorderFactory.createEmptyBorder());
			scroll.setOpaque(false);
			scroll.getViewport().setOpaque(false);
			scroll.getVerticalScrollBar().setUnitIncrement(UIScale.scale(16));
		}

		void addRow(JComponent row) {
			GridBagConstraints c = below();
			c.insets = new Insets(UIScale.scale(4), 0, UIScale.scale(4), 0);
			add(row, c);
		}

		/** Keeps the rows at the top. */
		void finish() {
			GridBagConstraints c = below();
			c.weighty = 1;
			add(new JLabel(), c);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(16);
		}

		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	/** A flow that takes as many lines as its width asks for. */
	private static final class WrapLayout extends FlowLayout {
		private static final long serialVersionUID = 1L;

		WrapLayout() {
			super(FlowLayout.LEFT, UIScale.scale(6), UIScale.scale(6));
		}

		@Override
		public Dimension preferredLayoutSize(Container target) {
			int width = target.getWidth() > 0 ? target.getWidth() : UIScale.scale(600);
			int x = getHgap(), y = getVgap(), line = 0;
			for (Component component : target.getComponents()) {
				Dimension size = component.getPreferredSize();
				if (x > getHgap() && x + size.width > width - getHgap()) {
					x = getHgap();
					y += line + getVgap();
					line = 0;
				}
				x += size.width + getHgap();
				line = Math.max(line, size.height);
			}
			return new Dimension(width, y + line + getVgap());
		}

		@Override
		public Dimension minimumLayoutSize(Container target) {
			return preferredLayoutSize(target);
		}
	}

	/** Holds the view of a run, as wide as the window, as the choices are. */
	private static final class Room extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Room() {
			super(new BorderLayout());
			setOpaque(false);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}
}
