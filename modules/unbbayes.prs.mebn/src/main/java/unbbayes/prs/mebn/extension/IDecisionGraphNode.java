package unbbayes.prs.mebn.extension;

/**
 * Marks a node of a plug-in that stands for a decision or a utility, such as MEDG's. The ways of building the network that come
 * with MEBN don't know what such a node is: they would answer a question about it with numbers that mean nothing, so they
 * refuse it. A plug-in's own way of building networks answers it (MEDG's <i>SSID generator</i>).
 */
public interface IDecisionGraphNode {
}
