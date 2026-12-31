package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.api.LearningListener;
import unbbayes.learning.api.LearningProgress;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningResult;
import unbbayes.learning.api.LearningRun;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * What the page shows while it learns: the parts of the run with their time, <i>Stop here and use the n</i> once enough
 * resamples are done, and, if it fails, why, with <i>Try again</i> and <i>Copy the details</i>.
 * <p>
 * The run is on the worker's thread. Everything else, the calls to the listener included, is on the thread of
 * {@code ui}. A run that was cancelled or replaced says nothing more.
 */
final class RunningView extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Resamples from which the shares are worth keeping */
	static final int FEWEST_TO_KEEP = 20;

	/** What the page is told; only one of the first two, once. */
	interface Outcome {
		void learned(LearningResult result, ProbabilisticNetwork network);

		void cancelled();
	}

	/** The parts as the page lists them */
	enum Stage {
		DATA, ARCS, SHARES, TABLES
	}

	private final ResourceBundle words;
	private final LearningRequest request;
	private final Outcome outcome;
	private final Executor worker;
	private final Executor ui;
	private final LongSupplier clock;
	Consumer<String> clipboard = text -> Toolkit.getDefaultToolkit().getSystemClipboard()
			.setContents(new StringSelection(text), null);

	private final List<Row> rows = new ArrayList<Row>();
	private final JLabel title = new JLabel();
	private final LearnStep.Text subtitle = new LearnStep.Text();
	private boolean finished;
	private final JProgressBar bar = new JProgressBar(0, 1000);
	private final JButton stop = new JButton();
	private final LearnStep.Text note = new LearnStep.Text();
	private final LearnStep.Text why = new LearnStep.Text();
	private final JButton again = new JButton();
	private final JButton copy = new JButton();
	private final Timer timer = new Timer(200, e -> tick());

	private Runnable changed = () -> { };
	private LearningRun run;
	private int current;
	private int done;
	private int resamples;
	private int arcs = -1;
	private boolean stopped;
	private long since;
	private Throwable failure;
	private String announced;

	RunningView(ResourceBundle words, LearningRequest request, Outcome outcome) {
		this(words, request, outcome, task -> {
			Thread thread = new Thread(task, "learning");
			thread.setDaemon(true);
			thread.start();
		}, SwingUtilities::invokeLater, System::nanoTime);
	}

	RunningView(ResourceBundle words, LearningRequest request, Outcome outcome, Executor worker, Executor ui,
			LongSupplier clock) {
		this.words = words;
		this.request = request;
		this.outcome = outcome;
		this.worker = worker;
		this.ui = ui;
		this.clock = clock;
		build();
	}

	/** @return whether a run is going on */
	boolean isRunning() {
		return run != null;
	}

	/** @param changed to run when a run starts or ends */
	void onStateChange(Runnable changed) {
		this.changed = changed;
	}

	/** Starts a run, the first one or another after a failure. */
	void start() {
		LearningRun started = new LearningRun(request);
		run = started;
		current = 0;
		done = 0;
		resamples = 0;
		arcs = -1;
		stopped = false;
		failure = null;
		finished = false;
		announced = null;
		since = clock.getAsLong();
		for (Row row : rows) {
			row.time = -1;
		}
		started.setListener(new LearningListener() {
			@Override
			public void progress(LearningProgress progress) {
				later(started, () -> reached(progress));
			}

			@Override
			public void arcsFound(LearningResult result) {
				later(started, () -> arcs = result.getArcs().size());
			}
		});
		timer.start();
		show(Stage.DATA);
		changed.run();
		worker.execute(() -> learn(started));
	}

	/** Keeps the arcs and the resamples that are done. */
	void stopHere() {
		if (run != null) {
			stopped = true;
			run.stopAndKeep();
			showCurrent();
		}
	}

	/** Goes back with nothing learned. PC-stable may work on for a while, unheard. */
	void cancel() {
		if (run != null) {
			run.cancel();
			end();
			outcome.cancelled();
		}
	}

	/** @return what failed, with where it failed; null if nothing did */
	String details() {
		if (failure == null) {
			return null;
		}
		StringWriter text = new StringWriter();
		failure.printStackTrace(new PrintWriter(text, true));
		return text.toString();
	}

	private void learn(LearningRun started) {
		try {
			LearningResult result = started.learn();
			later(started, () -> {
				arcs = result.getArcs().size();
				show(Stage.TABLES);
			});
			ProbabilisticNetwork network = result.createNetwork();
			later(started, () -> {
				end();
				rows.get(current).time = clock.getAsLong() - since;
				finished = true;
				showCurrent();
				outcome.learned(result, network);
			});
		} catch (LearningCancelledException e) {
			later(started, () -> {
				end();
				outcome.cancelled();
			});
		} catch (RuntimeException | Error e) {
			later(started, () -> fail(e));
		}
	}

	private void later(LearningRun from, Runnable task) {
		ui.execute(() -> {
			if (run == from) {
				task.run();
			}
		});
	}

	private void end() {
		run = null;
		timer.stop();
	}

	private void fail(Throwable thrown) {
		end();
		failure = thrown;
		showCurrent();
		changed.run();
	}

	private void reached(LearningProgress progress) {
		if (progress.getPart() == LearningProgress.Part.DATA) {
			return;
		}
		Stage stage = progress.getPart() == LearningProgress.Part.ARCS ? Stage.ARCS : Stage.SHARES;
		if (rows.get(current).stage != stage) {
			done = 0;
			show(stage);
		}
		resamples = progress.getResamples();
		done = Math.max(done, progress.getResamplesDone()); // the threads of the resamples may arrive out of order
		showCurrent();
	}

	/** Closes the parts before this one with their time. */
	private void show(Stage stage) {
		while (current < rows.size() - 1 && rows.get(current).stage != stage) {
			long now = clock.getAsLong();
			rows.get(current).time = now - since;
			since = now;
			current++;
			done = 0; // the counts are those of the part that was closed
			resamples = 0;
		}
		showCurrent();
	}

	private void tick() {
		rows.get(current).icon.turn++;
		showCurrent();
	}

	private void showCurrent() {
		CanvasPalette palette = CanvasPalette.current();
		boolean failed = failure != null;
		long elapsed = clock.getAsLong() - since;
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			State state = finished || i < current ? State.DONE
					: i > current ? State.WAITING : failed ? State.FAILED : State.RUNNING;
			row.show(state, state == State.RUNNING ? elapsed : row.time, line(row.stage, state, elapsed), palette);
		}
		double within = resamples == 0 ? 0 : (double) done / resamples;
		bar.setValue((int) (1000 * (current + within) / rows.size()));
		bar.setForeground(palette.accent());
		bar.setVisible(!failed && !finished);
		title.setText(words.getString(finished ? "running.done" : failed ? "running.stopped" : "running.title"));
		subtitle.setVisible(!failed && !finished);
		String key = rows.get(current).stage + " " + (int) (within * 4);
		if (!key.equals(announced)) {
			announced = key; // once for each part and every 25%
			bar.getAccessibleContext().setAccessibleName(rows.get(current).name.getText() + " "
					+ NumberFormat.getPercentInstance(words.getLocale()).format(bar.getPercentComplete()));
		}
		boolean canStop = !failed && !finished && resamples > 0 && done >= FEWEST_TO_KEEP && done < resamples;
		stop.setVisible(canStop);
		stop.setEnabled(!stopped);
		stop.setText(format("running.stop", done));
		String stopNote = request.getMethod().isAveraged() ? "running.note.stopAveraged" : "running.note.stop";
		note.setText(canStop ? format(stopNote, done) : words.getString("running.note.cancel"));
		note.setForeground(palette.mutedText());
		note.setVisible(!failed && !finished);
		why.setText(failed ? reason(failure) : "");
		why.setForeground(palette.warning());
		why.setVisible(failed);
		again.setVisible(failed);
		copy.setVisible(failed);
		revalidate();
		repaint();
	}

	private String reason(Throwable thrown) {
		if (thrown instanceof OutOfMemoryError) {
			return words.getString("running.noMemory");
		}
		// the program's own text is in Copy the details
		return format("running.failed", rows.get(current).name.getText());
	}

	private String line(Stage stage, State state, long elapsed) {
		if (state == State.WAITING || state == State.FAILED) {
			return "";
		}
		if (stage == Stage.DATA) {
			return state == State.DONE ? format("running.DATA.done", request.getData().getCaseCount(),
					request.getVariables().size()) : "";
		}
		if (state == State.DONE) {
			return stage == Stage.ARCS && arcs >= 0 ? format("running.ARCS.done", arcs) : "";
		}
		if (resamples == 0 || stage == Stage.TABLES) {
			return "";
		}
		String line = format("running.resample", done, resamples);
		if (done < 3 || done >= resamples || stopped) {
			return line;
		}
		long seconds = Math.max(1, Math.round(elapsed / 1e9 * (resamples - done) / done));
		return line + " \u00b7 " + (seconds < 90 ? format("running.leftSeconds", seconds)
				: format("running.leftMinutes", Math.round(seconds / 60.0)));
	}

	private String format(String key, Object... values) {
		return new MessageFormat(words.getString(key), words.getLocale()).format(values);
	}

	private void build() {
		setOpaque(false);
		setLayout(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.anchor = GridBagConstraints.WEST;
		c.insets = new Insets(UIScale.scale(6), 0, UIScale.scale(6), 0);
		title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.4f));
		title.setForeground(CanvasPalette.current().text());
		title.setName("title");
		add(title, c);
		subtitle.setText(words.getString("running.subtitle"));
		subtitle.setForeground(CanvasPalette.current().mutedText());
		add(subtitle, c);
		JPanel card = new Card();
		add(card, c);
		c.insets = new Insets(UIScale.scale(6), UIScale.scale(20), UIScale.scale(6), UIScale.scale(20));
		boolean averaged = request.getMethod().isAveraged();
		for (Stage stage : Stage.values()) {
			if (stage != Stage.SHARES || !averaged && request.getResamples() > 0 && !hasGaps()) {
				Row row = new Row(stage);
				rows.add(row);
				card.add(row, c);
			}
		}
		bar.setName("bar");
		note.setName("note");
		why.setName("why");
		bar.setPreferredSize(new Dimension(UIScale.scale(100), UIScale.scale(8)));
		card.add(bar, c);
		card.add(why, c);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(8), 0));
		buttons.setOpaque(false);
		buttons.setBorder(BorderFactory.createEmptyBorder(0, -UIScale.scale(8), 0, 0));
		stop.setName("stop");
		stop.addActionListener(e -> stopHere());
		again.setName("again");
		again.setText(words.getString("running.tryAgain"));
		again.addActionListener(e -> start());
		copy.setName("copy");
		copy.setText(words.getString("running.copy"));
		copy.addActionListener(e -> clipboard.accept(details()));
		buttons.add(stop);
		buttons.add(again);
		buttons.add(copy);
		card.add(buttons, c);
		card.add(note, c);
		c.weighty = 1;
		c.insets = new Insets(0, 0, 0, 0);
		add(Box.createGlue(), c);
		showCurrent();
	}

	private boolean hasGaps() {
		return request.getVariables().stream().anyMatch(name -> request.getData().getMissingCount(name) > 0);
	}

	/** The box around the parts and the buttons */
	private static final class Card extends JPanel {
		private static final long serialVersionUID = 1L;

		Card() {
			super(new GridBagLayout());
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), 0, UIScale.scale(12), 0));
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(palette.nodeFill());
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, UIScale.scale(16), UIScale.scale(16));
			g2.setColor(palette.divider());
			g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, UIScale.scale(16), UIScale.scale(16));
			g2.dispose();
		}
	}

	private enum State {
		WAITING, RUNNING, DONE, FAILED
	}

	/** A part: its mark, its name over what it is doing or found, and its time. */
	private final class Row extends JPanel {
		private static final long serialVersionUID = 1L;

		final Stage stage;
		final Icon icon = new Icon();
		final JLabel name = new JLabel();
		private final JLabel line = new JLabel();
		private final JLabel took = new JLabel();
		long time = -1;

		Row(Stage stage) {
			super(new BorderLayout(UIScale.scale(14), 0));
			this.stage = stage;
			setName("part." + stage);
			setOpaque(false);
			name.setText(words.getString("running." + stage));
			JPanel middle = new JPanel();
			middle.setOpaque(false);
			middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
			middle.add(name);
			middle.add(line);
			add(icon, BorderLayout.WEST);
			add(middle, BorderLayout.CENTER);
			add(took, BorderLayout.EAST);
		}

		void show(State state, long nanos, String text, CanvasPalette palette) {
			icon.state = state;
			name.setFont(name.getFont().deriveFont(state == State.RUNNING ? Font.BOLD : Font.PLAIN));
			name.setForeground(state == State.WAITING ? palette.mutedText() : palette.text());
			line.setText(text);
			line.setName("line." + stage);
			line.setForeground(palette.mutedText());
			line.setVisible(!text.isEmpty());
			NumberFormat seconds = NumberFormat.getNumberInstance(words.getLocale());
			seconds.setMinimumFractionDigits(1);
			seconds.setMaximumFractionDigits(1);
			took.setText(nanos < 0 || state == State.WAITING ? ""
					: nanos < 100_000_000L ? words.getString("running.under")
							: format("running.took", seconds.format(nanos / 1e9)));
			took.setForeground(palette.mutedText());
			name.getAccessibleContext().setAccessibleDescription(words.getString("running.state." + state));
		}
	}

	/** A tick when done, a turning arc while it runs, a ring before, and an exclamation mark if it failed. */
	private static final class Icon extends JComponent {
		private static final long serialVersionUID = 1L;

		State state = State.WAITING;
		int turn;

		Icon() {
			setPreferredSize(new Dimension(UIScale.scale(26), UIScale.scale(26)));
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.translate(0, (getHeight() - UIScale.scale(26)) / 2);
			g2.scale(UIScale.getUserScaleFactor(), UIScale.getUserScaleFactor());
			g2.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (state == State.DONE || state == State.FAILED) {
				g2.setColor(state == State.DONE ? palette.accent() : palette.warning());
				g2.fillOval(1, 1, 24, 24);
				g2.setColor(palette.canvas());
				if (state == State.DONE) {
					g2.drawPolyline(new int[] { 7, 11, 19 }, new int[] { 13, 17, 9 }, 3);
				} else {
					g2.drawLine(13, 7, 13, 14);
					g2.drawLine(13, 19, 13, 19);
				}
			} else {
				g2.setColor(palette.mutedText());
				g2.drawOval(3, 3, 20, 20);
				if (state == State.RUNNING) {
					g2.setColor(palette.accent());
					g2.drawArc(3, 3, 20, 20, 90 - 30 * (turn % 12), -140);
				}
			}
			g2.dispose();
		}
	}
}
