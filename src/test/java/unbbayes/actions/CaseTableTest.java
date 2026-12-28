package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.actions.CaseLines.Condition;
import unbbayes.actions.CaseLines.Field;
import unbbayes.actions.CaseLines.Parent;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.prs.bn.numeric.NumericType;

/** The lines as a table of cases, and back (issue #2804): a change in the table changes these cases and no others. */
public class CaseTableTest {

	private static final Parent TYPE = Parent.withStates("Type", null, Arrays.asList("press", "drill", "saw", "lathe"));
	private static final Parent AGE = Parent.withStates("Age", null, Arrays.asList("new", "used", "old"));
	private static final Parent LOAD = Parent.number("Load", null, NumericType.real(0, 100).withUnit("kW"));

	/** Four lines for the 12 cases of the design page. */
	private static CaseLines workshop() {
		return CaseLines.starting(Locale.ENGLISH).withParents(Arrays.asList(TYPE, AGE, LOAD)).withNewLine().withNewLine().withNewLine()
				.withWhen(0, Arrays.asList(is("Type", "press"), is("Age", "old"))).with(0, Field.FIRST, "90").with(0, Field.SECOND, "10")
				.withWhen(1, Arrays.asList(is("Type", "press"))).with(1, Field.FIRST, "50 + 0.5 * Load").with(1, Field.SECOND, "8")
				.withWhen(2, Arrays.asList(is("Age", "old"))).with(2, Field.FIRST, "45 + 0.5 * Load").with(2, Field.SECOND, "8")
				.with(3, Field.FIRST, "40 + 0.5 * Load").with(3, Field.SECOND, "5");
	}

	private static Condition is(String parent, String state) {
		return Condition.state(parent, Relation.IS, state);
	}

	private static String cell(CaseTable table, int which) {
		CaseLines lines = table.getLines();
		int line = table.getLine(which);
		return lines.getShape(line) + " " + lines.getText(line, Field.FIRST) + " " + lines.getText(line, Field.SECOND);
	}

	private static List<String> cells(CaseLines lines) {
		CaseTable table = CaseTable.of(lines);
		List<String> cells = new ArrayList<String>();
		for (int i = 0; i < table.getCaseCount(); i++) {
			cells.add(cell(table, i));
		}
		return cells;
	}

	@Test
	public void eachCaseHasItsLine() {
		CaseTable table = CaseTable.of(workshop());
		assertEquals(12, table.getCaseCount());
		assertEquals("[Type, Age]", Arrays.asList(table.getParents().get(0).getName(), table.getParents().get(1).getName()).toString());
		StringBuilder seen = new StringBuilder();
		for (int i = 0; i < 12; i++) {
			seen.append(table.getState(i, 0)).append(' ').append(table.getState(i, 1)).append(' ').append(table.getLine(i)).append("; ");
		}
		assertEquals("press new 1; press used 1; press old 0; drill new 3; drill used 3; drill old 2; "
				+ "saw new 3; saw used 3; saw old 2; lathe new 3; lathe used 3; lathe old 2; ", seen.toString());
	}

	@Test
	public void aChangeOfOneCaseIsALineAndGoesWithIt() {
		CaseLines lines = workshop();
		assertSame("nothing changed", lines, CaseTable.of(lines).with(Arrays.asList(3), Field.SECOND, " 5 "));
		CaseLines one = CaseTable.of(lines).with(Arrays.asList(3), Field.SECOND, "6");
		assertEquals(5, one.getLineCount());
		assertEquals("[Type IS drill, Age IS new]", said(one, 0));
		CaseLines two = CaseTable.of(one).with(Arrays.asList(4), Field.SECOND, "6");
		assertEquals("one line for both", 5, two.getLineCount());
		assertEquals("[Type IS drill, Age IS_NOT old]", said(two, 0));
		CaseLines back = CaseTable.of(two).with(Arrays.asList(3, 4), Field.SECOND, "5");
		assertEquals("as before", lines, back);
	}

