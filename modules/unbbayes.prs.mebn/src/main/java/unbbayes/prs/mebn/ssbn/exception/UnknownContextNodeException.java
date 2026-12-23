package unbbayes.prs.mebn.ssbn.exception;

/**
 * A query fails with this error when a context node's formula is UNKNOWN for some entities: the situation has no finding that
 * makes it true or false (#2480). Reading it as false would invent a confident answer (Uber TL ruling on #2536), so the
 * query stops and the message names the context node, its MFrag and the entities. Taking the context-uncertainty path
 * instead is #2549. Callers that want to say which finding is missing catch this type (learning.mebn's RoundTrip, #2273).
 */
public class UnknownContextNodeException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	public UnknownContextNodeException(String message) {
		super(message);
	}
}
