package unbbayes.web.network;

import org.json.JSONObject;

/**
 * One edit or query sent by a client (design: docs/design/web-platform.md, "How an edit flows").
 *
 * @param author      who sends it; null for an anonymous client (there are no logins yet)
 * @param clientOpId  the client's id for this op, unique for its author and network; a resend
 *                    with the same id returns the first result. Required for edits.
 * @param baseVersion the network version the client saw when it made the op; at most the
 *                    current version
 * @param action      an action-layer action, e.g. {@code add_node}
 * @param args        its arguments; null for none
 */
public record Op(String author, String clientOpId, long baseVersion, String action, JSONObject args) {
}
