package unbbayes.simulation.montecarlo.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * Starting a sampling module without choosing a network (#477). Monte Carlo, likelihood
 * weighting and Gibbs sampling all start through this controller.
 */
public class MCMainControllerTest {

	/** A controller whose file chooser is answered by the test. */
	private static class Answered extends MCMainController {
		int asked;

		Answered() {
			super(new MatrixMonteCarloSampling());
		}

		@Override
		protected boolean loadNet() {
			asked++;
			return false; // the user cancelled the file chooser (or loading failed)
		}
	}

	/** Cancelling the file chooser ends quietly: no exception, no parameter window. */
	@Test
	public void testCancelledFileChooserEndsQuietly() {
		Answered controller = new Answered();
		assertEquals("the user was asked for a network once", 1, controller.asked);
		assertNull(controller.getPn());
	}

	/** Starting the parameters without a network is still refused for API callers. */
	@Test(expected = IllegalStateException.class)
	public void testStartupWithoutNetworkIsRefused() {
		new MCMainController(new MatrixMonteCarloSampling(), false).startupParameters();
	}
}
