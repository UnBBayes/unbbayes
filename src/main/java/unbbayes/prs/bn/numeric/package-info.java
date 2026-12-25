/**
 * Numeric nodes without the network: their type, the edges of their bins, their distributions with the formulas behind them,
 * and the parser of the text. The design is in docs/design/lpd2.md, Part A.
 * <p>
 * <b>Public API</b> since 4.53.0: the public classes here only get additions within a major version. The exceptions say so
 * themselves: {@link unbbayes.prs.bn.numeric.NumericPartText}, and most of {@link unbbayes.prs.bn.numeric.OptionWeights}.
 * A program makes its own {@link unbbayes.prs.bn.numeric.ParentTypes} and {@link unbbayes.prs.bn.numeric.ParentValues}, so a
 * method added there has a default. Only UnBBayes makes a {@link unbbayes.prs.bn.numeric.NumericDistribution}, so it can get
 * methods without one.
 */
package unbbayes.prs.bn.numeric;
