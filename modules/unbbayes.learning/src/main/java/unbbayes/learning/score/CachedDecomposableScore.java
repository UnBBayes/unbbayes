package unbbayes.learning.score;

import unbbayes.learning.PublicApi;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A {@link DecomposableScore} with a per-family cache (issue #829). A structure search asks for the
 * same families again and again: every candidate move rescores one or two families, and most of
 * them were scored in an earlier step. The cache keys a family by its child and its sorted parents
 * (the scores here do not depend on the parents' order) and is safe to use from several threads.
 * <p>
 * Subclasses implement {@link #computeFamilyScore(int, int[])}.
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public abstract class CachedDecomposableScore implements DecomposableScore {

	private final ConcurrentMap<Family, Double> cache = new ConcurrentHashMap<Family, Double>();
	private final AtomicLong hits = new AtomicLong();
	private final AtomicLong misses = new AtomicLong();

	/**
	 * Computes one family's score; called once per family until {@link #clearCache()}.
	 *
	 * @param child the child's index.
	 * @param sortedParents the parents' indexes in increasing order; do not change the array.
	 * @return the family's score.
	 */
	protected abstract double computeFamilyScore(int child, int[] sortedParents);

	@Override
	public final double familyScore(int child, int[] parents) {
		int[] sorted = parents == null ? new int[0] : parents.clone();
		Arrays.sort(sorted);
		Family key = new Family(child, sorted);
		Double cached = cache.get(key);
		if (cached != null) {
			hits.incrementAndGet();
			return cached;
		}
		misses.incrementAndGet();
		double value = computeFamilyScore(child, sorted);
		cache.putIfAbsent(key, value);
		return value;
	}

	/** @return how many family scores were served from the cache. */
	public long getCacheHits() {
		return hits.get();
	}

	/** @return how many family scores were computed. */
	public long getCacheMisses() {
		return misses.get();
	}

	/** @return how many families the cache holds. */
	public int getCacheSize() {
		return cache.size();
	}

	/** Empties the cache and resets its counters, e.g. after the data changed. */
	public void clearCache() {
		cache.clear();
		hits.set(0);
		misses.set(0);
	}

	/** A cache key: a child and its sorted parents. */
	private static final class Family {
		private final int child;
		private final int[] parents;
		private final int hash;

		Family(int child, int[] parents) {
			this.child = child;
			this.parents = parents;
			this.hash = 31 * child + Arrays.hashCode(parents);
		}

		@Override
		public int hashCode() {
			return hash;
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof Family)) {
				return false;
			}
			Family family = (Family) other;
			return child == family.child && Arrays.equals(parents, family.parents);
		}
	}
}
