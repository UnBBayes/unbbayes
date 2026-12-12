package unbbayes.web.network;

import java.time.Instant;

/**
 * One accepted op in a network's op log: the op got {@code version}, and replaying the log in
 * version order rebuilds the network.
 *
 * @param networkId   the network
 * @param version     1 for the first op, then one more for each accepted op
 * @param author      who sent it ({@link NetworkService#ANONYMOUS} when nobody signed in)
 * @param clientOpId  the client's id for the op
 * @param baseVersion the version the client saw
 * @param action      the action's name
 * @param args        its arguments as JSON text; null for none
 * @param result      the action's result as JSON text, returned again to a resend
 * @param time        when it was accepted
 */
public record OpRecord(String networkId, long version, String author, String clientOpId, long baseVersion,
		String action, String args, String result, Instant time) {
}
