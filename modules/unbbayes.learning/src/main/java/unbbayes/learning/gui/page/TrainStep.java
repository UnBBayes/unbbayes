package unbbayes.learning.gui.page;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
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

import unbbayes.learning.api.ClassifierShape;
import unbbayes.learning.api.ClueScores;
import unbbayes.learning.api.LearningRequest;
import unbbayes.learning.api.LearningRun;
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
	private SwingWorker<ProbabilisticNetwork, Void> work;
	/** The network that was learned and not opened yet, and the ticked clues it was learned from. */
	private ProbabilisticNetwork learned;
	private Object learnedFrom;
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
		if (!Objects.equals(choices(), learnedFrom)) {
			learned = null; // the ticks or what is predicted may be others now
		}
		said.setText(text());
	}

	/** @return what will be learned, and how many rows and cells can't be used; it stays while the network is ready */
	private String text() {
		String predicted = variables.predicted();
		boolean tree = variables.isTree();
		String text = tree ? words.getString("trainTreeText")
				: MessageFormat.format(words.getString("trainScoresText"), predicted);
		if (tree) {
			return text + notForTree(predicted); // a row with a gap still counts in the tables
		}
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

	/** @return the line about rows that miss a value, or nothing when there is none */
	private String notForTree(String predicted) {
		LearningRequest.Builder request = variables.request();
		if (request == null) {
			return "";
		}
		List<String> clues = new ArrayList<String>(variables.getVariables());
		clues.remove(predicted);
		int rows = ClassifierShape.rowsNotForTree(request.build().getData(), predicted, clues);
		return rows == 0 ? "" : "\n" + (rows == 1 ? words.getString("trainTreeGap")
				: MessageFormat.format(words.getString("trainTreeGaps"), rows));
	}

	@Override
	public String status() {
		return busy() ? words.getString("trainingNow") : learned != null ? words.getString("trainReady") : null;
	}

	@Override
	public boolean busy() {
		return work != null;
	}

	/** @return what a network would be learned from, or null while there is nothing this step can learn */
	private Object choices() {
		if (!variables.isTree()) {
			return variables.areScores() ? variables.clueScores() : null;
		}
		LearningRequest.Builder request = variables.request();
		return request == null ? null
				: Arrays.asList(request.build().getData(), variables.predicted(), variables.getVariables());
	}

	/** @return what learns the network, from the choices as they are now */
	private Callable<ProbabilisticNetwork> learning() {
		if (!variables.isTree()) {
			ClueScores scores = variables.clueScores();
			return () -> scores.train().getNetwork();
		}
		LearningRequest.Builder request = variables.request();
		String predicted = variables.predicted();
		return () -> new LearningRun(ClassifierShape.onAtMostOneOther(request, predicted).build()).learn()
				.createNetwork();
	}

	@Override
	public Action mainAction() {
		if (choices() == null) {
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
		final Object from = choices();
		final boolean tree = variables.isTree();
		final Callable<ProbabilisticNetwork> learning = learning();
		warning.setVisible(false);
		work = new SwingWorker<ProbabilisticNetwork, Void>() {
			@Override
			protected ProbabilisticNetwork doInBackground() throws Exception {
				return learning.call();
			}

			@Override
			protected void done() {
				if (work != this) {
					return; // cancelled, or the task was left
				}
				work = null;
				try {
					learned = get();
					learnedFrom = from;
					ready.run();
				} catch (ExecutionException e) {
					e.getCause().printStackTrace();
					warning.title.setText(words.getString("trainFailed"));
					warning.text.setText(words.getString(
							e.getCause() instanceof OutOfMemoryError ? "trainNoMemory"
									: tree ? "treeError" : "trainError"));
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
