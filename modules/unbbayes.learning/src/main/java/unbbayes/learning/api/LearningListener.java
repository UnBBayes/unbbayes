package unbbayes.learning.api;

/**
 * Hears how far a run is. It is called on the thread of {@link LearningRun#learn()}, one call at a time, so a window hands
 * what it gets to its own thread. An exception that it throws ends the run and comes out of {@code learn()}.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public interface LearningListener {

	/** @param progress the part that runs now, and how many resamples are done */
	void progress(LearningProgress progress);

	/**
	 * The arcs are known, and the resamples that say how sure they are come next. An averaged method doesn't call this,
	 * because its arcs come from the resamples.
	 *
	 * @param result everything but the shares, which are {@link LearningResult.NoShares#NOT_READY}. When {@code learn()}
	 *               returns, give its result to {@link ReviewModel#useShares(LearningResult)}
	 */
	default void arcsFound(LearningResult result) {
	}
}
