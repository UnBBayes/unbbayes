package unbbayes.prs.mebn.kb.extension.triplestore;

import unbbayes.prs.mebn.kb.ExplainedProblem;

/** A question was asked and no triplestore is connected. */
public class NotConnectedException extends IllegalStateException implements ExplainedProblem {

	private static final long serialVersionUID = 1L;

	public NotConnectedException() {
		super(TriplestoreWords.get("NotConnected"));
	}

	@Override
	public String getHeadline() {
		return TriplestoreWords.get("NotConnectedHeadline");
	}

	@Override
	public String getExplanation() {
		return TriplestoreWords.get("NotConnectedFacts");
	}

	@Override
	public String getOptionsLink() {
		return TriplestoreWords.get("ConnectLink");
	}

	@Override
	public String getOptionsField() {
		return "DatabaseURL";
	}
}
