package unbbayes.prs.mebn.ssbn.exception;

import java.text.MessageFormat;
import java.util.ResourceBundle;

import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.prs.mebn.ssbn.resources.Resources;
import unbbayes.util.ResourceController;

/**
 * A question that has no answer, because the user gave new probabilities to a node and one of its states got more than 0, but the other evidence
 * makes that state impossible (#3482). No likelihood can bring it back. Core refuses the same case. The message is for the user, in their language.
 */
public class ImpossibleNumbersException extends SSBNNodeGeneralException {

	private static final long serialVersionUID = 1L;

	private final transient NewProbabilities numbers;
	private final int state;

	/**
	 * @param numbers what the user gave
	 * @param state   the index of the impossible state
	 */
	public ImpossibleNumbersException(NewProbabilities numbers, int state) {
		super(MessageFormat.format(resources().getString("impossibleNumbers"), numbers.getName(), numbers.getStateName(state),
				numbers.givenText(state, resources().getLocale())));
		this.numbers = numbers;
		this.state = state;
	}

	private static ResourceBundle resources() {
		return ResourceController.newInstance().getBundle(Resources.class.getName());
	}

	/** @return the node and what the user gave */
	public NewProbabilities getNumbers() {
		return numbers;
	}

	/** @return the index of the state that the other evidence makes impossible */
	public int getState() {
		return state;
	}
}
