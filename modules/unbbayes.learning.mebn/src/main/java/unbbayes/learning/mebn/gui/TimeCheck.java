package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * How long a run would take, and how much memory (#3019, #3030), as {@code learn-data --estimate-only} says it: with 2 and with 3 parents. A newer question
 * replaces an older one. Swing thread only; the program runs on a thread of its own.
 */
final class TimeCheck {

	/** What the program said. */
	static final class Estimate {
		private final JSONObject detail;

		Estimate(JSONObject detail) {
			this.detail = detail;
		}

		/** @return the seconds that a run takes at least, or -1 when it isn't known */
		double seconds(int parents) {
			return of(parents).optDouble("seconds", -1);
		}

		/** @return the bytes that a run needs, or -1 */
		double bytes(int parents) {
			return of(parents).optDouble("bytes", -1);
		}

		/** @return the computer's memory in bytes, or -1 */
		double computer() {
			return detail.optDouble("computer_memory", -1);
		}

		boolean isTooLong(int parents) {
			return isOver(parents, "time");
		}

		boolean isTooLarge(int parents) {
			return isOver(parents, "memory");
		}

		/** @return whether the most common value fits on some link; true while the program hasn't said */
		boolean isMostCommonPossible() {
			return detail.optInt("most_common_links", 1) > 0;
		}

		private JSONObject of(int parents) {
			JSONObject all = detail.optJSONObject("parents"), one = all == null ? null : all.optJSONObject(Integer.toString(parents));
			return one == null ? new JSONObject() : one;
		}

		private boolean isOver(int parents, String limit) {
			JSONObject all = detail.optJSONObject("over_with");
			JSONArray over = all == null ? null : all.optJSONArray(Integer.toString(parents));
			return over != null && over.toList().contains(limit);
		}
	}

	/** What <b>Learn</b> must do first. */
	enum Before {
		/** Wait: the program is working out the time. */
		WAIT,
		/** Ask the user: the run passes a limit of time or memory. */
		ASK,
		/** Nothing, but nobody knows the time, so the program must not be told that the user agreed. */
		UNKNOWN,
		/** Nothing: the page says how long it takes, and that is within the limits. */
		NOTHING
	}

	/** How long the choices must stay as they are before the program is asked. */
	static final int USUAL_PAUSE_MILLIS = 300;
	/** The tests don't wait. */
	static volatile int pauseMillis = USUAL_PAUSE_MILLIS;
	private static final int LEAVE_SECONDS = 10;
	/** When UnBBayes ends, nobody closes their pages. */
	private static final Set<TimeCheck> OPEN = Collections.synchronizedSet(new LinkedHashSet<TimeCheck>());

	static {
		Runtime.getRuntime().addShutdownHook(new Thread("mebn-learning estimate end") {
			@Override
			public void run() {
				TimeCheck[] open = OPEN.toArray(new TimeCheck[0]);
				for (TimeCheck one : open) {
					one.close();
				}
				for (TimeCheck one : open) {
					try { // the program ends, and its file with the choices goes
						one.worker.awaitTermination(LEAVE_SECONDS, TimeUnit.SECONDS);
					} catch (InterruptedException e) {
						return;
					}
				}
			}
		});
	}

	private final File source;
	private final List<String> program;
	private final Runnable changed;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(new ThreadFactory() {
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "mebn-learning estimate");
			t.setDaemon(true);
			return t;
		}
	});
	private volatile int turn;
	private volatile PipelineProcess going;
	private boolean busy;
	private Estimate estimate;
	/** What the program was asked last: the tables as they were read, the choices and the settings. */
	private Object askedOf;
	private String askedFor;
	private LearnSettings askedWith;

	/** @param changed called on the Swing thread when there is an answer */
	TimeCheck(File source, List<String> program, Runnable changed) {
		this.source = source;
		this.program = program;
		this.changed = changed;
		OPEN.add(this);
	}

	boolean isBusy() {
		return busy;
	}

	/** @return the last answer, or null while there is none, or when the program couldn't say */
	Estimate getEstimate() {
		return estimate;
	}

	/**
	 * Whether a run with these choices and settings needs the question first. The one place that decides it: every way to start a run on the user's
	 * tables goes through here. It asks the program when its last answer doesn't say; the caller tries again when that has changed.
	 *
	 * @param tables the tables as they were read; read again, they are others
	 */
	Before before(Object tables, JSONObject choices, LearnSettings settings) {
		askFor(tables, choices, settings);
		int parents = settings.getParents();
		return busy ? Before.WAIT : estimate == null ? Before.UNKNOWN : estimate.isTooLong(parents) || estimate.isTooLarge(parents) ? Before.ASK
				: estimate.seconds(parents) < 0 ? Before.UNKNOWN : Before.NOTHING;
	}

	/**
	 * Asks the program, unless it was asked the same. An answer has the time with 2 and with 3 parents, so another number of parents needs a new one
	 * only when the time isn't in it: when the number that was asked for needs too much memory, the program times neither.
	 */
	void askFor(Object tables, JSONObject choices, LearnSettings settings) {
		boolean same = askedWith != null && tables == askedOf && choices.toString().equals(askedFor) && settings.withParents(askedWith.getParents()).plan().equals(askedWith.plan());
		if (same && (busy || settings.getParents() == askedWith.getParents() || estimate != null && estimate.seconds(settings.getParents()) >= 0)) {
			return;
		}
		ask(choices, settings);
		askedOf = tables;
		askedFor = choices.toString();
		askedWith = settings;
	}

	/** The tables that the last question was about are these now: only the choices for them were changed, and {@link #askFor} compares those. */
	void readAs(Object tables) {
		askedOf = tables;
	}

	/** Asks for these choices and settings. */
	void ask(JSONObject choices, final LearnSettings settings) {
		stop();
		final int now = turn;
		final String text = choices.toString();
		busy = true;
		worker.execute(new Runnable() {
			public void run() {
				Estimate found = null;
				File file = null;
				try {
					Thread.sleep(pauseMillis);
					if (now == turn && program != null) {
						file = File.createTempFile("mebn-learning-choices", ".json"); // only this user can read it
						Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
						found = estimate(file, settings, now);
					}
				} catch (IOException e) {
					e.printStackTrace(); // the page says that the time isn't known
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} finally {
					if (file != null && !file.delete()) {
						file.deleteOnExit();
					}
				}
				final Estimate answer = found;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (now == turn) {
							busy = false;
							estimate = answer;
							changed.run();
						}
					}
				});
			}
		});
	}

	private Estimate estimate(File choices, LearnSettings settings, int now) throws IOException {
		List<String> argv = new ArrayList<String>(program);
		argv.addAll(Arrays.asList("learn-data", source.getPath(), "--estimate-only", "--choices", choices.getPath(), "--progress", "json"));
		argv.addAll(settings.plan());
		final Estimate[] found = new Estimate[1];
		PipelineProcess process = new PipelineProcess(argv, null);
		going = process;
		if (now != turn) { // meanwhile
			process.cancel();
		}
		int code = process.run(new PipelineProcess.LineSink() {
			public void line(String line) {
				ProgressEvent e = ProgressEvent.parse(line);
				if (e != null && !e.isRun() && "estimate".equals(e.getStep()) && ProgressEvent.DONE.equals(e.getState())) {
					found[0] = new Estimate(e.getDetail());
				}
			}
		});
		going = null;
		return code == 0 ? found[0] : null;
	}

	/** Forgets the last answer, and stops the program. */
	void stop() {
		turn++;
		busy = false;
		estimate = null;
		askedWith = null;
		PipelineProcess last = going;
		if (last != null) {
			last.cancel();
		}
	}

	/** Nobody will ask again. */
	void close() {
		stop();
		worker.shutdown();
		OPEN.remove(this);
	}
}
