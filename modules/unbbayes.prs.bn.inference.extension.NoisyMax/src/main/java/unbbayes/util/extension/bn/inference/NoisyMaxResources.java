package unbbayes.util.extension.bn.inference;

import java.util.ListResourceBundle;

/**
 * English texts of the Noisy-MAX plug-in (issue #554). The Portuguese ones are in {@link NoisyMaxResources_pt}.
 * Names starting with "plugin." are the keys used by plugin.xml.
 */
public class NoisyMaxResources extends ListResourceBundle {

	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{ "plugin.simpleICI.name", "Noisy Min/Max/XOR/Add" },
		{ "plugin.simpleICI.description", "Panel for simple noisy-min/max/xor/sum distribution" },
		{ "plugin.average.name", "Noisy Average" },
		{ "plugin.average.description", "Panel for noisy-average (weighted average) distribution" },
		{ "plugin.orPlusMinus.name", "Noisy OR+/OR-" },
		{ "plugin.orPlusMinus.description", "Panel for Noisy OR+/OR- (noisy OR with support for negative influence) distribution" },
		{ "iciRequirement", "This version requires at least 2 parents and 2 states for ICI distribution." },
		{ "iciPanelBorder", "Select a distribution and provide its parameters. Pressing \"Confirm\" will overwrite the original conditional probability table." },
		{ "iciPanelToolTip", "Parents' null states are assumed to be their 1st states, and node's last state will be automatically set to 1-previous values." },
		{ "distributionLabel", "Distribution: " },
		{ "distributionToolTip", "Choose distribution type" },
		{ "distribution.NOISY_MAX", "Noisy-MAX" },
		{ "distribution.NOISY_MIN", "Noisy-MIN" },
		{ "distribution.NOISY_XOR", "Noisy-XOR" },
		{ "distribution.NOISY_ADD", "Noisy-ADD" },
		{ "cellKeeps", "The value stays" },
		{ "weightLabel", "Weight of nodes with positive influence: " },
		{ "weightToolTip", "The weight of nodes with positive influence compared to those with negative influence." },
		{ "negativeInfluenceButton", "Specify nodes with negative influence " },
		{ "negativeInfluenceToolTip", "Open a form to select the parents with negative influence." },
		{ "iciJunctionTreeName", "Junction Tree with ICI" },
		{ "iciJunctionTreeDescription", "Junction tree algorithm optimized for ICI nodes." },
		{ "errorMarginLabel", "Largest difference from Noisy-MAX (\u03b5): " },
		{ "errorMarginToolTip", "<html>A table counts as Noisy-MAX if no number in it differs from Noisy-MAX by more than this.<br>"
			+ "With a larger value, more tables count, but the probabilities can then be wrong, above all for rare events.</html>" },
	};
}