	/** All cases of a line change, so the line itself does. */
	@Test
	public void aLineChangesWithAllItsCases() {
		CaseLines changed = CaseTable.of(workshop()).with(Arrays.asList(5, 8, 11), Field.FIRST, "60");
		assertEquals(workshop().with(2, Field.FIRST, "60"), changed);
		CaseLines wrong = CaseTable.of(workshop()).with(Arrays.asList(2), Field.FIRST, "x");
		assertEquals("a mistake stays where it was typed", 1, wrong.getMistakes().size());
		assertEquals(0, wrong.getMistakes().get(0).getLine());
	}

	private static String said(CaseLines lines, int line) {
		List<String> when = new ArrayList<String>();
		lines.getWhen(line).forEach(each -> when.add(each.getParent() + " " + each.getRelation() + " " + each.getState()));
		return when.toString();
	}

	@Test
	public void theShapeHasItsNumbers() {
		CaseLines uniform = CaseTable.of(workshop()).withShape(Arrays.asList(2, 5), Shape.UNIFORM);
		assertEquals("UNIFORM 0 100", cells(uniform).get(2));
		assertEquals("UNIFORM 0 100", cells(uniform).get(5));
		Map<Integer, Map<Field, String>> pasted = new HashMap<Integer, Map<Field, String>>();
		pasted.put(2, Collections.singletonMap(Field.FIRST, "10"));
		pasted.put(3, Collections.singletonMap(Field.SECOND, "7"));
		List<String> cells = cells(CaseTable.of(workshop()).with(pasted, Collections.singletonMap(2, Shape.UNIFORM)));
		assertEquals("UNIFORM 10 100", cells.get(2));
		assertEquals("NORMAL 40 + 0.5 * Load 7", cells.get(3));
	}

	@Test
	public void whenThereIsNoTable() {
		CaseLines start = CaseLines.starting(Locale.ENGLISH);
		assertEquals(CaseTable.Obstacle.ONE_CASE, CaseTable.obstacle(start.withParents(Arrays.asList(LOAD))));
		CaseLines onNumber = workshop().withWhen(1, Arrays.asList(Condition.number("Load", Relation.BELOW, "", "50")));
		assertEquals(CaseTable.Obstacle.CONDITION_ON_NUMBER, CaseTable.obstacle(onNumber));
		assertNull(CaseTable.of(onNumber));
		assertEquals(CaseTable.Obstacle.NO_LINES, CaseTable.obstacle(workshop().withParents(Arrays.asList(AGE, LOAD))));
		CaseLines or = workshop().asText().with(Field.TEXT, "case { Type = press or Age = old -> normal(50, 5); else -> normal(40, 5) }");
		assertEquals(CaseTable.Obstacle.NO_LINES, CaseTable.obstacle(or));
		assertNull("a text that lines can show has one", CaseTable.obstacle(workshop().asText()));
		List<Parent> many = new ArrayList<Parent>();
		for (int i = 0; i < 15; i++) {
			many.add(Parent.withStates("N" + i, null, Arrays.asList("a", "b")));
		}
		assertEquals(CaseTable.Obstacle.TOO_MANY, CaseTable.obstacle(start.withParents(many)));
	}

