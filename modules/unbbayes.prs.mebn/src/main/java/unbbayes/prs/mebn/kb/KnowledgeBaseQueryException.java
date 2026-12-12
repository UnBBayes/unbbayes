package unbbayes.prs.mebn.kb;

/**
 * A query to the knowledge base failed (for example a malformed formula, or an error inside the
 * reasoner), as opposed to succeeding with no answers. Before #340 such failures were retried
 * and then reported as an empty result, which looked exactly like "no entity satisfies this".
 * <p>
 * It is unchecked so that the {@link KnowledgeBase} methods keep their signatures; SSBN
 * generation lets it reach the caller, which reports the query as failed.
 */
public class KnowledgeBaseQueryException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final String query;

	/**
	 * @param query the statement sent to the knowledge base
	 * @param cause the last failure
	 */
	public KnowledgeBaseQueryException(String query, Throwable cause) {
		super("Knowledge base query failed: " + query
				+ ((cause == null || cause.getMessage() == null) ? "" : " (" + cause.getMessage() + ")"), cause);
		this.query = query;
	}

	/** @return the statement sent to the knowledge base */
	public String getQuery() {
		return query;
	}
}
