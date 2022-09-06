package unbbayes.prs.sbn;

import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.cpt.ITableFunction;

/**
 * 
 * Default implementation of {@link IOpinionTableBuilder}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class OpinionTableBuilder implements IOpinionTableBuilder {

	/**
	 * 
	 */
	public OpinionTableBuilder() {
		// TODO Auto-generated constructor stub
	}

	@Override
	public String getFunctionName() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public int compareTo(ITableFunction arg0) {
		// TODO Auto-generated method stub
		return 0;
	}

	@Override
	public void loadProbabilityFunction(IProbabilityFunction countTable) {
		// TODO Auto-generated method stub

	}

	@Override
	public IProbabilityFunction getProbabilityFunction() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void applyFunction(PotentialTable countTable) {
		// TODO Auto-generated method stub

	}

}
