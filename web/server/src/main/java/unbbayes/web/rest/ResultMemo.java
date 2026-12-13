package unbbayes.web.rest;

import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.json.JSONObject;

/**
 * REST v1's server-side memo of read results (ADR #1315 section 5, #1466): a least-recently-used map from a
 * result's ETag, a hash of (network, version, engine version, action, canonical arguments), to its answer.
 * A network version never changes, and the engine version is in the key, so an entry is never stale; it is
 * only evicted. A hit does not reach the network's executor and does not spend the caller's read bucket.
 * <p>
 * Bounded twice (review of #1644): at most {@code maxEntries} results and {@code maxBytes} bytes of results
 * (their JSON size). A result larger than a sixteenth of {@code maxBytes} is never kept, so one large answer,
 * such as a big table, cannot take the memo over.
 */
final class ResultMemo {

	private final int maxEntries;
	private final long maxBytes;
	private final long maxEntryBytes;
	private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);
	private long bytes;

	private record Entry(NetworkView view, long bytes) {
	}

	ResultMemo(int maxEntries, long maxBytes) {
		this.maxEntries = Math.max(1, maxEntries);
		this.maxBytes = Math.max(1, maxBytes);
		this.maxEntryBytes = Math.max(1, this.maxBytes / 16);
	}

	synchronized NetworkView get(String etag) {
		Entry entry = entries.get(etag);
		return entry == null ? null : entry.view();
	}

	/** Keeps a result, unless it is too large; evicts the least recently used until both bounds hold. */
	synchronized void put(String etag, NetworkView view) {
		long size = sizeOf(view);
		if (size > maxEntryBytes) {
			return;
		}
		Entry old = entries.put(etag, new Entry(view, size));
		bytes += size - (old == null ? 0 : old.bytes());
		Iterator<Map.Entry<String, Entry>> eldest = entries.entrySet().iterator();
		while ((entries.size() > maxEntries || bytes > maxBytes) && eldest.hasNext()) {
			bytes -= eldest.next().getValue().bytes();
			eldest.remove();
		}
	}

	/** A result's size: its data and summary as UTF-8 JSON. */
	static long sizeOf(NetworkView view) {
		long size = view.data() == null ? 0 : new JSONObject(view.data()).toString().getBytes(StandardCharsets.UTF_8).length;
		return size + (view.summary() == null ? 0 : view.summary().length()) + 64;
	}

	synchronized int size() {
		return entries.size();
	}

	synchronized long bytes() {
		return bytes;
	}
}
