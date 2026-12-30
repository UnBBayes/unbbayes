package unbbayes.prs.mebn.extension;

/**
 * Marks a way of building the network that can answer a question about a decision or a utility ({@link IDecisionGraphNode}),
 * such as MEDG's <i>SSID generator</i>. Every other one is refused such a question, because it would answer with numbers that
 * mean nothing.
 */
public interface IDecisionSSBNGenerator {
}
