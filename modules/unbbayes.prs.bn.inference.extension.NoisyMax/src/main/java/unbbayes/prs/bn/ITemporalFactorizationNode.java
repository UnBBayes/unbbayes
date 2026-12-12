package unbbayes.prs.bn;

/**
 * Nodes implementing this interface will be considered to use Inter-Causal
 * Independence, and will be factorized by
 * {@link unbbayes.util.extension.bn.inference.TemporalFactorizationInferenceAlgorithmOptionPanel}
 * in order to optimize for {@link unbbayes.prs.bn.JunctionTreeAlgorithm}
 * 
 * @author Shou Matsumoto
 * @deprecated use a {@link ProbabilisticNode} with
 *             {@link unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceChecker}
 *             and/or
 *             {@link unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter}
 *             instead
 */
public interface ITemporalFactorizationNode {

}
