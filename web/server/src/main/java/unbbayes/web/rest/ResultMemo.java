package unbbayes.web.rest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST v1's server-side memo of read results (ADR #1315 section 5, #1466): a size-capped,
 * least-recently-used map from a result's ETag, a hash of (network, version, engine version, action,
 * canonical arguments), to its answer. A network version never changes, and the engine version is in
 * the key, so an entry is never stale; it is only evicted. A hit does not reach the network's executor and
 * does not spend the caller's read bucket.
 */
final class ResultMemo {

	private final int capacity;
	private final Map<String, NetworkView> entries;

	ResultMemo(int capacity) {
		this.capacity = capacity;
		this.entries = new LinkedHashMap<>(16, 0.75f, true) {
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<String, NetworkView> eldest) {
				return size() > ResultMemo.this.capacity;
			}
		};
	}

	synchronized NetworkView get(String etag) {
		return entries.get(etag);
	}

	synchronized void put(String etag, NetworkView view) {
		entries.put(etag, view);
	}

	synchronized int size() {
		return entries.size();
	}
}
