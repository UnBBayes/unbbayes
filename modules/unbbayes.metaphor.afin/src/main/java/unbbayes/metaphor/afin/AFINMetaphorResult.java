package unbbayes.metaphor.afin;

import java.util.ResourceBundle;

import unbbayes.metaphor.MetaphorResult;

/**
 * The AFIN metaphor's report: the medical metaphor's {@link MetaphorResult} (issue #382) with the
 * texts of {@link unbbayes.metaphor.afin.resources.AFINMetaphorResources}, the same report tab
 * title for likely and unlikely states, and no phrase-group headers.
 */
public class AFINMetaphorResult extends MetaphorResult {
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.metaphor.afin.resources.AFINMetaphorResources.class.getName());

	@Override
	protected String getLikelyListTitle() {
		return resource.getString("HighestProb");
	}

	@Override
	protected String getUnlikelyListTitle() {
		return resource.getString("LowestProb");
	}

	@Override
	protected String getDescriptionTabTitle() {
		return resource.getString("Description");
	}

	@Override
	protected String getReportTabTitle(boolean likely) {
		return resource.getString("Conditionant");
	}

	@Override
	protected String getPhraseGroupHeader(String header) {
		return null;
	}
}