	/** Random lines and changes, against a plain list of cells. The lines must say the same as the list after each change. */
	@Test
	public void changesReachTheseCasesAndNoOthers() {
		String[] numbers = { "10", "20", "30", "Load" };
		for (int seed = 0; seed < 400; seed++) {
			Random random = new Random(seed);
			List<Parent> parents = new ArrayList<Parent>(Arrays.asList(LOAD));
			for (int i = 0; i <= random.nextInt(4); i++) {
				parents.add(random.nextInt(parents.size() + 1), Parent.withStates("P" + i, null,
						Arrays.asList("a", "b", "c", "d").subList(0, 1 + random.nextInt(4))));
			}
			CaseLines lines = CaseLines.starting(Locale.ENGLISH).withParents(parents);
			if (lines.getCaseCount() < 2) {
				continue;
			}
			for (int i = random.nextInt(5); i > 0; i--) {
				List<Condition> when = new ArrayList<Condition>();
				for (Parent each : parents) {
					if (!each.isNumber() && random.nextBoolean()) {
						when.add(Condition.state(each.getName(), random.nextBoolean() ? Relation.IS : Relation.IS_NOT,
								each.getStates().get(random.nextInt(each.getStates().size()))));
					}
				}
				lines = when.isEmpty() ? lines : lines.withNewLine().withWhen(lines.getLineCount() - 1, when)
						.with(lines.getLineCount() - 1, Field.FIRST, numbers[random.nextInt(4)]);
			}
			CaseLines first = lines;
			List<String> cells = cells(lines);
			for (int step = 0; step < 6; step++) {
				Field field = random.nextBoolean() ? Field.FIRST : Field.SECOND;
				String text = numbers[random.nextInt(4)];
				List<Integer> some = new ArrayList<Integer>();
				int from = random.nextInt(cells.size());
				for (int i = from; i < Math.min(cells.size(), from + 1 + random.nextInt(5)); i++) {
					some.add(i);
					String[] now = cells.get(i).split(" ");
					now[field == Field.FIRST ? 1 : 2] = text;
					cells.set(i, String.join(" ", now));
				}
				CaseLines before = lines;
				lines = CaseTable.of(lines).with(some, field, text);
				assertEquals("seed " + seed + " step " + step, cells, cells(lines));
				assertTrue("at most one line for each changed case", lines.getLineCount() <= before.getLineCount() + some.size());
			}
			Map<Integer, Map<Field, String>> back = new HashMap<Integer, Map<Field, String>>();
			List<String> atFirst = cells(first);
			for (int i = 0; i < atFirst.size(); i++) {
				Map<Field, String> cell = new HashMap<Field, String>();
				cell.put(Field.FIRST, atFirst.get(i).split(" ")[1]);
				cell.put(Field.SECOND, atFirst.get(i).split(" ")[2]);
				back.put(i, cell);
			}
			assertEquals("seed " + seed, atFirst, cells(CaseTable.of(lines).with(back, Collections.<Integer, Shape>emptyMap())));

			Map<Integer, Shape> shapes = new HashMap<Integer, Shape>(); // a paste with shapes and numbers
			Map<Integer, Map<Field, String>> pasted = new HashMap<Integer, Map<Field, String>>();
			List<String> then = cells(lines);
			for (int i = 0; i < then.size(); i += 1 + random.nextInt(3)) {
				Shape shape = Shape.values()[random.nextInt(2)];
				Map<Field, String> cell = new HashMap<Field, String>();
				cell.put(Field.FIRST, numbers[random.nextInt(3)]);
				cell.put(Field.SECOND, "40");
				shapes.put(i, shape);
				pasted.put(i, cell);
				then.set(i, shape + " " + cell.get(Field.FIRST) + " 40");
			}
			CaseLines after = CaseTable.of(lines).with(pasted, shapes);
			assertEquals("seed " + seed, then, cells(after));
			List<String> old = cells(lines);
			long changed = shapes.keySet().stream().filter(each -> !old.get(each).equals(then.get(each))).count();
			assertTrue("seed " + seed + ": at most one line for each changed case", after.getLineCount() <= lines.getLineCount() + changed);
		}
	}

	/** A pasted table can have another number in every case. */
	@Test(timeout = 20000)
	public void manyCasesAtOnce() {
		List<Parent> parents = new ArrayList<Parent>();
		for (int i = 0; i < 6; i++) {
			parents.add(Parent.withStates("P" + i, null, Arrays.asList("a", "b", "c", "d")));
		}
		CaseLines lines = CaseLines.starting(Locale.ENGLISH).withParents(parents);
		Map<Integer, Map<Field, String>> all = new HashMap<Integer, Map<Field, String>>();
		for (int i = 0; i < 4096; i++) {
			all.put(i, Collections.singletonMap(Field.FIRST, String.valueOf(i % 1000)));
		}
		List<String> cells = cells(CaseTable.of(lines).with(all, Collections.<Integer, Shape>emptyMap()));
		assertEquals("NORMAL 95 20", cells.get(4095));
	}
}
