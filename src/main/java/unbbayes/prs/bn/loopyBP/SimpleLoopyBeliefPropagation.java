package unbbayes.prs.bn.loopyBP;

import unbbayes.util.Debug;

/**
 * Implementation of loopy belief propagation algorithm to support belief
 * propagation in loopy BN structures. This class extends
 * {@link TreeBeliefPropagation} so that ordinary belief propagation is executed
 * in a loop until a stop condition is reached (convergence or max
 * time/iteration).
 * 
 * @author Shou Matsumoto
 */
public class SimpleLoopyBeliefPropagation extends TreeBeliefPropagation {

	private long maxTimeMillis = Long.MAX_VALUE;

	private int maxIteration = Integer.MAX_VALUE;

	/**
	 * @return true if {@link #getNetwork()} has converged after
	 *         {@link #propagate()}. False otherwise.
	 */
	public boolean isConverged() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * Starts the loop after {@link TreeBeliefPropagation#run()}
	 */
	@Override
	public void run() throws IllegalStateException {

		super.run();

		this.propagate();
	}

	/**
	 * Runs {@link TreeBeliefPropagation#propagate()} in a loop until
	 * convergence ({@link #isConverged()}) or until the max time is reached
	 * ({@link #getMaxTimeMillis()}) or until the max number of iterations/loops
	 * is reached ({@link #getMaxIteration()}).
	 */
	@Override
	public void propagate() {

		// the timeout
		long maxTime = getMaxTimeMillis();

		// get current timestamp
		long initTime = System.currentTimeMillis();

		// only iterate this number of times
		int numIteration = getMaxIteration();

		// keep track if the loop has converged
		boolean converged = false;

		// start the loopy belief propagation
		for (int iteration = 0; iteration < numIteration; iteration++) {

			super.propagate();

			// stop successfully if converged
			converged = isConverged();
			if (converged
					// or stop if time is over
					|| ((System.currentTimeMillis() - initTime) > maxTime)) {
				break;
			}
		}

		if (!converged) {
			Debug.println(getClass(),
					"The loopy BP did not converge this time...");
		}
	}
	

	@Override
	public String getName() {
		return "Simple Loopy Belief Propagation";
	}

	@Override
	public String getDescription() {
		return "Very simple implementation of loopy belief propagation.";
	}

	/**
	 * @return the maximum time (ms) to wait in {@link #propagate()} until it
	 *         converges.
	 * @see #getMaxIteration()
	 * @see #isConverged()
	 */
	public long getMaxTimeMillis() {
		return maxTimeMillis;
	}

	/**
	 * @param maxTimeMillis
	 *            : the maximum time (ms) to wait in {@link #propagate()} until
	 *            it converges.
	 * @see #getMaxIteration()
	 * @see #isConverged()
	 */
	public void setMaxTimeMillis(long maxTimeMillis) {
		this.maxTimeMillis = maxTimeMillis;
	}

	/**
	 * @return the maximum number of iterations to wait in {@link #propagate()}
	 *         until it converges.
	 * @see #getMaxTimeMillis()
	 * @see #isConverged()
	 */
	public int getMaxIteration() {
		return maxIteration;
	}

	/**
	 * @param maxIteration
	 *            : the maximum number of iterations to wait in
	 *            {@link #propagate()} until it converges.
	 * @see #getMaxTimeMillis()
	 * @see #isConverged()
	 */
	public void setMaxIteration(int maxIteration) {
		this.maxIteration = maxIteration;
	}

}
