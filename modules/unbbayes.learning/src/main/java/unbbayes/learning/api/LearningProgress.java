package unbbayes.learning.api;

/**
 * How far a run is.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningProgress {

	/** The parts of the work, in their order. */
	public enum Part {
		/** The data and the choices are checked. */
		DATA,
		/** The arcs are found. An averaged method finds them with its resamples. */
		ARCS,
		/** The resamples show how sure each arc is. */
		SHARES,
		/**
		 * The probability tables are worked out. A run never gets here: {@link LearningResult#createNetwork()} and
		 * {@link ReviewModel#createNetwork()} do it, and this is for a window that shows it as the last part.
		 */
		PROBABILITIES
	}

	private final Part part;
	private final int resamplesDone;
	private final int resamples;

	LearningProgress(Part part, int resamplesDone, int resamples) {
		this.part = part;
		this.resamplesDone = resamplesDone;
		this.resamples = resamples;
	}

	/** @return the part that runs now */
	public Part getPart() {
		return part;
	}

	/** @return how many resamples are done, also those whose search failed */
	public int getResamplesDone() {
		return resamplesDone;
	}

	/** @return how many resamples this part has; 0 if it has none */
	public int getResamples() {
		return resamples;
	}

	@Override
	public String toString() {
		return part + (resamples == 0 ? "" : ": " + resamplesDone + " of " + resamples);
	}
}
