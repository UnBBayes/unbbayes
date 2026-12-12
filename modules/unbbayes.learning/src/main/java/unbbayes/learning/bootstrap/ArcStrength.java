package unbbayes.learning.bootstrap;

/**
 * How often bootstrap resamples of the data support one arc (issue #833). The two numbers are
 * those of bnlearn's {@code boot.strength}:
 * <ul>
 * <li>{@link #getStrength() strength}: the fraction of the learned networks in which
 * {@link #getFrom() from} and {@link #getTo() to} are connected, in either direction;</li>
 * <li>{@link #getDirection() direction}: among those networks, the fraction in which the arc
 * points from {@code from} to {@code to}. An undirected edge counts half for each direction.</li>
 * </ul>
 * The arc {@code to -> from} has the same strength and the complementary direction.
 */
public final class ArcStrength {

	private final String from;
	private final String to;
	private final double strength;
	private final double direction;

	/**
	 * @param from      the name of the arc's tail.
	 * @param to        the name of the arc's head.
	 * @param strength  the fraction of resamples that connect the two variables, in [0, 1].
	 * @param direction the fraction of those that point the arc from {@code from} to {@code to}.
	 */
	public ArcStrength(String from, String to, double strength, double direction) {
		this.from = from;
		this.to = to;
		this.strength = strength;
		this.direction = direction;
	}

	/** @return the name of the arc's tail. */
	public String getFrom() {
		return from;
	}

	/** @return the name of the arc's head. */
	public String getTo() {
		return to;
	}

	/** @return the fraction of resamples whose network connects the two variables (either direction). */
	public double getStrength() {
		return strength;
	}

	/** @return among the resamples that connect them, the fraction with the arc {@code from -> to}. */
	public double getDirection() {
		return direction;
	}

	/** @return e.g. {@code "Smoker -> Cancer  strength 0.98  direction 0.61"}. */
	@Override
	public String toString() {
		return String.format(java.util.Locale.ROOT, "%s -> %s  strength %.2f  direction %.2f", from, to, strength,
				direction);
	}
}
