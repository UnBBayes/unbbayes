package unbbayes.gui.mebn.editor;

import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import javax.swing.SwingUtilities;

import unbbayes.controller.mebn.ModelController;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.ssbn.FindingsCheck;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;

/**
 * One question while it is answered (#2880), on a thread of its own, so that the window stays usable. There is one at a time in the whole
 * program, because the engine is one: {@link #getCurrent()}. The engine's lock is taken and released on that thread, so it is free when the
 * engine ends, and not when the user stops waiting.
 * <p>
 * The engine reads the live model and knowledge base: nothing may change them until the run ends. Use it on the interface thread.
 */
final class QueryRun {

	/** What came of a question. */
	static final class Result {

		/** The network with the answer; null if there is none. */
		final SSBN answer;
		/** Why there is no answer; null if there is one, or if it was stopped. */
		final Throwable problem;
		/** Whether the evidence allows an answer. */
		final FindingsCheck.Outcome outcome;
		/** The user stopped the question, or no longer waits for it. */
		final boolean stopped;

		Result(SSBN answer, Throwable problem, FindingsCheck.Outcome outcome, boolean stopped) {
			this.answer = answer;
			this.problem = problem;
			this.outcome = outcome;
			this.stopped = stopped;
		}
	}

	/** The run whose engine hasn't ended; null for none. Only the interface thread uses it. */
	private static QueryRun current;

	private final String asker;
	private final ModelController commands;
	private final Query query;
	private final boolean cancellable;
	private final LongSupplier clock;
	private final long started;
	/** Told when the engine has ended; null once nobody wants to know. */
	private final Consumer<SSBN> prepare;
	private Consumer<Result> listener;
	private volatile boolean cancelled;
	private boolean abandoned;

	/**
	 * @param asker    the file or model that is asked, as the other windows name it
	 * @param prepare  gets an answer that the evidence allows, on the engine's thread: for what takes long to make of it
	 * @param listener is told on the interface thread when the engine has ended
	 * @param clock    the time in milliseconds
	 */
	QueryRun(String asker, ModelController commands, Query query, Consumer<SSBN> prepare, Consumer<Result> listener, LongSupplier clock) {
		this.prepare = prepare;
		this.asker = asker;
		this.commands = commands;
		this.query = query;
		this.listener = listener;
		this.clock = clock;
		cancellable = commands.isQueryCancellable();
		started = clock.getAsLong();
	}

	/** @return the run whose engine hasn't ended yet, in any window; null for none */
	static QueryRun getCurrent() {
		return current;
	}

	/** Starts the engine. @return false if another question is still being answered; then nothing happens */
	boolean start() {
		if (current != null) {
			return false;
		}
		current = this;
		Thread thread = new Thread(this::work, "MEBN question");
		thread.setDaemon(true); // UnBBayes can quit
		thread.start();
		return true;
	}

	private void work() {
		SSBN answer = null;
		Throwable problem = null;
		FindingsCheck.Outcome outcome = FindingsCheck.Outcome.ANSWERED;
		boolean stopped = false;
		try {
			answer = commands.query(Collections.singletonList(query), () -> cancelled);
			Network network = answer == null ? null : answer.getNetwork();
			if (network == null) {
				throw new IllegalStateException("The algorithm gave no network");
			}
			if (network instanceof ProbabilisticNetwork) {
				outcome = FindingsCheck.check(answer.getAlgorithm(), (ProbabilisticNetwork) network, null);
			}
			if (answer.isFindingsImpossible()) { // also findings that this network doesn't have (#4652)
				outcome = FindingsCheck.Outcome.IMPOSSIBLE;
			}
			if (outcome == FindingsCheck.Outcome.ANSWERED && !cancelled) {
				prepare.accept(answer);
			}
		} catch (QueryCancelledException e) {
			stopped = true;
		} catch (Throwable e) { // also too little memory: whatever it is, the user is told and can edit again
			problem = e;
		}
		SSBN found = problem == null ? answer : null;
		Throwable failed = problem;
		FindingsCheck.Outcome checked = outcome;
		boolean ended = stopped;
		SwingUtilities.invokeLater(() -> end(found, failed, checked, ended));
	}

	private void end(SSBN answer, Throwable problem, FindingsCheck.Outcome outcome, boolean stopped) {
		current = null;
		if (listener != null) {
			// an answer that came in spite of the click on Cancel isn't wanted either
			boolean unwanted = stopped || abandoned || cancelled;
			listener.accept(new Result(unwanted ? null : answer, unwanted ? null : problem, outcome, unwanted));
			listener = null;
		}
	}

	/** @return whether {@link #cancel()} stops the engine; if not, there is only {@link #abandon()} */
	boolean isCancellable() {
		return cancellable;
	}

	/** Asks the engine to stop. It does at its next check. */
	void cancel() {
		cancelled = true;
	}

	/** Stops waiting for the answer, which is dropped. The engine goes on, and this run lasts until it ends. */
	void abandon() {
		abandoned = true;
	}

	/** The window closes: the engine stops if it can, and nobody is told when it ends, so that the window can be freed. */
	void forget() {
		cancel();
		listener = null;
	}

	/** @return who asks, as the other windows name it */
	String getAsker() {
		return asker;
	}

	/** @return how long it has taken, in whole seconds */
	long getSeconds() {
		return (clock.getAsLong() - started) / 1000;
	}
}
