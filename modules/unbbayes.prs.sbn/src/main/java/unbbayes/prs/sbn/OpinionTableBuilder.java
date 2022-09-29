package unbbayes.prs.sbn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

	private static Logger logger = LoggerFactory.getLogger(OpinionTableBuilder.class);

	/**
	 * Default constructor is protected to avoid direct public access, but also to
	 * allow inheritance. For public access, use {@link #getInstance()} instead.
	 * 
	 * @see #getInstance()
	 */
	protected OpinionTableBuilder() {
		// Auto-generated constructor stub
	}

	public static IOpinionTableBuilder getInstance() {
		return new OpinionTableBuilder();
	}

	@Override
	public String getFunctionName() {
		return "Opinion-Beta/Dirichlet";
	}

	@Override
	public int compareTo(ITableFunction arg0) {
		return Integer.compare(this.hashCode(), arg0.hashCode());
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
		throw new UnsupportedOperationException("Not implemented yet");
	}

}
