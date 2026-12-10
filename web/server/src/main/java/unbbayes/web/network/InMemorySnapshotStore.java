package unbbayes.web.network;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;

import org.springframework.stereotype.Component;

/** A {@link SnapshotStore} in memory: it lasts as long as the process. */
@Component
public class InMemorySnapshotStore implements SnapshotStore {

	private final ConcurrentHashMap<String, ConcurrentNavigableMap<Long, Snapshot>> networks = new ConcurrentHashMap<>();

	@Override
	public void save(Snapshot snapshot) {
		networks.computeIfAbsent(snapshot.networkId(), id -> new ConcurrentSkipListMap<>())
				.putIfAbsent(snapshot.version(), snapshot);
	}

	@Override
	public Optional<Snapshot> latest(String networkId) {
		return latestAtOrBefore(networkId, Long.MAX_VALUE);
	}

	@Override
	public Optional<Snapshot> latestAtOrBefore(String networkId, long version) {
		ConcurrentNavigableMap<Long, Snapshot> snapshots = networks.get(networkId);
		if (snapshots == null) {
			return Optional.empty();
		}
		Map.Entry<Long, Snapshot> entry = snapshots.floorEntry(version);
		return entry == null ? Optional.empty() : Optional.of(entry.getValue());
	}

	@Override
	public void delete(String networkId) {
		networks.remove(networkId);
	}
}
