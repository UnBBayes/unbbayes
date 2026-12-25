package unbbayes.web;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * The one clock for everything that asks the database without anybody having asked for it (#3875). A hosted database sleeps
 * after some minutes with no query, and its compute hours stop. An open editor keeps the server running, so jobs with
 * times of their own would wake the database again and again for a tab that nobody uses.
 *
 * <p>All {@linkplain Task tasks} run one after the other: a minute after the start, then once an hour. The first run
 * matters: a host stops a server that nobody uses, and one that never runs for an hour would never delete anything.
 */
@Component
public class HourlyCleanUp {

	/** Something to do once an hour. Tasks run in the order of their {@link org.springframework.core.annotation.Order}. */
	public interface Task {
		/** Does it, now. What it throws is logged, and the other tasks still run. */
		void cleanUp();
	}

	/** Networks deleted long enough ago go first: an account's row can go only after its networks. */
	public static final int NETWORKS = 1;
	/** Then what guests and accounts leave behind. */
	public static final int ACCOUNTS = 2;
	/** Then the sessions that ended. */
	public static final int SESSIONS = 3;
	/** Last the editors that such a session had open. */
	public static final int SOCKETS = 4;

	private static final Logger LOG = LoggerFactory.getLogger(HourlyCleanUp.class);

	private final List<Task> tasks;
	private final Duration first;
	private final Duration every;
	private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(
			Thread.ofPlatform().daemon().name("hourly-clean-up").factory());

	/**
	 * @param tasks what to do, in order
	 * @param first how long after the start it runs for the first time; a test makes it shorter
	 * @param every how long after one run the next one starts; a test makes it shorter
	 */
	@Autowired
	HourlyCleanUp(List<Task> tasks, @Value("${unbbayes.web.clean-up.first:PT1M}") Duration first,
			@Value("${unbbayes.web.clean-up.every:PT1H}") Duration every) {
		this.tasks = tasks;
		this.first = first;
		this.every = every;
	}

	@PostConstruct
	void start() {
		clock.scheduleWithFixedDelay(this::run, first.toMillis(), every.toMillis(), TimeUnit.MILLISECONDS);
	}

	/** Every task, now. */
	void run() {
		for (Task task : tasks) {
			try {
				task.cleanUp();
			} catch (RuntimeException | Error e) {
				// an error too: the scheduler drops a job that throws, without a word, and nothing would be deleted any more
				LOG.warn("a clean-up failed; it is tried again in {}: {}", every, task, e);
			}
		}
	}

	@PreDestroy
	void stop() {
		clock.shutdownNow();
	}
}
