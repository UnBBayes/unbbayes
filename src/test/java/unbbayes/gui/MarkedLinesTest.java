package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What the question before saving says that a file gets instead of lines that need correcting (issue #4031). */
public class MarkedLinesTest {

	private static final List<String> TYPES = Arrays.asList("press", "lathe");
	private static final List<String> AGES = Arrays.asList("new", "old");
	private static final Parent TYPE = Parent.withStates("Type", null, TYPES);
	private static final Parent AGE = Parent.withStates("Age", null, AGES);
	private static final NumericType SCALE = NumericType.real(0, 100);

	private static CaseLines load(String text) {
		java.util.Map<String, List<String>> states = new java.util.LinkedHashMap<String, List<String>>();
		states.put("Type", TYPES);
		states.put("Age", AGES);
		return CaseLines.from(NumericPart.numeric(SCALE, NumericParser.numeric(text, SCALE,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), states)), Collections.<Double>emptyList(), 8),
				Arrays.asList(TYPE, AGE), Locale.ENGLISH);
	}

	private static String saved(CaseLines typed, CaseLines used, boolean gone) {
		Node node = new ProbabilisticNode();
		node.setName("Load");
		return new MarkedLines(node, typed, used, gone).getWhatIsSaved();
	}

	/** @return what is said after Age went away */
	private static String withoutAge(String text) {
		CaseLines lines = load(text).withParents(Collections.singletonList(TYPE));
		return saved(lines, lines.withoutWhatIsGone(), true);
	}

	@Test
	public void linesThatAreLeft() {
		assertEquals("Load: without 2 of its 4 lines", withoutAge("case { Type = press and Age = old -> truncate(normal(80, 5), 0, 100); "
				+ "Type = press -> truncate(normal(60, 5), 0, 100); Age = new -> truncate(normal(40, 5), 0, 100); "
				+ "else -> truncate(normal(20, 5), 0, 100) }"));
	}

	@Test
	public void nothingOfTheUsersIsLeft() {
		CaseLines lines = load("truncate(normal(40, 5), 0, 100)").with(Field.FIRST, "Age * 2");
		CaseLines used = CaseLines.starting(Locale.ENGLISH);
		assertEquals("Load: starting numbers, not yours", saved(lines, used, true));
	}

	@Test
	public void aWrongNumber() {
		CaseLines used = load("truncate(normal(40, 5), 0, 100)");
		assertEquals("Load: the last numbers that were right", saved(used.with(Field.SECOND, "-5"), used, false));
	}

	/** A removed state had a chance: the network gives it to the last one, which nobody typed. */
	@Test
	public void theMissingChance() {
		List<String> states = Arrays.asList("on", "off", "siren");
		CaseLines lines = CaseLines.ofStates(states, new double[] { 0.2, 0.3, 0.5 }, Collections.<Parent>emptyList(), Locale.ENGLISH);
		List<String> two = states.subList(0, 2);
		CaseLines typed = lines.withOwnStates(two, false);
		assertEquals("Load: the missing chance goes to its last state, off", saved(typed, lines.withOwnStates(two, true), false));
		assertEquals("Load: the last numbers that were right",
				saved(typed.withChance(0, 1, "x"), lines.withOwnStates(two, true), false));
	}

	@Test
	public void theSameMarks() {
		Node node = new ProbabilisticNode();
		CaseLines used = load("truncate(normal(40, 5), 0, 100)");
		CaseLines typed = used.with(Field.SECOND, "-5");
		MarkedLines marked = new MarkedLines(node, typed, used, false);
		assertTrue(marked.isSameAs(new MarkedLines(node, used.with(Field.SECOND, "-5"), used, false)));
		assertFalse(marked.isSameAs(new MarkedLines(node, used.with(Field.SECOND, "-6"), used, false)));
		assertFalse(marked.isSameAs(new MarkedLines(new ProbabilisticNode(), typed, used, false)));
	}
}
