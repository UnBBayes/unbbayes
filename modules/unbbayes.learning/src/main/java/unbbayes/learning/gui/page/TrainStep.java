package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.text.MessageFormat;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.learning.api.ClueScores;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Step 3 of <i>Learn a classifier</i> from scores: there is nothing to choose, so one button makes the network from the
 * ticked clues and opens it. Files of states (TAN and BAN) aren't learned here yet.
 */
public class TrainStep implements LearningStep {

	private final ResourceBundle words;
	private final VariablesStep variables;
	private final Consumer<ProbabilisticNetwork> open;
	private final JPanel panel = new JPanel(new BorderLayout(0, UIScale.scale(8)));
	private final LearnStep.Text said = new LearnStep.Text();
	private final LearnStep.Warning warning = new LearnStep.Warning();
	private SwingWorker<ClueScores.Trained, Void> work;
	private Runnable changed = () -> {
	};

	/**
	 * @param variables : step 2, whose ticked clues are trained
	 * @param open      : opens the trained network
	 */
	public TrainStep(ResourceBundle words, VariablesStep variables, Consumer<ProbabilisticNetwork> open) {
		this.words = words;
		this.variables = variables;
		this.open = open;
		panel.setName("trainStep");
		panel.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(20), UIScale.scale(12),
				UIScale.scale(20)));
		said.setName("trainSaid");
		warning.setName("trainWarning");
		warning.setVisible(false);
		panel.add(said, BorderLayout.NORTH);
		JPanel below = new JPanel(new BorderLayout());
		below.setOpaque(false);
		below.add(warning, BorderLayout.NORTH);
		panel.add(below, BorderLayout.CENTER);
	}

	@Override
	public String name() {
		return words.getString("learnStep");
	}

	@Override
	public JComponent component() {
		return panel;
	}

	@Override
	public String line() {
		return null;
	}

	@Override
	public void shown() {
		warning.setVisible(false);
		said.setText(words.getString(variables.clueScores() == null ? "trainOnlyScores" : "trainScoresText"));
	}

	@Override
	public String status() {
		return busy() ? words.getString("trainingNow") : null;
	}

	@Override
	public boolean busy() {
		return work != null && !work.isDone();
	}

	@Override
	public Action mainAction() {
		if (variables.clueScores() == null || busy()) {
			return null;
		}
		return new AbstractAction(words.getString("learn")) {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				train();
			}
		};
	}

	/** Trains the ticked clues off the event thread, then opens the network. */
	void train() {
		final ClueScores scores = variables.clueScores();
		warning.setVisible(false);
		work = new SwingWorker<ClueScores.Trained, Void>() {
			@Override
			protected ClueScores.Trained doInBackground() {
				return scores.train();
			}

			@Override
			protected void done() {
				if (work != this || isCancelled()) {
					return; // the task was left
				}
				work = null;
				try {
					ClueScores.Trained trained = get();
					if (trained.getRowsLeftOut() > 0) {
						said.setText(words.getString("trainScoresText") + "\n"
								+ MessageFormat.format(words.getString("trainedLeftOut"), trained.getRowsLeftOut()));
					}
					open.accept(trained.getNetwork());
				} catch (ExecutionException e) {
					e.getCause().printStackTrace();
					warning.title.setText(words.getString("trainFailed"));
					warning.text.setText(e.getCause().getMessage());
					warning.setVisible(true);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				changed.run();
			}
		};
		work.execute();
		changed.run();
	}

	@Override
	public void close() {
		if (work != null) {
			work.cancel(false);
			work = null;
		}
	}

	@Override
	public void onChange(Runnable changed) {
		this.changed = changed;
	}
}
