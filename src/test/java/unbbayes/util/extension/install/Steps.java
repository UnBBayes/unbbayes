package unbbayes.util.extension.install;

import java.util.stream.IntStream;

/**
 * Which steps of an exchange the tests stop at (#4445). Each one is a start with files of its own, so doing all of them takes most of the
 * time of these tests. Every Build does the same few; the nightly Build, and <code>-Dunbbayes.test.full=true</code>, do all of them.
 */
final class Steps {

	/** If every step is done. */
	static final boolean ALL = "schedule".equals(System.getenv("GITHUB_EVENT_NAME")) || Boolean.getBoolean("unbbayes.test.full");

	/** Of the steps between the first and the last, every Build does each this many. */
	private static final int EVERY = 6;

	private Steps() {
	}

	/**
	 * @param last how many steps there are
	 * @param always steps that are done in every Build, such as the one where the new folder takes the place of the old one
	 * @return the steps to stop at, from 1, in order
	 */
	static int[] of(int last, int... always) {
		return IntStream.rangeClosed(1, last)
				.filter(step -> ALL || step == 1 || step == last || step % EVERY == 0 || IntStream.of(always).anyMatch(one -> one == step)).toArray();
	}
}
