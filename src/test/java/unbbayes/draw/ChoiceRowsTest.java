package unbbayes.draw;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.BestPlan;

/** The rows of the decisions of oil-wildcatter are those of the design page (#2993). */
public class ChoiceRowsTest {

	private static final ChoiceRows.Words WORDS = new ChoiceRows.Words("best choice", "equally good", "only choice left", "impossible", "{0} more");

	@Test
	public void theRowsAreThoseOfTheDesignPage() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/oil-wildcatter.net"));
		BestPlan plan = BestPlan.of(net);
		assertEquals(Arrays.asList("yes|best choice|22.5", "no|null|20.0"), rows(plan, net, "Test"));
		assertEquals(Arrays.asList("closed|yes|77.5", "open|yes|22.9", "diffuse|no|-10.0"), rows(plan, net, "Drill"));
		assertEquals(Arrays.asList(), rows(plan, net, "Seismic"));
	}

	private static List<String> rows(BestPlan plan, ProbabilisticNetwork net, String node) {
		List<String> all = new ArrayList<String>();
		for (ChoiceRows.Row row : ChoiceRows.of(plan.getEntry(net.getNode(node)), WORDS)) {
			all.add(row.getLabel() + "|" + row.getChoice() + "|" + String.format(Locale.ROOT, "%.1f", row.getValue()));
		}
		return all;
	}
}
