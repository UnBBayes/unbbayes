package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.StructureConstraints;

/** Required arcs that give a variable too large a table stop the run before it starts (#5019). */
public class LargeTableTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	/** 300 rows, and every other column must point to the first one. */
	private LearningRequest.Builder allPointToFirst(int columns, int states, LearningMethod method) throws Exception {
		File file = folder.newFile();
		Random random = new Random(1);
		try (PrintWriter out = new PrintWriter(file, "UTF-8")) {
			for (int row = -1; row < 300; row++) {
				StringBuilder line = new StringBuilder();
				for (int column = 0; column < columns; column++) {
					line.append(column == 0 ? "" : "\t");
					line.append(row < 0 ? "V" + column : "s" + (row < states ? row : random.nextInt(states)));
				}
				out.println(line);
			}
		}
		LearningData data = LearningData.read(file);
		StructureConstraints known = new StructureConstraints();
		for (int column = 1; column < columns; column++) {
			known.require("V" + column, "V0");
		}
		return LearningRequest.of(data).method(method).knowledge(known);
	}

	private static List<LearningProblem.Kind> kinds(LearningRequest.Builder request) {
		List<LearningProblem.Kind> kinds = new ArrayList<LearningProblem.Kind>();
		for (LearningProblem problem : request.build().check()) {
			kinds.add(problem.getKind());
		}
		return kinds;
	}

	@Test
	public void tooLargeIsRefused() throws Exception {
		int[][] cases = { { 26, 2 }, { 14, 4 }, { 40, 2 }, { 20, 4 }, { 14, 6 }, { 22, 2 } };
		for (int[] c : cases) {
			// 6 states and 13 parents: 13,060,694,016 combinations, which as an int is 175,792,128
			assertTrue(c[0] + " columns of " + c[1],
					kinds(allPointToFirst(c[0], c[1], LearningMethod.GES)).contains(LearningProblem.Kind.TABLE_TOO_LARGE));
		}
	}

	@Test
	public void theLargestAllowedTableIsLearned() throws Exception {
		LearningRequest.Builder request = allPointToFirst(20, 2, LearningMethod.GES);
		assertEquals(0, kinds(request).stream().filter(k -> k == LearningProblem.Kind.TABLE_TOO_LARGE).count());
		assertEquals(19, new LearningRun(request.build()).learn().getArcs().stream()
				.filter(arc -> "V0".equals(arc.getTo())).count());
	}
}
