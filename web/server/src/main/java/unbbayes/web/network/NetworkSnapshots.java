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
 * Format {@value #FORMAT}: a JSON object with the network in the .net format (the desktop
 * app's own, written by {@link NetIO}; table values are floats, which .net writes exactly) and
 * the session's evidence in {@code set_evidence}'s form, and {@code defaultTables}, the names of the
 * nodes whose tables are still defaults (#1225). A session without a network is
 * {@code {"net": null}}. Loading goes through the action layer's {@code open_network} and
 * {@code set_evidence}, the same path as opening a file in the desktop app.
 * <p>
 * Not every network survives .net (continuous nodes, for one), so {@link #encode} checks the
 * round trip with {@link #fingerprint} and returns null when it does not hold: the network is
 * then only ever loaded from its op log, which is always exact.
 * <p>
 * Format 1 (without {@code defaultTables}) is not read: a snapshot of another format is skipped, and the
 * network loads from its op log, which is exact. Not kept: the session's undo history, which the service
 * does not use (undo is refused as an op).
 */
public final class NetworkSnapshots {

	/** The {@link Snapshot#format()} this class writes and reads. */
	public static final String FORMAT = "net+evidence/2";

	private final ActionRegistry actions;

	public NetworkSnapshots(ActionRegistry actions) {
		this.actions = actions;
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
		JSONObject evidence = new JSONObject();
		for (Map.Entry<String, Finding> entry : session.getEvidence().entrySet()) {
			evidence.put(entry.getKey(), entry.getValue().toJSON());
		}
		content.put("evidence", evidence);
		content.put("defaultTables", new org.json.JSONArray(session.nodesWithDefaultTables()));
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
			session.setFileAccess(FileAccess.within(List.of(dir.toFile())));
			run(session, "open_network", new JSONObject().put("path", file.toString()));
			JSONObject evidence = json.optJSONObject("evidence");
			if (evidence != null && evidence.length() > 0) {
				run(session, "set_evidence", new JSONObject().put("evidence", evidence));
			}
			// the tables nobody has set yet: open_network treats every table as set (#1225)
			org.json.JSONArray defaults = json.optJSONArray("defaultTables");
			for (int i = 0; defaults != null && i < defaults.length(); i++) {
				Node node = session.getNetwork().getNode(defaults.getString(i));
				if (node != null) {
					session.markDefaultTable(node);
				}
			}
			return session;
		} catch (IOException e) {
			throw new SnapshotException("cannot write the snapshot's temporary file: " + e.getMessage());
		} finally {
			session.setFileAccess(files);
			if (dir != null) {
				deleteRecursively(dir);
			}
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
