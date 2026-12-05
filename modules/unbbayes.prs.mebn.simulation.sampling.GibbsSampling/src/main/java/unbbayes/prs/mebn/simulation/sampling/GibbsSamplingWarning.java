package unbbayes.prs.mebn.simulation.sampling;

import java.text.MessageFormat;
import java.util.ResourceBundle;

import unbbayes.prs.mebn.ssbn.SSBNWarning;

/**
 * Warning of the MEBN Gibbs SSBN algorithm (issue #556): the sampled probabilities of this SSBN are not
 * reliable. The MEBN editor lists it in its warning dialog after the query, next to the SSBN.
 * <p>
 * It is raised when the independent chains of {@link unbbayes.simulation.sampling.GibbsSampling} say the
 * estimate is too uncertain: too few effective chains (a few starts carry most of the weight, which happens
 * when the findings are very unlikely a priori), or a standard error above the limit.
 */
public class GibbsSamplingWarning extends SSBNWarning {

	/** The warning code; distinct from the codes of {@link SSBNWarning}. */
	public static final int UNRELIABLE_ESTIMATE = 0x0100;

	/** The texts, loaded with this plug-in's class loader: the core's default loader cannot see them. */
	private static ResourceBundle resource() {
		unbbayes.util.ResourceController controller = unbbayes.util.ResourceController.newInstance();
		return controller.getBundle(unbbayes.prs.mebn.simulation.sampling.resources.Resources.class.getName(),
				controller.getDefaultLocale(), GibbsSamplingWarning.class.getClassLoader());
	}

	private final int chainCount;
	private final double effectiveChainCount;
	private final double largestStandardError;

	/**
	 * @param chainCount chains that counted
	 * @param effectiveChainCount effective number of chains, from the spread of their weights
	 * @param largestStandardError largest standard error of a marginal, as a probability (NaN if unknown)
	 */
	public GibbsSamplingWarning(int chainCount, double effectiveChainCount, double largestStandardError) {
		super(UNRELIABLE_ESTIMATE, null, null);
		this.chainCount = chainCount;
		this.effectiveChainCount = effectiveChainCount;
		this.largestStandardError = largestStandardError;
	}

	/** @return the chains that counted */
	public int getChainCount() {
		return chainCount;
	}

	/** @return the effective number of chains */
	public double getEffectiveChainCount() {
		return effectiveChainCount;
	}

	/** @return the largest standard error of a marginal, as a probability (NaN if unknown) */
	public double getLargestStandardError() {
		return largestStandardError;
	}

	/** @return one line: the probabilities are not reliable, use the default algorithm */
	@Override
	public String getExplanation() {
		return resource().getString("gibbsUnreliable");
	}

	/** @return the numbers behind the warning: chains, effective chains, largest standard error */
	@Override
	public String getDetalhedExplanation() {
		return MessageFormat.format(resource().getString("gibbsUnreliableDetails"), chainCount,
				String.format("%.1f", effectiveChainCount),
				Double.isNaN(largestStandardError) ? "?" : String.format("%.1f", largestStandardError * 100));
	}
}
