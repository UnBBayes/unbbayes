package unbbayes.web.network;

import java.time.Instant;

/**
 * A network's whole state at a version (design D7). Loading a network takes its latest snapshot
 * and replays the ops after {@code version}.
 *
 * @param networkId the network
 * @param version   the version the state is at: the snapshot includes every op up to it
 * @param format    how {@code content} is encoded, so the format can change later
 * @param content   the encoded state
 * @param time      when it was taken
 */
public record Snapshot(String networkId, long version, String format, String content, Instant time) {
}
