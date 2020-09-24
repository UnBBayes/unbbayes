package unbbayes.prs.bn.cpt.impl;

import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.cpt.IProbabilityFunctionFactory;

/**
 * Factory that will instantiate either {@link ProbabilisticTable} or
 * {@link ProbabilisticTableProxy} accordingly to boolean flag.
 * 
 * @author cardialfly
 * @see #isUseProxy()
 */
public class ProbabilisticTableFactory implements IProbabilityFunctionFactory {

	private static final ProbabilisticTableFactory SINGLETON_INSTANCE = new ProbabilisticTableFactory();

	private boolean useProxy = false;

	private boolean isAllZeroConstant = true;

	private boolean uniformMode = false;

	/**
	 * Default constructor made protected to allow inheritance. It's not public
	 * either, for encapsulation.
	 * 
	 * @deprecated use {@link #getInstance()}
	 */
	protected ProbabilisticTableFactory() {
	}

	/**
	 * @return singleton instance of this factory
	 */
	public static IProbabilityFunctionFactory getInstance() {
		return SINGLETON_INSTANCE;
	}

	/**
	 * @return if true, then {@link ProbabilisticTableProxy} will be
	 *         instantiated. If false, then default {@link ProbabilisticTable}
	 *         will be instantiated.
	 */
	public synchronized boolean isUseProxy() {
		return useProxy;
	}

	/**
	 * @param useProxy
	 *            : if true, then {@link ProbabilisticTableProxy} will be
	 *            instantiated. If false, then default
	 *            {@link ProbabilisticTable} will be instantiated
	 */
	public synchronized void setUseProxy(boolean useProxy) {
		this.useProxy = useProxy;
	}

	/**
	 * @return {@link ProbabilisticTableProxy} if {@link #isUseProxy()} is true.
	 *         {@link ProbabilisticTable} if {@link #isUseProxy()} is false.
	 * @see #isAllZeroConstant()
	 */
	@Override
	public synchronized IProbabilityFunction getProbabilityFunction() {
		if (isUseProxy()) {
			ProbabilisticTableProxy ret = ProbabilisticTableProxy.getInstance();
			ret.setAllZeroConstant(isAllZeroConstant());
			ret.setUniformMode(isUniformMode());
			return ret;
		} else {
			return new ProbabilisticTable();
		}
	}


	/**
	 * @return if true, a CPT with all cells with 0% will also be considered as
	 *         constant
	 * @see ProbabilisticTableProxy#isAllZeroConstant()
	 * @see #getProbabilityFunction()
	 */
	public boolean isAllZeroConstant() {
		return isAllZeroConstant;
	}

	/**
	 * @param isAllZeroConstant
	 *            : if true, a CPT with all cells with 0% will also be
	 *            considered as constant
	 * @see ProbabilisticTableProxy#isAllZeroConstant()
	 * @see #getProbabilityFunction()
	 */
	public void setAllZeroConstant(boolean isAllZeroConstant) {
		this.isAllZeroConstant = isAllZeroConstant;
	}
	

	/**
	 * @return true if this CPT should be considered as uniform distribution
	 *         when not initialized. False if this CPT should be considered as
	 *         if the 1st state of the main node in the table is always 100% and
	 *         all other states are 0%. This is usually the default behavior
	 *         when we create a node from the GUI (i.e., the CPT will be 100%
	 *         for 1st node by default), and adding new states will insert cells
	 *         with value = 0%.
	 */
	public boolean isUniformMode() {
		return uniformMode;
	}

	/**
	 * @param uniformMode
	 *            : true if this CPT should be considered as uniform
	 *            distribution when not initialized. False if this CPT should be
	 *            considered as if the 1st state of the main node in the table
	 *            is always 100% and all other states are 0%. This is usually
	 *            the default behavior when we create a node from the GUI (i.e.,
	 *            the CPT will be 100% for 1st node by default), and adding new
	 *            states will insert cells with value = 0%.
	 */
	public void setUniformMode(boolean uniformMode) {
		this.uniformMode = uniformMode;
	}
}
