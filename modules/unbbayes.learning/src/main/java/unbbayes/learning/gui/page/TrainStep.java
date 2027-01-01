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
 * Step 3 of <i>Learn a classifier</i> from scores: there is nothing to choose, so one button learns the network from the
 * ticked clues, and then opens it.
 */
public class TrainStep implements LearningStep {

	private final ResourceBundle words;
	private final VariablesStep variables;
	private final Runnable ready;
	private final Consumer<ProbabilisticNetwork> open;
	private final JPanel panel = new JPanel(new BorderLayout(0, UIScale.scale(8)));
	private final LearnStep.Text said = new LearnStep.Text();
	private final LearnStep.Warning warning = new LearnStep.Warning();
	private SwingWorker<ClueScores.Trained, Void> work;
	/** The network that was learned and not opened yet, and the ticked clues it was learned from. */
	private ProbabilisticNetwork learned;
	private ClueScores learnedFrom;
	private Runnable changed = () -> {
	};

	/**
	 * @param variables : step 2, whose ticked clues are trained
	 * @param ready     : runs when a network has been learned
	 * @param open      : opens the learned network
	 */
	public TrainStep(ResourceBundle words, VariablesStep variables, Runnable ready,
			Consumer<ProbabilisticNetwork> open) {
		this.words = words;
		this.variables = variables;
		this.ready = ready;
		this.open = open;
		panel.setName("trainStep");
		panel.setOpaque(false);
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
		if (variables.clueScores() != learnedFrom) {
			learned = null; // the ticks or what is predicted may be others now
		}
		said.setText(text());
	}

	/** @return what will be learned, and how many rows and cells can't be used; it stays while the network is ready */
	private String text() {
		String predicted = variables.predicted();
		String text = MessageFormat.format(words.getString("trainScoresText"), predicted);
		int leftOut = variables.rowsWithoutPredicted();
		if (leftOut == 1) {
			text += "\n" + MessageFormat.format(words.getString("trainRowLeftOut"), predicted);
		} else if (leftOut > 1) {
			text += "\n" + MessageFormat.format(words.getString("trainRowsLeftOut"), leftOut, predicted);
		}
		ClueScores scores = variables.clueScores();
		long bad = scores == null ? 0 : scores.getBadCellCount();
		if (bad == 1) {
			text += "\n" + words.getString("badCell");
		} else if (bad > 1) {
			text += "\n" + MessageFormat.format(words.getString("badCells"), bad);
		}
		return text;
	}

	@Override
	public String status() {
		return busy() ? words.getString("trainingNow") : learned != null ? words.getString("trainReady") : null;
	}

	@Override
	public boolean busy() {
		return work != null;
	}

	@Override
	public Action mainAction() {
		if (variables.clueScores() == null) {
			return null;
		}
		final boolean busy = busy(), done = learned != null;
		return new AbstractAction(words.getString(busy ? "cancel" : done ? "openNetwork" : "learn")) {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (busy) {
					close();
					changed.run();
				} else if (done) {
					ProbabilisticNetwork network = learned;
					learned = null;
					open.accept(network);
					changed.run();
				} else {
					train();
				}
			}
		};
	}

	/** Learns from the ticked clues off the event thread. */
	private void train() {
		final ClueScores scores = variables.clueScores();
		warning.setVisible(false);
		work = new SwingWorker<ClueScores.Trained, Void>() {
			@Override
			protected ClueScores.Trained doInBackground() {
				return scores.train();
			}

			@Override
			protected void done() {
				if (work != this) {
					return; // cancelled, or the task was left
				}
				work = null;
				try {
					learned = get().getNetwork();
					learnedFrom = scores;
					ready.run();
				} catch (ExecutionException e) {
					e.getCause().printStackTrace();
					warning.title.setText(words.getString("trainFailed"));
					warning.text.setText(words.getString(
							e.getCause() instanceof OutOfMemoryError ? "trainNoMemory" : "trainError"));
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
	public boolean hasChanges() {
		return learned != null;
	}

	@Override
	public void kept() {
		learned = null;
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
