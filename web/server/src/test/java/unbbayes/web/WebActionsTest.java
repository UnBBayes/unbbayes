package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.DataLearner;
import unbbayes.actions.LearningActions;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.web.network.NetworkService;

/** The web server offers no learning action unless the hosting turns it on (#2188). */
class WebActionsTest {

	/** A learner that does nothing: it only makes the learning actions exist. */
	private static final DataLearner NOOP = new DataLearner() {
		@Override
		public List<String> getAlgorithms() {
			return List.of("none");
		}

		@Override
		public Learned learn(unbbayes.actions.DataTable data, Request request, BooleanSupplier cancelled) {
			throw new UnsupportedOperationException();
		}

		@Override
		public JSONObject fit(ProbabilisticNetwork network, unbbayes.actions.DataTable data, double priorWeight,
				BooleanSupplier cancelled) {
			throw new UnsupportedOperationException();
		}
	};

	@Test
	void theLearningNamesAreTheCoresLearningActions() {
		// the list in WebActions must match what a learner on the class path would register
		Set<String> real = new HashSet<>();
		for (Action action : LearningActions.all(NOOP)) {
			real.add(action.getName());
		}
		assertEquals(real, WebActions.LEARNING);
	}

	@Test
	void off_byDefault_leavesOutLearningAndTheRefusedActions() {
		Set<String> removed = WebActions.removed(false);
		assertTrue(removed.containsAll(WebActions.LEARNING));
		assertTrue(removed.containsAll(NetworkService.REFUSED));
		// nothing of the kind is on by default in a test run, so the registry has none of them either
		assertFalse(learningEnabledByEnvironment(), "this test assumes the setting is not set in the environment");
		ActionRegistry registry = WebActions.registry();
		for (String name : WebActions.LEARNING) {
			assertNull(registry.get(name), name + " must not be offered by default");
		}
	}

	@Test
	void filter_removesTheLearningActionsFromARegistryThatHasThem_unlessOn() {
		ActionRegistry full = ActionRegistry.standard();
		for (Action action : LearningActions.all(NOOP)) {
			full.register(action);
		}
		for (String name : WebActions.LEARNING) {
			assertNotNull(full.get(name), "the starting registry must have " + name);
		}
		ActionRegistry off = WebActions.filter(full, false);
		for (String name : WebActions.LEARNING) {
			assertNull(off.get(name), name + " must be left out when learning is off");
		}
		ActionRegistry on = WebActions.filter(full, true);
		for (String name : WebActions.LEARNING) {
			assertNotNull(on.get(name), name + " must stay when learning is on");
		}
		for (String refused : NetworkService.REFUSED) {
			assertNull(off.get(refused), refused + " is refused when off");
			assertNull(on.get(refused), refused + " is refused when on");
		}
	}

	@Test
	void on_keepsLearningAndStillRefusesTheRefusedActions() {
		Set<String> removed = WebActions.removed(true);
		assertTrue(Collections_disjoint(removed, WebActions.LEARNING));
		assertTrue(removed.containsAll(NetworkService.REFUSED));
	}

	@Test
	void theSettingReadsOnTrueAndOne() {
		String old = System.getProperty("unbbayes.web.learning");
		try {
			for (String value : new String[] { "on", "ON", "true", "1" }) {
				System.setProperty("unbbayes.web.learning", value);
				assertTrue(WebActions.learningEnabled(), value);
			}
			for (String value : new String[] { "off", "", "no", "0" }) {
				System.setProperty("unbbayes.web.learning", value);
				assertFalse(WebActions.learningEnabled(), value);
			}
		} finally {
			if (old == null) {
				System.clearProperty("unbbayes.web.learning");
			} else {
				System.setProperty("unbbayes.web.learning", old);
			}
		}
		assertNotNull(WebActions.registry());
	}

	private static boolean learningEnabledByEnvironment() {
		String v = System.getenv("UNBBAYES_WEB_LEARNING");
		return v != null && !v.isBlank();
	}

	private static boolean Collections_disjoint(Set<String> a, Set<String> b) {
		return java.util.Collections.disjoint(a, b);
	}
}
