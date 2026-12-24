package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/** The two {@link LearningPath}s of the MEBN Learning window (#3017). */
public final class LearningPaths {

	/** Learn from your own data: six steps, with no original to compare with. */
	public static final LearningPath OWN_DATA = new Path("own", 2, 3, Arrays.asList("data", "columns", "learn", "quality", "review", "ask"),
			phase("read", "check", "estimate", "import"), phase("test", "test"), phase("learn", "learn"), phase("write", "export"), phase("halves", "halves", "report")) {
		@Override
		public RunRequest request(JSONObject inputs, File dir) {
			return OwnDataRequest.fromJson(inputs, dir);
		}
	};

	/** Check the learner: draw data from an MTheory, learn it back and compare. */
	public static final LearningPath CHECK = new Path("check", 1, 4, Arrays.asList("setup", "learn", "review", "ask", "compare"),
			phase("draw", "check", "copy", "sample", "import"), phase("learn", "learn"), phase("write", "export", "record"), phase("compare", "compare")) {
		@Override
		public RunRequest request(JSONObject inputs, File dir) {
			return E2eRequest.fromJson(inputs, dir);
		}
	};

	private LearningPaths() {
	}

	private static LearningPath.Phase phase(String id, String... programSteps) {
		return new LearningPath.Phase(id, Arrays.asList(programSteps));
	}

	/** @return the path with this {@link LearningPath#getId() name}, or null */
	public static LearningPath byId(String id) {
		return OWN_DATA.getId().equals(id) ? OWN_DATA : CHECK.getId().equals(id) ? CHECK : null;
	}

	private abstract static class Path implements LearningPath {
		private final String id;
		private final List<Step> steps;
		private final int learn;
		private final int result;
		private final List<Phase> phases;
		private final List<String> programSteps;

		Path(String id, int learn, int result, List<String> names, Phase... phases) {
			this.id = id;
			this.learn = learn;
			this.result = result;
			this.phases = Collections.unmodifiableList(Arrays.asList(phases));
			List<String> inOrder = new ArrayList<String>();
			for (Phase phase : phases) {
				inOrder.addAll(phase.getProgramSteps());
			}
			programSteps = Collections.unmodifiableList(inOrder);
			List<Step> all = new ArrayList<Step>();
			for (String name : names) {
				all.add(new Step(id + "." + name));
			}
			steps = Collections.unmodifiableList(all);
		}

		@Override
		public String getId() {
			return id;
		}

		@Override
		public List<Step> steps() {
			return steps;
		}

		@Override
		public Step learnStep() {
			return steps.get(learn);
		}

		@Override
		public Step resultStep() {
			return steps.get(result);
		}

		@Override
		public List<String> programSteps() {
			return programSteps;
		}

		@Override
		public List<Phase> phases() {
			return phases;
		}
	}
}
