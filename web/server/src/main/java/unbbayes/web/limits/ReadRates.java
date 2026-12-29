package unbbayes.web.limits;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * How fast one client may make the REST API's reads that reach a network (reads-per-second, read-burst;
 * #1466, #3778). There is one for the server, so that opening a network, exporting it and running a
 * read action all take from the same bucket. The caller chooses the key: an account, or else an
 * address, which a whole class may share. That is why {@code read-burst} has room for a class of 30
 * opening and exporting at once.
 */
@Component
public class ReadRates {

	private final RateLimiter reads;

	public ReadRates(@Value("${unbbayes.web.limits.reads-per-second:20}") int perSecond,
			@Value("${unbbayes.web.limits.read-burst:100}") int burst) {
		if (perSecond < 1 || burst < 1) {
			throw new IllegalArgumentException("unbbayes.web.limits.reads-per-second and read-burst must be at least 1");
		}
		this.reads = new RateLimiter(perSecond, burst);
	}

	/**
	 * Takes one read for {@code key}.
	 *
	 * @return 0 if it may go ahead, else how many milliseconds to wait
	 */
	public long tryAcquire(String key) {
		return reads.tryAcquire(key);
	}
}
