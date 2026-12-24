package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import unbbayes.learning.CancelFlag;
import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.api.LearningProgress.Part;
import unbbayes.learning.api.LearningResult.NoShares;
import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;

/**
 * One run of a request. It is used once.
 * <p>
 * First it finds the arcs, from all the rows. Then it learns again from each of {@link LearningRequest#getResamples()}
 * resamples of the rows, 200 by default, and counts how often two variables are connected. That takes about as long as
 * finding the arcs that many times: on large data, use fewer, or {@code resamples(0)} for the arcs alone.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningRun {

	private final LearningRequest request;
	private final CancelFlag cancel = new CancelFlag();
	private final CancelFlag stop = new CancelFlag();
	private final AtomicBoolean used = new AtomicBoolean();
	private volatile LearningListener listener;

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

	/** @param listener who hears how far the run is, set before {@link #learn()}; null for nobody */
	public void setListener(LearningListener listener) {
		this.listener = listener;
	}

	/**
	 * Learns, on the thread that calls it, and returns when it is done. The same request always gives the same result,
	 * unless {@link #stopAndKeep()} ends it earlier.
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
		tell(Part.DATA, 0, 0);
		List<LearningProblem> stopping = new ArrayList<LearningProblem>();
		for (LearningProblem problem : request.check()) {
			if (problem.stopsRun()) {
				stopping.add(problem);
			}
		}
		if (!stopping.isEmpty()) {
			throw new LearningRefusedException(stopping);
		}
		StructureSearch search = new StructureSearch(request, cancel, stop);
		if (request.getMethod().isAveraged()) {
			ArcStrengths strengths = search.resample(progress(Part.ARCS));
			return new LearningResult(this, search.average(strengths), strengths);
		}
		tell(Part.ARCS, 0, 0);
		List<LearnedArc> arcs = search.findArcs();
		budget.checkCancelled(); // PC-stable and B don't look at it while they work
		if (request.getResamples() == 0) {
			return new LearningResult(this, arcs, NoShares.NOT_ASKED_FOR, 0, null);
		}
		if (request.hasGaps()) {
			return new LearningResult(this, arcs, NoShares.GAPS, 0, null);
		}
		if (stop.isCancelled()) {
			return new LearningResult(this, arcs, NoShares.STOPPED, 0, null);
		}
		if (listener != null) {
			listener.arcsFound(new LearningResult(this, arcs, NoShares.NOT_READY, 0, null));
		}
		Progress progress = progress(Part.SHARES);
		try {
			return new LearningResult(this, arcs, search.resample(progress));
		} catch (BootstrapArcStrength.AllFailedException e) {
			return new LearningResult(this, arcs, NoShares.ALL_FAILED, e.getFailed(), e.getFirstFailure());
		} catch (LearningCancelledException e) {
			budget.checkCancelled();
			if (progress.failure == e || !stop.isCancelled()) {
				throw e; // it came from the listener
			}
			return new LearningResult(this, arcs, NoShares.STOPPED, 0, null);
		}
	}

	private void tell(Part part, int done, int resamples) {
		if (listener != null) {
			listener.progress(new LearningProgress(part, done, resamples));
		}
	}

	private Progress progress(Part part) {
		tell(part, 0, request.getResamples());
		return new Progress(part);
	}

	/** Hands the resamples to the listener, and remembers the listener's own exception. */
	private final class Progress implements BootstrapArcStrength.Progress {
		private final Part part;
		private RuntimeException failure;

		Progress(Part part) {
			this.part = part;
		}

		@Override
		public void resampleDone(int done, int total) {
			try {
				tell(part, done, total);
			} catch (RuntimeException e) {
				failure = e;
				throw e;
			}
		}
	}

	/**
	 * Ends the resamples and makes {@link #learn()} return what is there. The resample in progress is dropped, and the
	 * others count, so the result is that of a run with fewer resamples. Any thread can call it, also before
	 * {@code learn()}; after the end it does nothing.
	 * <ul>
	 * <li>The search for the arcs in all the rows is never cut short. Before the first resample is done, the result has
	 * the arcs without shares.</li>
	 * <li>An averaged method always finishes its first resample, because its arcs come from the resamples.</li>
	 * <li>PC-stable and B notice it only when the search in progress is over.</li>
	 * </ul>
	 */
	public void stopAndKeep() {
		stop.cancel();
	}

	/**
	 * Makes {@link #learn()} throw a {@link LearningCancelledException}, also after {@link #stopAndKeep()}. Any thread can
	 * call it, also before {@code learn()}; after the end it does nothing. PC-stable and B notice it only when the search in
	 * progress is over.
	 */
	public void cancel() {
		cancel.cancel();
		stop.cancel(); // the search of a resample looks only at this one
	}
}
