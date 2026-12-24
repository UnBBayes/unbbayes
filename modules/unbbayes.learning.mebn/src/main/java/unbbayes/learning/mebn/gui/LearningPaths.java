package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The two {@link LearningPath}s of the MEBN Learning window (#3017). */
public final class LearningPaths {

	/** Learn from your own data: six steps, with no original to compare with. */
	public static final LearningPath OWN_DATA = new Path("own", 2, 3, Arrays.asList("data", "columns", "learn", "quality", "review", "ask"),
			Arrays.asList("import", "learn", "export", "test"));

	/** Check the learner: draw data from an MTheory, learn it back and compare. */
	public static final LearningPath CHECK = new Path("check", 1, 4, Arrays.asList("setup", "learn", "review", "ask", "compare"),
			Arrays.asList("check", "copy", "sample", "import", "learn", "export", "record", "compare"));

	private LearningPaths() {
	}

	/** @return the path with this {@link LearningPath#getId() name}, or null */
	public static LearningPath byId(String id) {
		return OWN_DATA.getId().equals(id) ? OWN_DATA : CHECK.getId().equals(id) ? CHECK : null;
	}

	private static final class Path implements LearningPath {
		private final String id;
		private final List<Step> steps;
		private final int learn;
		private final int result;
		private final List<String> programSteps;

		Path(String id, int learn, int result, List<String> names, List<String> programSteps) {
			this.id = id;
			this.learn = learn;
			this.result = result;
			this.programSteps = Collections.unmodifiableList(programSteps);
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
	}
}
