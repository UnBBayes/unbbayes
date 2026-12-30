package unbbayes.web.network;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.FileAccess;
import unbbayes.actions.Finding;
import unbbayes.actions.NetworkSession;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Turns a network session into a {@link Snapshot}'s content and back (design D7, issue #746).
 * <p>
 * Format {@value #FORMAT}: a JSON object with
 * <ul>
 * <li>{@code net}: the network in the .net format (the desktop app's own, written by {@link NetIO}; table values are
 * floats, which .net writes exactly);</li>
 * <li>{@code nodes}: what .net does not keep of each node (#2953): the order of its {@code parents}, which comes
 * back reversed, and its position ({@code x}, {@code y}), which .net cuts to whole numbers and moves away from 0;</li>
 * <li>{@code evidence}: the findings in the order they were entered, each {@code {node, finding}} with the finding in
 * {@code set_evidence}'s form;</li>
 * <li>{@code defaultTables}: the names of the nodes whose tables are still defaults (#1225).</li>
 * </ul>
 * A session without a network is
 * {@code {"net": null}}. Loading goes through the action layer's {@code open_network} and
 * {@code set_evidence}, the same path as opening a file in the desktop app.
 * <p>
 * Not every network survives .net (continuous nodes, for one), so {@link #encode} checks the
 * round trip with {@link #fingerprint} and returns null when it does not hold: the network is
 * then only ever loaded from its op log, which is always exact.
 * <p>
 * Format {@value #FORMAT_2} is still read: it has no {@code nodes}, and its {@code evidence} is an object, without an
 * order. It was only ever stored for networks that lost nothing by that. Format 1 (without {@code defaultTables}) is
 * not read: a snapshot of another format is skipped, and the network loads from its op log, which is exact. Not kept: the session's undo history, which the service
 * does not use (undo is refused as an op).
 * <p>
 * A homework copy's import op holds such a content and nothing else (#3892), so formats {@value #FORMAT_2} and
 * {@value #FORMAT} must stay readable for as long as copies exist.
 */
public final class NetworkSnapshots {

	/** The {@link Snapshot#format()} this class writes. */
	public static final String FORMAT = "net+evidence/3";

	/** An older format that this class still reads. */
	static final String FORMAT_2 = "net+evidence/2";

	/** The side file that open_network and save_network use for where the tables' numbers came from. */
	private static final String SOURCES_FILE = "network.net.provenance.json";

	private final ActionRegistry actions;

	public NetworkSnapshots(ActionRegistry actions) {
		this.actions = actions;
	}

	/** Whether {@link #decode} reads content of this {@link Snapshot#format()}. */
	public static boolean reads(String format) {
		return FORMAT.equals(format) || FORMAT_2.equals(format);
	}

	/**
	 * The session's state as snapshot content, or null if it does not survive the round trip.
	 *
	 * @param newSession makes the scratch session the round trip is checked on
	 * @throws IOException if the temporary file cannot be written or read
	 */
	public String encode(NetworkSession session, Supplier<NetworkSession> newSession)
			throws IOException {
		JSONObject content = new JSONObject();
		ProbabilisticNetwork network = session.getNetwork();
		if (network == null) {
			content.put("net", JSONObject.NULL);
			return content.toString();
		}
		Path dir = Files.createTempDirectory("unbbayes-snapshot-");
		try {
			File file = dir.resolve("network.net").toFile();
			try {
				new NetIO().save(file, network);
			} catch (IllegalArgumentException e) {
				return null; // a node .net cannot hold
			}
			content.put("net", Files.readString(file.toPath(), StandardCharsets.UTF_8));
		} finally {
			deleteRecursively(dir);
		}
		JSONArray nodes = new JSONArray();
		for (Node node : network.getNodes()) {
			nodes.put(new JSONObject().put("name", node.getName()).put("x", node.getPosition().getX())
					.put("y", node.getPosition().getY()).put("parents", new JSONArray(NetworkSession.names(node.getParents()))));
		}
		content.put("nodes", nodes);
		JSONArray evidence = new JSONArray();
		for (Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			evidence.put(new JSONObject().put("node", entry.getKey()).put("finding", entry.getValue().toJSON()));
		}
		content.put("evidence", evidence);
		content.put("defaultTables", new JSONArray(session.nodesWithDefaultTables()));
		String encoded = content.toString();
		NetworkSession check;
		try {
			check = decode(encoded, newSession.get());
		} catch (SnapshotException e) {
			return null;
		}
		return fingerprint(check).equals(fingerprint(session)) ? encoded : null;
	}

	/**
	 * {@link #encode} with where the numbers of the tables came from as well, which a .net file doesn't hold (#3892).
	 * The session is saved to a file of its own on the way, so give it one that nobody else uses.
	 *
	 * @return null if the network does not survive a snapshot
	 */
	String encodeWithSources(NetworkSession session, Supplier<NetworkSession> newSession) throws IOException {
		String encoded = encode(session, newSession);
		if (encoded == null || session.getNetwork() == null) {
			return encoded;
		}
		FileAccess files = session.getFileAccess();
		Path dir = Files.createTempDirectory("unbbayes-snapshot-");
		try {
			session.setFileAccess(FileAccess.within(List.of(dir.toFile())));
			ActionResult saved = actions.run(session, "save_network",
					new JSONObject().put("path", dir.resolve("network.net").toString()));
			if (!saved.isOk()) {
				return null;
			}
			Path side = dir.resolve(SOURCES_FILE);
			return Files.exists(side)
					? new JSONObject(encoded).put("sources", Files.readString(side, StandardCharsets.UTF_8)).toString()
					: encoded;
		} finally {
			session.setFileAccess(files);
			deleteRecursively(dir);
		}
	}

	/**
	 * Loads snapshot content into {@code session}, which should be new. Its file access is put
	 * back as it was.
	 *
	 * @throws SnapshotException if the content cannot be loaded
	 */
	public NetworkSession decode(String content, NetworkSession session) throws SnapshotException {
		JSONObject json;
		try {
			json = new JSONObject(content);
		} catch (RuntimeException e) {
			throw new SnapshotException("the snapshot is not JSON: " + e.getMessage());
		}
		if (json.isNull("net")) {
			return session;
		}
		FileAccess files = session.getFileAccess();
		Path dir = null;
		try {
			dir = Files.createTempDirectory("unbbayes-snapshot-");
			Path file = dir.resolve("network.net");
			Files.writeString(file, json.getString("net"), StandardCharsets.UTF_8);
			if (json.has("sources")) {
				Files.writeString(dir.resolve(SOURCES_FILE), json.getString("sources"), StandardCharsets.UTF_8);
			}
			session.setFileAccess(FileAccess.within(List.of(dir.toFile())));
			run(session, "open_network", new JSONObject().put("path", file.toString()));
			restoreNodes(session.getNetwork(), json.optJSONArray("nodes"));
			if (json.opt("evidence") instanceof JSONArray evidence) {
				// one by one: an object with all of them would not keep their order
				for (int i = 0; i < evidence.length(); i++) {
					JSONObject entry = evidence.getJSONObject(i);
					run(session, "set_evidence", new JSONObject().put("evidence",
							new JSONObject().put(entry.getString("node"), entry.get("finding"))));
				}
			} else if (json.opt("evidence") instanceof JSONObject evidence && !evidence.isEmpty()) {
				run(session, "set_evidence", new JSONObject().put("evidence", evidence)); // format 2
			}
			// the tables nobody has set yet: open_network treats every table as set (#1225)
			JSONArray defaults = json.optJSONArray("defaultTables");
			for (int i = 0; defaults != null && i < defaults.length(); i++) {
				Node node = session.getNetwork().getNode(defaults.getString(i));
				if (node != null) {
					session.markDefaultTable(node);
				}
			}
			return session;
		} catch (IOException e) {
			throw new SnapshotException("cannot write the snapshot's temporary file: " + e.getMessage());
		} catch (JSONException e) {
			throw new SnapshotException("the snapshot is not in the form expected: " + e.getMessage());
		} finally {
			session.setFileAccess(files);
			if (dir != null) {
				deleteRecursively(dir);
			}
		}
	}

	/**
	 * Puts back what .net lost of each node: its position and the order of its parents. The table needs nothing: it
	 * has an order of its own, which .net keeps.
	 *
	 * @param nodes the snapshot's {@code nodes}; null in format 2
	 */
	private static void restoreNodes(ProbabilisticNetwork network, JSONArray nodes) throws SnapshotException {
		for (int i = 0; nodes != null && i < nodes.length(); i++) {
			JSONObject saved = nodes.getJSONObject(i);
			Node node = network.getNode(saved.getString("name"));
			if (node == null) {
				throw new SnapshotException("the snapshot's network has no node " + saved.getString("name"));
			}
			node.setPosition(saved.getDouble("x"), saved.getDouble("y"));
			List<Object> order = saved.getJSONArray("parents").toList();
			node.getParents().sort(Comparator.comparingInt(parent -> order.indexOf(parent.getName())));
		}
	}

	private void run(NetworkSession session, String action, JSONObject args) throws SnapshotException {
		ActionResult result = actions.run(session, action, args);
		if (!result.isOk()) {
			throw new SnapshotException(action + " failed on the snapshot: " + result.getError().getMessage());
		}
	}

	/**
	 * What a snapshot must keep, as text: the network's name, and for each node in order its
	 * kind, name, description, position, states, parents and table (float bits), then the
	 * nodes whose tables are still defaults, then the evidence. Two sessions with the same fingerprint
	 * answer every op the same way.
	 */
	public static String fingerprint(NetworkSession session) {
		ProbabilisticNetwork network = session.getNetwork();
		if (network == null) {
			return "no network";
		}
		StringBuilder ret = new StringBuilder();
		ret.append(network.getClass().getName()).append('\u0000').append(network.getName()).append('\n');
		for (Node node : network.getNodes()) {
			ret.append(node.getClass().getName()).append('\u0000').append(node.getName()).append('\u0000')
					.append(node.getDescription()).append('\u0000').append(node.getPosition()).append('\u0000')
					.append(NetworkSession.states(node)).append('\u0000')
					.append(NetworkSession.names(node.getParents()));
			if (node instanceof IRandomVariable
					&& ((IRandomVariable) node).getProbabilityFunction() instanceof PotentialTable) {
				PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
				ret.append('\u0000');
				for (int i = 0; i < table.getVariablesSize(); i++) {
					ret.append(table.getVariableAt(i).getName()).append(',');
				}
				for (int i = 0; i < table.tableSize(); i++) {
					ret.append(Integer.toHexString(Float.floatToIntBits(table.getValue(i)))).append(' ');
				}
			}
			ret.append('\n');
		}
		ret.append("defaultTables ").append(session.nodesWithDefaultTables()).append('\n');
		for (Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			ret.append("evidence ").append(entry.getKey()).append('=').append(entry.getValue().toJSON()).append('\n');
		}
		return ret.toString();
	}

	private static void deleteRecursively(Path dir) {
		try (Stream<Path> paths = Files.walk(dir)) {
			paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
		} catch (IOException e) {
			// a leftover temporary file is harmless
		}
	}

	/** Snapshot content could not be loaded. */
	public static final class SnapshotException extends Exception {
		private static final long serialVersionUID = 1L;

		public SnapshotException(String message) {
			super(message);
		}
	}
}
