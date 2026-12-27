package unbbayes.util.extension.bn.inference;

/**
 * What the user should know about a calculation although it has an answer, for example that a sampler stopped at its time limit
 * (#4259). Both texts are in the language of UnBBayes.
 *
 * @param text one short sentence for the status line, without a full stop
 * @param explanation what it means for the numbers, for the tooltip; may be null
 * @see IInferenceAlgorithm#getStatusNotice()
 */
public record StatusNotice(String text, String explanation) {
}
