package unbbayes.gui.plugins;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import unbbayes.util.extension.install.PluginEntry;

/**
 * The order of the plug-ins inside a theme: as in the approved pictures, where the one that the others build on comes first. One that
 * isn't in the pictures comes after them, by its name.
 */
final class PluginOrder implements Comparator<PluginEntry> {

	private static final List<String> DRAWN = Arrays.asList(
			"unbbayes.learning", "unbbayes.learning.incrementalLearning", "unbbayes.learning.mebn", "unbbayes.datamining",
			"unbbayes.prs.mebn", "unbbayes.prs.mebn.ontology.prowl2.textmode", "unbbayes.prs.oobn", "unbbayes.prs.msbn",
			"unbbayes.oobn.resources.ja", "unbbayes.prs.medg", "unbbayes.prs.mln", "unbbayes.prs.prm", "unbbayes.prs.prm2",
			"unbbayes.gui.mebn.prowl2rl", "unbbayes.prs.sbn.plugin",
			"unbbayes.simulation.sampling.GibbsSampling", "unbbayes.simulation.likelihoodweighting.inference",
			"unbbayes.simulation.montecarlo.sampling", "unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm",
			"unbbayes.prs.bn.inference.extension.NoisyMax", "unbbayes.prs.bn.incrementalJT", "unbbayes.prs.mebn.simulation.sampling.GibbsSampling",
			"unbbayes.prs.mebn.ssbn.noisymax",
			"unbbayes.metaphor", "unbbayes.gui.mebn.ontology.protege", "unbbayes.model.umpst", "unbbayes.metaphor.afin");

	private final Locale language;
	private final Collator byName;

	PluginOrder(Locale language) {
		this.language = language;
		this.byName = Collator.getInstance(language);
	}

	private static int place(PluginEntry entry) {
		int place = DRAWN.indexOf(entry.getId());
		return place < 0 ? DRAWN.size() : place;
	}

	@Override
	public int compare(PluginEntry a, PluginEntry b) {
		int places = Integer.compare(place(a), place(b));
		return places != 0 ? places : byName.compare(a.getName(language), b.getName(language));
	}
}
