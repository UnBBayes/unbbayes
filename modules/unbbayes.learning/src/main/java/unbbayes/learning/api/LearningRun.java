package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import unbbayes.learning.CancelFlag;
import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;

/**
 * One run of a request. It is used once.
 * <p>
 * So far it finds the arcs. How sure each arc is comes with #3131, so {@link LearningRequest#getResamples()} has an effect
 * only for the averaged methods.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningRun {

	private final LearningRequest request;
	private final CancelFlag cancel = new CancelFlag();
	private final AtomicBoolean used = new AtomicBoolean();

	/** @param request what to learn */
	public LearningRun(LearningRequest request) {
		if (request == null) {
			throw new IllegalArgumentException("There is no request");
		}
		this.request = request;
	}

	/** @return what it learns */
	public LearningRequest getRequest() {
		return request;
	}

	/**
	 * Learns, on the thread that calls it, and returns when it is done. The same request always gives the same result.
	 *
	 * @throws LearningRefusedException   if the request has a problem that stops the run
	 * @throws LearningCancelledException if {@link #cancel()} was called, or the thread was interrupted
	 * @throws IllegalStateException      if it was called before, or an averaged method failed on every resample
	 */
	public LearningResult learn() {
		if (!used.compareAndSet(false, true)) {
			throw new IllegalStateException("A run is used once; make a new one for the same request");
		}
		LearningBudget budget = LearningBudget.unlimited().withCancelFlag(cancel);
		budget.checkCancelled();
		List<LearningProblem> stopping = new ArrayList<LearningProblem>();
		for (LearningProblem problem : request.check()) {
			if (problem.stopsRun()) {
				stopping.add(problem);
			}
		}
		if (!stopping.isEmpty()) {
			throw new LearningRefusedException(stopping);
		}
		List<LearnedArc> arcs = new StructureSearch(request, cancel, budget).findArcs();
		budget.checkCancelled(); // PC-stable and B don't look at it while they work
		return new LearningResult(request, arcs);
	}

	/**
	 * Makes {@link #learn()} throw a {@link LearningCancelledException}. Any thread can call it, also before
	 * {@code learn()}; after the end it does nothing. PC-stable and B notice it only when their search is over.
	 */
	public void cancel() {
		cancel.cancel();
	}
}
