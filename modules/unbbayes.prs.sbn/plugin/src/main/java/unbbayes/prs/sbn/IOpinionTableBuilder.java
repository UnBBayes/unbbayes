package unbbayes.prs.sbn;

import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.cpt.IProbabilityFunctionAdapter;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;
import unbbayes.prs.bn.cpt.ITableFunction;

/**
 * <p>
 * Common interface for builders that can translate conditional count tables
 * (stored as property in {@link unbbayes.prs.Network#getProperty(String)} with
 * keys = {@link unbbayes.io.CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} +
 * [NODE NAME]) to opinion tables (or the inverse).
 * </p>
 * <p>
 * Conditional count tables represent the Beta/Dirichlet parameters, so they can
 * be directly translated to opinions as a tuple (p1, p2, ..., pN, uncertainty,
 * baseRate), whose:
 * </p>
 * <ul>
 * <li>p1, p2, ..., pN : committed/known beliefs/probabilities on states 1, ...,
 * N;</li>
 * <li>uncertainty : uncommitted belief (i.e., epistemic uncertainty);</li>
 * <li>baseRate : default distribution when there is no committed belief (it's
 * often uniform by default).</li>
 * </ul>
 * <p>
 * A typical use case of implementations of this interface would be:
 * <ol>
 * <li>Call {@link unbbayes.prs.Network#getProperty(String)} with key =
 * {@link unbbayes.io.CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} + [NODE
 * NAME] to retrieve the count table (aka Beta/Dirichlet parameters) of a
 * node.</li>
 * <li>Call {@link #loadProbabilityFunction(IProbabilityFunction)} to construct
 * a in-memory representation of a conditional opinion table based on the
 * retrieved count table.</li>
 * <li>Call {@link #getProbabilityFunction()} to obtain the generated opinion
 * table.</li>
 * <li>Make any changes to the values (not the structure) in the opinion table
 * (e.g., change some beliefs or epistemic uncertainty).</li>
 * <li>Call {@link #applyFunction(PotentialTable)} to overwrite the count table
 * to reflect the newest changes to beliefs in the opinion table.</li>
 * <li>Call {@link unbbayes.prs.Network#addProperty(String, Object)} to store
 * the modified count table.</li>
 * <li>Use any class/method to operate with the count table, such as
 * {@link unbbayes.io.CountCompatibleNetIO} or
 * {@link unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm}</li>
 * </ol>
 * </p>
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see unbbayes.io.CountCompatibleNetIO
 * @see unbbayes.io.CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX
 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm
 * @see OpinionTableBuilder
 */
public interface IOpinionTableBuilder extends IProbabilityFunctionAdapter, IProbabilityFunctionFactory, ITableFunction {

	/**
	 * The builder function that constructs an opinion table from a count table. The
	 * constructed opinion table should be stored so that it can be retrieved later
	 * with {@link #getOpinionTable()}.
	 * 
	 * translate counts to opinion -eager translation
	 * 
	 * @param countTable : the original conditional count table. Conditional count
	 *                   tables represent the Beta/Dirichlet parameters.
	 */
	@Override
	public void loadProbabilityFunction(IProbabilityFunction countTable);
	

	/**
	 * Obtains the opinion table built in the last call of
	 * {@link #loadProbabilityFunction(IProbabilityFunction)} (i.e., the opinion
	 * table translated from the wrapped count table).
	 * 
	 * translate counts to opinion -lazy translation
	 * 
	 * @return a reference to the opinion table built by
	 *         {@link #loadProbabilityFunction(IProbabilityFunction)}.
	 */
	public IProbabilityFunction getOpinionTable();

	/**
	 * Returns the original count table that was passed to
	 * {@link #loadProbabilityFunction(IProbabilityFunction)}
	 * 
	 * @return the original count table.
	 */
	@Override
	public IProbabilityFunction getProbabilityFunction();

	/**
	 * A helper function that can be used to overwrite an existing count table based
	 * on the values stored/changed in {@link #getOpinionTable()}.
	 * 
	 * translate opinion table to counts 
	 * 
	 * @param opinionTable : this is usually the {@link #getOpinionTable()} after
	 *                     user edits. It should be structurally compatible with the
	 *                     original count table provided in
	 *                     {@link #loadProbabilityFunction(IProbabilityFunction)}.
	 *                     The {@link #getProbabilityFunction()} shall be
	 *                     overwritten with Beta/Dirichlet parameters estimated from
	 *                     this opinion table.
	 *                     
	 *                     
	 */
	@Override
	public void applyFunction(PotentialTable opinionTable);  

	/**
	 * @return a default implementation of {@link IOpinionTableBuilder}
	 */
	public static IOpinionTableBuilder newInstance() {
		return OpinionTableBuilder.getInstance();
	}

}
