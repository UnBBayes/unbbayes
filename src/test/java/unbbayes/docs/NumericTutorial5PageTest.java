package unbbayes.docs;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;

/** Checks the two tables of the numbers tutorial for the new window, in both languages (#5136). */
@RunWith(Parameterized.class)
public class NumericTutorial5PageTest {

	/** @return each page with its names for the nodes and states, and the headings that find its tables */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/numeric-nodes-5.md", Locale.US, "Faulty", "yes", "no", "Load", "Nothing observed",
				"Temperature is 88 \u00b0C" },
			{ "docs/pt/nos-numericos-5.md", new Locale("pt", "BR"), "Defeito", "sim", "n\u00e3o", "Carga",
				"Nada observado", "A temperatura \u00e9 88 \u00b0C" },
		});
	}

	private final String path, faulty, yes, no, load, first, second;
	private final Locale locale;

	public NumericTutorial5PageTest(String path, Locale locale, String faulty, String yes, String no, String load,
			String first, String second) {
		this.path = path;
		this.locale = locale;
		this.faulty = faulty;
		this.yes = yes;
		this.no = no;
		this.load = load;
		this.first = first;
		this.second = second;
	}

	/** The network, built from the page's own text, answers what the page says, to one decimal as the window shows. */
	@Test
	public void theTablesAreWhatUnBBayesGives() throws Exception {
		TutorialPage page = TutorialPage.read(path);
		assertEquals(getClass().getName(), page.testClassName());
		NumericTutorialPageTest machine = new NumericTutorialPageTest();
		machine.machine(page, faulty, yes, no, load);
		Map<ProbabilisticNode, NumericFinding> observed = new HashMap<ProbabilisticNode, NumericFinding>();
		NumericEvidence before = machine.ask(false, observed);
		NumericEvidence on = machine.ask(true, observed);
		assertRows(page, first,
				Arrays.asList(chance(before, machine.faulty), chance(on, machine.faulty)),
				Arrays.asList(average(before, machine.load, " kW"), average(on, machine.load, " kW")),
				Arrays.asList(average(before, machine.temperature, " \u00b0C"), average(on, machine.temperature, " \u00b0C")),
				Arrays.asList(chance(before, machine.alarm), chance(on, machine.alarm)));
		observed.put(machine.temperature, NumericFinding.value(88));
		NumericEvidence hot = machine.ask(false, observed);
		observed.put(machine.load, NumericFinding.value(60));
		NumericEvidence both = machine.ask(false, observed);
		assertRows(page, second,
				Arrays.asList(chance(hot, machine.faulty), chance(both, machine.faulty)),
				Arrays.asList(average(hot, machine.load, " kW"), "60 kW"));
	}

	@SafeVarargs
	private final void assertRows(TutorialPage page, String column, List<String>... expected) {
		List<List<String>> found = new ArrayList<List<String>>();
		for (List<String> row : page.tableWithColumn(column).rows()) {
			found.add(row.subList(1, row.size()));
		}
		assertEquals(path, Arrays.asList(expected), found);
	}

	private String chance(NumericEvidence question, ProbabilisticNode node) {
		String percent = String.format(locale, "%.1f", 100 * question.beliefs(node)[0]).replaceFirst("[.,]0$", "");
		return NumericTutorialPageTest.close(question, node) + percent + " %";
	}

	private String average(NumericEvidence question, ProbabilisticNode node, String unit) {
		return NumericTutorialPageTest.close(question, node)
				+ String.format(locale, "%.1f", question.summary(node).average()) + unit;
	}
}
