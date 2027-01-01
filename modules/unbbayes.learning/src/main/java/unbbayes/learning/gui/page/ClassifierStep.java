package unbbayes.learning.gui.page;

import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.Action;
import javax.swing.JComponent;

import unbbayes.learning.api.ClassifierShape;
import unbbayes.learning.api.LearningRequest;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Step 3 of <i>Learn a classifier</i>. With <i>As the data say</i> (BAN) it is the step of <i>Learn a network</i>, with
 * its methods; for a tree and for scores there is nothing to choose, and it is a {@link TrainStep}.
 */
public class ClassifierStep implements LearningStep {

	private final VariablesStep variables;
	private final TrainStep train;
	private final LearnStep learn;

	/**
	 * @param variables : step 2, which says what is predicted, from which clues and how they may depend
	 * @param ready     : runs when a network has been learned
	 * @param open      : opens the learned network
	 */
	public ClassifierStep(ResourceBundle words, VariablesStep variables, Runnable ready,
			Consumer<ProbabilisticNetwork> open) {
		this.variables = variables;
		train = new TrainStep(words, variables, ready, open);
		learn = new LearnStep(words, this::request);
		learn.forClassifier(variables::predicted, names -> {
			List<String> clues = new ArrayList<String>(names);
			clues.remove(variables.predicted());
			return ClassifierShape.asTheDataSay(variables.predicted(), clues);
		});
		learn.whenLearned(ready);
		learn.onOpen((network, request) -> open.accept(network));
	}

	private LearningRequest.Builder request() {
		return variables.isAsData() ? variables.request() : null;
	}

	private LearningStep current() {
		return variables.isAsData() ? learn : train;
	}

	@Override
	public String name() {
		return train.name();
	}

	@Override
	public JComponent component() {
		return current().component();
	}

	@Override
	public String line() {
		return current().line();
	}

	@Override
	public boolean back() {
		return current().back();
	}

	@Override
	public String problem() {
		return current().problem();
	}

	@Override
	public String status() {
		return current().status();
	}

	@Override
	public Action mainAction() {
		return current().mainAction();
	}

	@Override
	public boolean offersNext() {
		return false; // it is the last step
	}

	@Override
	public boolean busy() {
		return current().busy();
	}

	@Override
	public void shown() {
		current().shown();
	}

	@Override
	public void close() {
		train.close();
		learn.close();
	}

	@Override
	public boolean hasChanges() {
		// what was learned with the other shape is still there, and closing would lose it too
		return train.hasChanges() || learn.hasChanges();
	}

	@Override
	public void kept() {
		train.kept();
		learn.kept();
	}

	@Override
	public void lost() {
		train.lost();
		learn.lost();
	}

	@Override
	public void onChange(Runnable changed) {
		train.onChange(changed);
		learn.onChange(changed);
	}
}
