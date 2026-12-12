package unbbayes.web.limits;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * A token bucket per key (issue #1263): each key may act {@code burst} times at once, and then
 * {@code perSecond} times a second. Thread-safe. A key idle long enough to have a full bucket again
 * is forgotten, so the map does not grow with the number of clients.
 */
public final class RateLimiter {

	private static final class Bucket {
		double tokens;
		long lastNanos;
	}

	/** Forget idle keys when there are more than this many. */
	private static final int SWEEP_ABOVE = 10_000;

	private final double perSecond;
	private final double burst;
	private final LongSupplier nanos;
	private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

	/**
	 * @param perSecond the sustained rate, per key
	 * @param burst     the bucket's size: how many actions at once from a rested key
	 * @param nanos     the clock, in nanoseconds; {@code System::nanoTime} outside tests
	 */
	public RateLimiter(double perSecond, int burst, LongSupplier nanos) {
		if (perSecond <= 0 || burst < 1) {
			throw new IllegalArgumentException("perSecond must be above 0 and burst at least 1");
		}
		this.perSecond = perSecond;
		this.burst = burst;
		this.nanos = nanos;
	}

	/** A limiter on the real clock. */
	public RateLimiter(double perSecond, int burst) {
		this(perSecond, burst, System::nanoTime);
	}

	/**
	 * Takes one token for {@code key}.
	 *
	 * @return 0 if the action may go ahead, else how many milliseconds to wait for the next token
	 *         (at least 1)
	 */
	public long tryAcquire(String key) {
		long now = nanos.getAsLong();
		if (buckets.size() > SWEEP_ABOVE) {
			sweep(now);
		}
		Bucket bucket = buckets.computeIfAbsent(key, k -> {
			Bucket b = new Bucket();
			b.tokens = burst;
			b.lastNanos = now;
			return b;
		});
		synchronized (bucket) {
			double elapsed = Math.max(0, now - bucket.lastNanos) / 1e9;
			bucket.tokens = Math.min(burst, bucket.tokens + elapsed * perSecond);
			bucket.lastNanos = now;
			if (bucket.tokens >= 1) {
				bucket.tokens -= 1;
				return 0;
			}
			return Math.max(1, (long) Math.ceil((1 - bucket.tokens) / perSecond * 1000));
		}
	}

	/** Drops the keys whose bucket has refilled: they behave as if never seen. */
	private void sweep(long now) {
		buckets.entrySet().removeIf(e -> {
			synchronized (e.getValue()) {
				double elapsed = Math.max(0, now - e.getValue().lastNanos) / 1e9;
				return e.getValue().tokens + elapsed * perSecond >= burst;
			}
		});
	}

	/** How many keys are remembered (for tests). */
	int size() {
		return buckets.size();
	}
}
