package unbbayes.util.extension.bn.inference;

/**
 * What the user should know about a calculation although it has an answer, for example that a sampler stopped at its time limit
 * (#4259). Both texts are in the language of UnBBayes. A class and not a record, because UnBBayes 4 gets it too, with Java 8.
 *
 * @see IInferenceAlgorithm#getStatusNotice()
 */
public final class StatusNotice {

	private final String text;
	private final String explanation;

	/**
	 * @param text one short sentence for the status line, without a full stop
	 * @param explanation what it means for the numbers, for the tooltip; may be null
	 */
	public StatusNotice(String text, String explanation) {
		this.text = text;
		this.explanation = explanation;
	}

	/** @return one short sentence for the status line, without a full stop */
	public String text() {
		return text;
	}

	/** @return what it means for the numbers, for the tooltip; may be null */
	public String explanation() {
		return explanation;
	}
}
