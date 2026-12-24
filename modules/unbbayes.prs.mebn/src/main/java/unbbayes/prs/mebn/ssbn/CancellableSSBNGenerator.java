package unbbayes.prs.mebn.ssbn;

import java.util.List;
import java.util.function.BooleanSupplier;

import unbbayes.prs.mebn.kb.KnowledgeBase;

/**
 * An SSBN algorithm that can stop in the middle of a query (#2960).
 * <p>
 * A subclass of such an algorithm may run steps that never look at the signal, so implementing this interface is not
 * enough: ask {@link #isCancellable()}.
 */
public interface CancellableSSBNGenerator extends ISSBNGenerator {

	/** @return whether this algorithm, as it is set up now, stops soon after it is asked to */
	boolean isCancellable();

	/**
	 * Like {@link #generateSSBN(List, KnowledgeBase)}, and stops at its next check once the signal is true.
	 *
	 * @param queries       what is asked
	 * @param knowledgeBase the knowledge base
	 * @param cancelled     asked often, from the thread that runs the query, so it must be fast; null for never
	 * @return the answer
	 * @throws unbbayes.prs.mebn.ssbn.exception.QueryCancelledException if it stopped; the same query can be asked again
	 * @throws Exception whatever {@link #generateSSBN(List, KnowledgeBase)} throws
	 */
	SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase, BooleanSupplier cancelled) throws Exception;
}
