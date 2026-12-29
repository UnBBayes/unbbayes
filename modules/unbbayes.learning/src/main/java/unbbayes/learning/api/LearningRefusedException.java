package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A run that didn't start, because its request has a problem that stops it.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public class LearningRefusedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient List<LearningProblem> problems;

	LearningRefusedException(List<LearningProblem> problems) {
		super(text(problems));
		this.problems = Collections.unmodifiableList(new ArrayList<LearningProblem>(problems));
	}

	private static String text(List<LearningProblem> problems) {
		StringBuilder text = new StringBuilder("This request can't be learned:");
		for (LearningProblem problem : problems) {
			text.append('\n').append(problem);
		}
		return text.toString();
	}

	/** @return the problems that stop the run */
	public List<LearningProblem> getProblems() {
		return problems == null ? Collections.<LearningProblem>emptyList() : problems;
	}
}
