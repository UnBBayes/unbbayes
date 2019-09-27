package unbbayes.prs.bn.cpt;

import unbbayes.prs.bn.ProbabilisticTable;

/**
 * This is a common interface for operations
 * that can be executed in probabilistic tables,
 * such as normalization, filling with uniform distribution,
 * etc.
 */
public interface ITableFunction extends Comparable<ITableFunction> {
	
	public String getFunctionName();
	
	public void applyFunction(ProbabilisticTable table);

}
