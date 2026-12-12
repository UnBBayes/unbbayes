package unbbayes.evaluation.exception;

/**
 * Thrown by an evaluation that stopped because it was cancelled, with
 * {@link unbbayes.evaluation.IEvaluation#cancel()} or by interrupting the thread that runs
 * it (issue #121).
 */
public class EvaluationCancelledException extends EvaluationException {

	private static final long serialVersionUID = 1L;

	public EvaluationCancelledException() {
		super("Evaluation cancelled");
	}

}
