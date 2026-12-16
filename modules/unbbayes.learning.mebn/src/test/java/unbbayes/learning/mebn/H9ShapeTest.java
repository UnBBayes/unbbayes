package unbbayes.learning.mebn;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.json.JSONArray;
import org.junit.Test;

/** The shape rule of H9Test: 1/3/1 queries per case, a shortfall only when the case lists it as not drawn (amendment 4). */
public class H9ShapeTest {

	private static JSONArray list(String json) {
		return new JSONArray(json);
	}

	@Test
	public void aCompleteCaseNeedsNoList() {
		assertNull(H9Test.shapeProblem(new int[] { 1, 3, 1 }, null));
		assertNull(H9Test.shapeProblem(new int[] { 1, 3, 1 }, list("[]")));
	}

	@Test
	public void aShortfallListedExactlyByKindPasses() {
		assertNull(H9Test.shapeProblem(new int[] { 0, 3, 1 }, list("[{\"kind\":\"all_causes\",\"missing\":1}]")));
		assertNull(H9Test.shapeProblem(new int[] { 1, 1, 1 }, list("[{\"kind\":\"hidden_cause\",\"missing\":2}]")));
		assertNull(H9Test.shapeProblem(new int[] { 0, 2, 1 },
				list("[{\"kind\":\"all_causes\",\"missing\":1},{\"kind\":\"hidden_cause\",\"missing\":1}]")));
	}

	@Test
	public void anUnlistedShortfallFails() {
		assertNotNull(H9Test.shapeProblem(new int[] { 0, 3, 1 }, null));
		assertNotNull(H9Test.shapeProblem(new int[] { 0, 3, 1 }, list("[]")));
		assertNotNull(H9Test.shapeProblem(new int[] { 1, 2, 1 }, list("[{\"kind\":\"all_causes\",\"missing\":1}]")));
	}

	@Test
	public void aListThatDoesNotMatchTheShortfallFails() {
		// more listed than missing, a kind that is not short, an unknown kind, and a full case that lists something
		assertNotNull(H9Test.shapeProblem(new int[] { 0, 3, 1 }, list("[{\"kind\":\"all_causes\",\"missing\":2}]")));
		assertNotNull(H9Test.shapeProblem(new int[] { 1, 3, 1 }, list("[{\"kind\":\"descendant\",\"missing\":1}]")));
		assertNotNull(H9Test.shapeProblem(new int[] { 0, 3, 1 }, list("[{\"kind\":\"nonsense\",\"missing\":1}]")));
		assertNotNull(H9Test.shapeProblem(new int[] { 2, 3, 1 }, null));
	}
}
