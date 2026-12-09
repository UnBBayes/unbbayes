package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTable;

/**
 * Phase 0 of the web platform design (issue #712, docs/design/web-platform.md, D8): with the
 * core's three shared static buffers turned off, sessions that compile and propagate different
 * networks on different threads at the same time get the same posteriors as when they run one
 * after another. The web service runs one executor per network, so this is the concurrency it
 * relies on.
 */
public class ConcurrentPropagationTest {

	private static final String[] NETWORKS = { "examples/bn/net/asia.net", "examples/bn/net/alarm.net",
			"examples/bn/net/Cardio7Final4.net", "examples/bn/net/Football.net" };
	private static final int SCENARIOS_PER_NETWORK = 6;
	private static final int REPEATS = 4;
	private static final int THREADS = 8;

	private final ActionRegistry actions = ActionRegistry.standard();

	private boolean temporaryClone;
	private boolean removedCellArray;
	private boolean absorbLists;

	/** Turns the three buffers off, as the service does at start-up. */
	@Before
	public void buffersOff() {
		temporaryClone = ProbabilisticTable.isToUseSingletonInstanceAsTemporaryClone();
		removedCellArray = PotentialTable.isToUseSingletonArrayOfRemovedCellInDataPT();
		absorbLists = JunctionTree.isToUseSingletonListsInAbsorb();
		ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(false);
		PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(false);
		JunctionTree.setToUseSingletonListsInAbsorb(false);
	}

	/** Puts the buffers back, so other tests run with the defaults. */
	@After
	public void restoreBuffers() {
		ProbabilisticTable.setToUseSingletonInstanceAsTemporaryClone(temporaryClone);
		PotentialTable.setToUseSingletonArrayOfRemovedCellInDataPT(removedCellArray);
		JunctionTree.setToUseSingletonListsInAbsorb(absorbLists);
	}

	/** One network and one evidence set. */
	private static final class Scenario {
		final String path;
		final JSONObject evidence;

		Scenario(String path, JSONObject evidence) {
			this.path = path;
			this.evidence = evidence;
		}

		@Override
		public String toString() {
			return path + " " + evidence;
		}
	}

	private JSONObject run(NetworkSession session, String action, JSONObject args) {
		ActionResult result = actions.run(session, action, args);
		if (!result.isOk()) {
			throw new IllegalStateException(action + " failed: " + result);
		}
		return result.getData();
	}

	/**
	 * Opens, compiles and queries the scenario in a session of its own; returns the posteriors
	 * and the probability of the evidence as text.
	 */
	private String posteriors(Scenario scenario) {
		NetworkSession session = new NetworkSession();
		run(session, "open_network", new JSONObject().put("path", new File(scenario.path).getAbsolutePath()));
		run(session, "compile", null);
		if (scenario.evidence.length() > 0) {
			run(session, "set_evidence", new JSONObject().put("evidence", scenario.evidence));
		}
		JSONObject query = run(session, "query", null);
		return query.getJSONArray("posteriors").toString() + " P(e)=" + query.get("probabilityOfEvidence");
	}

	/**
	 * Evidence sets picked with a fixed seed: one to three nodes, each set to a state that is
	 * likely enough a priori. A set that turns out impossible is left out.
	 */
	private List<Scenario> scenarios() {
		Random random = new Random(712);
		List<Scenario> scenarios = new ArrayList<Scenario>();
		for (String path : NETWORKS) {
			scenarios.add(new Scenario(path, new JSONObject()));
			NetworkSession session = new NetworkSession();
			run(session, "open_network", new JSONObject().put("path", new File(path).getAbsolutePath()));
			JSONArray priors = run(session, "query", null).getJSONArray("posteriors");
			int added = 0;
			for (int attempt = 0; added < SCENARIOS_PER_NETWORK - 1 && attempt < 100; attempt++) {
				Map<String, Object> evidence = new LinkedHashMap<String, Object>();
				int size = 1 + random.nextInt(3);
				while (evidence.size() < size) {
					JSONObject node = priors.getJSONObject(random.nextInt(priors.length()));
					JSONArray probabilities = node.getJSONArray("probabilities");
					int state = random.nextInt(probabilities.length());
					if (probabilities.getDouble(state) > 0.05) {
						evidence.put(node.getString("node"), node.getJSONArray("states").getString(state));
					}
				}
				Scenario scenario = new Scenario(path, new JSONObject(evidence));
				try {
					posteriors(scenario);
				} catch (IllegalStateException impossible) {
					continue;
				}
				scenarios.add(scenario);
				added++;
			}
		}
		return scenarios;
	}

	/** Parallel runs on different networks give the posteriors of sequential runs. */
	@Test(timeout = 300000)
	public void parallelPropagationMatchesSequential() throws Exception {
		List<Scenario> scenarios = scenarios();
		assertTrue("too few scenarios: " + scenarios.size(),
				scenarios.size() >= NETWORKS.length * (SCENARIOS_PER_NETWORK - 1));

		final Map<Scenario, String> expected = new LinkedHashMap<Scenario, String>();
		for (Scenario scenario : scenarios) {
			expected.put(scenario, posteriors(scenario));
		}

		List<Scenario> jobs = new ArrayList<Scenario>();
		for (int i = 0; i < REPEATS; i++) {
			jobs.addAll(scenarios);
		}
		Collections.shuffle(jobs, new Random(20261206));

		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		try {
			List<Future<String>> results = new ArrayList<Future<String>>();
			for (final Scenario job : jobs) {
				results.add(pool.submit(new Callable<String>() {
					public String call() {
						return posteriors(job);
					}
				}));
			}
			for (int i = 0; i < jobs.size(); i++) {
				assertEquals(jobs.get(i).toString(), expected.get(jobs.get(i)), results.get(i).get());
			}
		} finally {
			pool.shutdownNow();
			pool.awaitTermination(30, TimeUnit.SECONDS);
		}
	}
}
