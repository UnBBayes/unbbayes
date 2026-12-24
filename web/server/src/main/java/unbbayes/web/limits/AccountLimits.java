package unbbayes.web.limits;

import java.time.Duration;

/**
 * What a guest and a signed-in account may have, with sign-in on (login ADR docs/design/web-login.md §4, #1348), on top
 * of the server's own {@link Limits}. A guest is told apart by a cookie, so their limits are soft: a second browser is a
 * second guest. The limits per client address hold for guests too. An account's are exact.
 *
 * @param guest        a guest's limits
 * @param userNetworks the most networks one account may have at a time
 */
public record AccountLimits(Guest guest, int userNetworks) {

	/** The ADR's values. */
	public static final AccountLimits DEFAULTS = new AccountLimits(
			new Guest(3, 50, 1_000_000L, 256 * 1024, 3, 5, 20, Duration.ofDays(7)), 200);

	/**
	 * One guest's limits.
	 *
	 * @param networks        the most networks at a time; deleted ones do not count
	 * @param nodes           the most nodes in one network
	 * @param compileCells    the most table cells its junction tree may have
	 * @param importBytes     the largest file to import
	 * @param createPerMinute networks created or imported per minute
	 * @param editsPerSecond  edits per second, sustained
	 * @param editBurst       the most edits at once before the rate applies
	 * @param keptFor         how long after its last edit a network is deleted
	 */
	public record Guest(int networks, int nodes, long compileCells, int importBytes, int createPerMinute,
			int editsPerSecond, int editBurst, Duration keptFor) {
	}

	/** A copy with other limits for guests, for tests. */
	public AccountLimits withGuest(Guest value) {
		return new AccountLimits(value, userNetworks);
	}

	/** A copy with another number of networks per account, for tests. */
	public AccountLimits withUserNetworks(int value) {
		return new AccountLimits(guest, value);
	}
}
