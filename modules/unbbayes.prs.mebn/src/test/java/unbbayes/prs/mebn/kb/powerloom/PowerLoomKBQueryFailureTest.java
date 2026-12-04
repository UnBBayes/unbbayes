package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.prs.mebn.kb.KnowledgeBaseQueryException;
import unbbayes.prs.mebn.kb.SearchResult;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * PowerLoom query failures are reported as {@link KnowledgeBaseQueryException}, not as an empty
 * result, and the number of attempts can be set down to a single attempt (#340).
 */
public class PowerLoomKBQueryFailureTest {

	private static MultiEntityBayesianNetwork mebn;

	@BeforeClass
	public static void loadModel() throws Exception {
		ResourceBundle files = unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.prs.mebn.resources.ResourceFiles.class.getName());
		mebn = UbfIO.getInstance().loadMebn(new File(files.getString("UnBBayesUBF")));
	}

	private static PowerLoomKB singleAttemptKB() {
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		kb.setMaximumQueryAttemptCount(0); // one attempt, no retries
		kb.setMaximumQueryAttemptWaitTime(0);
		return kb;
	}

	@Test
	public void attemptCountZeroMeansOneAttemptThenAnException() {
		PowerLoomKB kb = singleAttemptKB();
		final AtomicInteger calls = new AtomicInteger();
		final RuntimeException failure = new RuntimeException("reasoner error");
		try {
			kb.query("(retrieve all (?x Foo))", new PowerLoomKB.PowerLoomCall<Object>() {
				public Object call() {
					calls.incrementAndGet();
					throw failure;
				}
			});
			fail("a failed query returned");
		} catch (KnowledgeBaseQueryException expected) {
			assertSame(failure, expected.getCause());
			assertEquals("(retrieve all (?x Foo))", expected.getQuery());
		}
		assertEquals(1, calls.get());
	}

	@Test
	public void failedAttemptsAreRetriedUpToTheCount() {
		PowerLoomKB kb = singleAttemptKB();
		kb.setMaximumQueryAttemptCount(3);
		final AtomicInteger calls = new AtomicInteger();
		String result = kb.query("q", new PowerLoomKB.PowerLoomCall<String>() {
			public String call() {
				if (calls.incrementAndGet() < 3) {
					throw new IllegalStateException("transient");
				}
				return "ok";
			}
		});
		assertEquals("ok", result);
		assertEquals(3, calls.get());
	}

	@Test
	public void malformedCommandIsAnError() {
		try {
			singleAttemptKB().executeCommand("(retrieve all (?x");
			fail("a malformed command returned");
		} catch (KnowledgeBaseQueryException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("(retrieve all (?x"));
		}
	}

	/** A search on a knowledge base that lacks the model's definitions is an error, not "no entities". */
	@Test
	public void searchAgainstUndefinedRelationsIsAnError() {
		PowerLoomKB kb = singleAttemptKB(); // no generative module: StarshipZone is unknown
		Type type = mebn.getTypeContainer().getType("Starship_label");
		MFrag mFrag = mebn.getMFragByName("Starship_MFrag");
		List<OVInstance> ovInstances = new ArrayList<OVInstance>();
		ovInstances.add(OVInstance.getInstance(new OrdinaryVariable("st", type, mFrag),
				LiteralEntityInstance.getInstance("ST4", type)));
		ContextNode contextNode = mFrag.getContextNodeByName("CX11");
		try {
			SearchResult result = kb.evaluateSearchContextNodeFormula(contextNode, ovInstances);
			fail("got a result: " + result);
		} catch (KnowledgeBaseQueryException expected) {
			assertNotNull(expected.getQuery());
		}
	}
}
