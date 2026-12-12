package unbbayes.gui.medg.ssid.resources;

import java.util.ListResourceBundle;

/**
 * Texts of the SSID generator's options in MEBN Options &gt; SSBN Algorithm (English, the default), issue #688.
 * {@link SSIDResources_pt} has the Portuguese ones.
 *
 * @see unbbayes.gui.medg.ssid.SSIDOptionPanel
 */
public class SSIDResources extends ListResourceBundle {

	/** Key of the options' title. */
	public static final String TITLE = "ssidOptionsTitle";

	/** Key of the check box that connects the decision node instances. */
	public static final String CONNECT_DECISIONS = "connectDecisionNodes";

	/** Key of the check box that limits the connections to instances of the same resident decision node. */
	public static final String ONLY_SAME_RESIDENT = "onlyConnectSameResidentDecisionNodes";

	@Override
	protected Object[][] getContents() {
		return new Object[][] {
			{ TITLE, "SSID" },
			{ CONNECT_DECISIONS, "Automatically connect decision node instances" },
			{ ONLY_SAME_RESIDENT, "Only connect decision nodes that were generated from same resident decision nodes." },
		};
	}
}
