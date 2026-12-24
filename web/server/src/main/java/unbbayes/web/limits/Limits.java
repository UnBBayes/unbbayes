package unbbayes.web.limits;

/**
 * The safety limits of a server with no login (issue #1263, design D10): nothing else stops one
 * client from creating networks without end, or from running heavy work until the server runs out
 * of memory or disk. Every limit is a property {@code unbbayes.web.limits.*}; see
 * {@link LimitsConfig} for the names and docs/developer/web-limits.md for what each does.
 *
 * @param networks            the most networks on the server; create and import are refused above it
 * @param createPerMinute     networks one client may create or import per minute
 * @param editsPerSecond      edits one person may send per second, sustained
 * @param editBurst           the most edits one person may send at once before the rate applies
 * @param connectionsPerClient open editors (WebSocket connections) one person may have, known by account or cookie
 * @param connectionsPerAddress open editors all the people behind one address may have together (#3592)
 * @param addressCreateBurst  networks all the people behind one address may make at once, accounts left out, before
 *                            {@code createPerMinute} applies to them together (#3592)
 * @param addressEditsPerSecond edits all the people behind one address may send per second together, accounts left out
 * @param addressEditBurst    the most edits they may send at once before that rate applies
 * @param opsPerNetwork       the most ops (versions) one network's log may hold
 * @param storageBytes        the most bytes the op logs may hold in all
 * @param bodyBytes           the largest REST body (other than an upload) or protocol message
 * @param compileCells        the most table cells a junction tree may have at compile
 * @param openNetworks        the most networks kept in memory; the least recently used are unloaded
 * @param idleMinutes         unload a network not used for this long
 * @param trustProxy          take the client's address from {@code X-Forwarded-For}
 */
public record Limits(int networks, int createPerMinute, int editsPerSecond, int editBurst, int connectionsPerClient,
		int connectionsPerAddress, int addressCreateBurst, int addressEditsPerSecond, int addressEditBurst, int opsPerNetwork,
		long storageBytes, int bodyBytes, long compileCells, int openNetworks, int idleMinutes, boolean trustProxy) {

	/** The defaults, as in the issue's table. */
	public static final Limits DEFAULTS = new Limits(200, 10, 20, 50, 10, 60, 60, 100, 300, 20_000, 1L << 30, 1 << 20,
			10_000_000L, 150, 30, false);

	/** A copy with another network cap, for tests. */
	public Limits withNetworks(int value) {
		return new Limits(value, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another creation rate, for tests. */
	public Limits withCreatePerMinute(int value) {
		return new Limits(networks, value, editsPerSecond, editBurst, connectionsPerClient, connectionsPerAddress,
				value, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another edit rate and burst, for tests. */
	public Limits withEdits(int perSecond, int burst) {
		return new Limits(networks, createPerMinute, perSecond, burst, connectionsPerClient, connectionsPerAddress,
				addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another connection cap, for tests. */
	public Limits withConnections(int value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, value, connectionsPerAddress,
				addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork, storageBytes,
				bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another connection cap per address, for tests. */
	public Limits withConnectionsPerAddress(int value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient, value,
				addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork, storageBytes, bodyBytes, compileCells, openNetworks,
				idleMinutes, trustProxy);
	}

	/** A copy with another op-log length, for tests. */
	public Limits withOpsPerNetwork(int value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, value,
				storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another storage cap, for tests. */
	public Limits withStorageBytes(long value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				value, bodyBytes, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another body size, for tests. */
	public Limits withBodyBytes(int value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, value, compileCells, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another compile-cost cap, for tests. */
	public Limits withCompileCells(long value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, value, openNetworks, idleMinutes, trustProxy);
	}

	/** A copy with another number of networks in memory and idle time, for tests. */
	public Limits withOpen(int networksInMemory, int idle) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, compileCells, networksInMemory, idle, trustProxy);
	}

	/** A copy that trusts or ignores {@code X-Forwarded-For}, for tests. */
	public Limits withTrustProxy(boolean value) {
		return new Limits(networks, createPerMinute, editsPerSecond, editBurst, connectionsPerClient,
				connectionsPerAddress, addressCreateBurst, addressEditsPerSecond, addressEditBurst, opsPerNetwork,
				storageBytes, bodyBytes, compileCells, openNetworks, idleMinutes, value);
	}

	/** One line per limit, for the log at start. */
	public String describe() {
		return "networks=" + networks + ", createPerMinute=" + createPerMinute + ", editsPerSecond=" + editsPerSecond
				+ " (burst " + editBurst + "), connectionsPerClient=" + connectionsPerClient + ", connectionsPerAddress="
				+ connectionsPerAddress + ", addressCreateBurst=" + addressCreateBurst + ", addressEditsPerSecond=" + addressEditsPerSecond + " (burst " + addressEditBurst
				+ "), opsPerNetwork="
				+ opsPerNetwork + ", storageBytes=" + storageBytes + ", bodyBytes=" + bodyBytes + ", compileCells="
				+ compileCells + ", openNetworks=" + openNetworks + " (idle " + idleMinutes + " min), trustProxy="
				+ trustProxy;
	}
}
