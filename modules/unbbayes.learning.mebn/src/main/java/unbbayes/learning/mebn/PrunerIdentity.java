package unbbayes.learning.mebn;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONObject;

import unbbayes.prs.INode;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.util.dseparation.IDSeparationUtility;
import unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators;

/**
 * R31's identity check: on the SSBN of a query, just before the d-separation pruner would run (the barren node pruner has run), the nodes the
 * pruner of the core removes and the nodes the route-enumerating pruner of {@code d6866505c^} (pre-#2205, supplied as a separate class named in
 * {@code -Dh9.oldpruner}) removes. Per pruner: the number of nodes it removes, the sorted-name sha256 of the removed set, the nodes kept and the evidence
 * (findings) kept. The old pruner gets a bound; past it the record says {@code timed_out}. A development tool: nothing here changes what an engine answers.
 */
final class PrunerIdentity {

	private PrunerIdentity() {
	}

	static String digest(Set<INode> nodes) {
		List<String> names = new ArrayList<String>();
		for (INode n : nodes) {
			names.add(n.getName());
		}
		Collections.sort(names);
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] h = md.digest(String.join("\n", names).getBytes(StandardCharsets.UTF_8));
			StringBuilder sb = new StringBuilder();
			for (byte b : h) {
				sb.append(String.format("%02x", b));
			}
			return sb.toString();
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static JSONObject record(Set<INode> considered, Set<INode> findings, Set<INode> removed) {
		Set<INode> kept = new HashSet<INode>(considered);
		kept.removeAll(removed);
		Set<INode> keptFindings = new HashSet<INode>(findings);
		keptFindings.removeAll(removed);
		return new JSONObject().put("removed", removed.size()).put("removed_sha256", digest(removed)).put("kept", kept.size())
				.put("kept_sha256", digest(kept)).put("evidence_kept", keptFindings.size()).put("evidence_kept_sha256", digest(keptFindings));
	}

	/** The comparison for one SSBN; {@code boundMillis} bounds the old pruner. */
	static JSONObject compare(SSBN ssbn, long boundMillis) throws Exception {
		Set<INode> considered = new HashSet<INode>(ssbn.getSimpleSsbnNodeList());
		Set<INode> findings = new HashSet<INode>(ssbn.getFindingList());
		Set<INode> from = new HashSet<INode>();
		for (Query q : ssbn.getQueryList()) {
			from.add(q.getSSBNNode());
		}
		JSONObject out = new JSONObject().put("nodes", considered.size()).put("findings", findings.size()).put("query_nodes", from.size());
		long t0 = System.nanoTime();
		Set<INode> fresh = MSeparationUtilityIncludingSeparators.newInstance().getAllDSeparatedNodes(new HashSet<INode>(considered), new HashSet<INode>(from),
				new HashSet<INode>(findings));
		out.put("new_seconds", (System.nanoTime() - t0) / 1e9).put("new", record(considered, findings, fresh));
		String oldName = System.getProperty("h9.oldpruner");
		if (oldName == null) {
			return out.put("old", JSONObject.NULL).put("status", "no_old_pruner");
		}
		final IDSeparationUtility old = (IDSeparationUtility) Class.forName(oldName).getMethod("newInstance").invoke(null);
		final Set<INode>[] result = new Set[1];
		final Throwable[] failure = new Throwable[1];
		long t1 = System.nanoTime();
		Thread worker = new Thread(() -> {
			try {
				result[0] = old.getAllDSeparatedNodes(new HashSet<INode>(considered), new HashSet<INode>(from), new HashSet<INode>(findings));
			} catch (Throwable t) {
				failure[0] = t;
			}
		}, "old-pruner");
		worker.setDaemon(true);
		worker.start();
		worker.join(boundMillis);
		out.put("old_seconds", (System.nanoTime() - t1) / 1e9).put("old_bound_seconds", boundMillis / 1000.0);
		if (worker.isAlive()) {
			return out.put("old", JSONObject.NULL).put("status", "timed_out");
		}
		if (failure[0] != null) {
			return out.put("old", JSONObject.NULL).put("status", "old_failed").put("old_error", failure[0].toString());
		}
		JSONObject o = record(considered, findings, result[0]);
		out.put("old", o);
		boolean same = o.getString("removed_sha256").equals(out.getJSONObject("new").getString("removed_sha256"))
				&& o.getInt("removed") == out.getJSONObject("new").getInt("removed")
				&& o.getString("evidence_kept_sha256").equals(out.getJSONObject("new").getString("evidence_kept_sha256"));
		return out.put("status", same ? "identical" : "different");
	}
}
