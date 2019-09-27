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
	 */
	@Override
	public synchronized IProbabilityFunction getProbabilityFunction() {
		if (isUseProxy()) {
			return ProbabilisticTableProxy.getInstance();
		} else {
			return new ProbabilisticTable();
		}
	}

}
