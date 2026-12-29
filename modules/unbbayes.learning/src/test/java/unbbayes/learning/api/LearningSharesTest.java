package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.actions.DataTable;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.api.LearningProgress.Part;
import unbbayes.learning.api.LearningResult.NoShares;

/** How sure each arc is: the shares, stopping early, and the facts in each resample (#3131). */
public class LearningSharesTest {

	private static LearningData chest;

	@BeforeClass
	public static void read() throws Exception {
		chest = LearningData.read(new File("examples/Chest_Clinic.txt"));
	}

	private static LearningResult learn(LearningRequest.Builder request) {
		return new LearningRun(request.build()).learn();
	}

	/** Learns, and calls the action when this many resamples are done. */
	private static LearningResult learn(LearningRequest.Builder request, int at, java.util.function.Consumer<LearningRun> action) {
		LearningRun run = new LearningRun(request.build());
		run.setListener(progress -> {
			if (progress.getResamples() > 0 && progress.getResamplesDone() == at) {
				action.accept(run);
			}
		});
		return run.learn();
	}

	private static String all(LearningResult result) {
		return result.getArcs() + " " + result.getLeftOut() + " " + result.getResamplesUsed();
	}

	private static LearningData counted(String text) throws Exception {
		File file = File.createTempFile("counts", ".csv");
		file.deleteOnExit();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return LearningData.from(file).countColumn("n").read();
	}

	@Test
	public void theArcsHaveSharesAndTheOthersAreLeftOut() {
		LearningResult plain = learn(LearningRequest.of(chest).resamples(0));
		LearningResult result = learn(LearningRequest.of(chest).resamples(40));
		assertEquals(40, result.getResamplesUsed());
		assertFalse(result.getNoShares().isPresent());
		assertEquals("resamples don't change the arcs", plain.getArcs().size(), result.getArcs().size());
		for (int i = 0; i < plain.getArcs().size(); i++) {
			LearnedArc without = plain.getArcs().get(i), with = result.getArcs().get(i);
			assertFalse(without.getStrength().isPresent());
			assertEquals(without.withStrength(with.getStrength()).toString(), with.toString());
			assertTrue(with.toString(), with.getStrength().getAsDouble() >= 0 && with.getStrength().getAsDouble() <= 1);
		}
		assertFalse(result.getLeftOut().isEmpty());
		double last = 1;
		for (LeftOutPair pair : result.getLeftOut()) {
			assertEquals(pair.toString(), null, LearnedArc.find(result.getArcs(), pair.getFrom(), pair.getTo()));
			assertTrue(pair.toString(), pair.getStrength() > 0 && pair.getStrength() <= last);
			last = pair.getStrength();
		}
		assertEquals("the same again", all(result), all(learn(LearningRequest.of(chest).resamples(40))));
	}

	/** Every method, as each has its own way to learn from the rows. */
	@Test
	public void everyMethodHasShares() {
		for (LearningMethod method : LearningMethod.values()) {
			LearningResult result = learn(LearningRequest.of(chest).method(method).resamples(4));
			assertEquals(method.name(), 4, result.getResamplesUsed() + result.getResamplesFailed());
			assertFalse(method.name(), result.getNoShares().isPresent());
			assertTrue(method.name(), result.getArcs().get(0).getStrength().isPresent());
		}
	}

	@Test
	public void aCountGivesTheSharesOfTheRowsWrittenOut() throws Exception {
		LearningData counted = LearningData.from(new File("examples/contact-lenses3.txt")).countColumn("tot").read();
		List<String[]> rows = new ArrayList<String[]>();
		for (int r = 0; r < counted.getRowCount(); r++) {
			String[] row = new String[counted.getNames().size()];
			for (int c = 0; c < row.length; c++) {
				row[c] = counted.getValue(r, counted.getNames().get(c)).get();
			}
			for (int i = 0; i < counted.getCount(r); i++) {
				rows.add(row);
			}
		}
		LearningData writtenOut = LearningData.of(new DataTable("t", counted.getNames(), rows), true);
		for (LearningMethod method : LearningMethod.values()) {
			assertEquals(method.name(), all(learn(LearningRequest.of(writtenOut).method(method).resamples(10))),
					all(learn(LearningRequest.of(counted).method(method).resamples(10))));
		}
	}

	/** Written out in full, this is 1 billion rows. */
	@Test
	public void aVeryLargeCountNeedsNoMemory() throws Exception {
		LearningData one = counted("a,b,n\nx,x,500000000\n");
		assertTrue(learn(LearningRequest.of(one).resamples(3)).getArcs().isEmpty());
		LearningData some = counted("a,b,n\nx,x,500000000\nx,y,100\ny,x,100\ny,y,499999800\n");
		for (LearningMethod method : LearningMethod.values()) {
			LearningResult result = learn(LearningRequest.of(some).method(method).resamples(3));
			assertEquals(method + " " + result.getFirstFailure(), 3, result.getResamplesUsed());
			assertEquals(method.name(), 1, result.getArcs().size());
			assertEquals(method.name(), 1, result.getArcs().get(0).getStrength().getAsDouble(), 0);
		}
		LearningData tooMany = counted("a,b,n\nx,x,900000000\ny,x,900000000\nx,y,900000000\n");
		try {
			learn(LearningRequest.of(tooMany));
			fail("2.7 billion cases can't be counted");
		} catch (LearningRefusedException e) {
			assertEquals(LearningProblem.Kind.TOO_MANY_CASES, e.getProblems().get(0).getKind());
		}
	}

	@Test
	public void afterAStopTheResultIsThatOfFewerResamples() {
		for (LearningMethod method : new LearningMethod[] { LearningMethod.GES, LearningMethod.AVERAGED_TABU }) {
			LearningResult stopped = learn(LearningRequest.of(chest).method(method).resamples(200), 120,
					LearningRun::stopAndKeep);
			assertEquals(120, stopped.getResamplesUsed());
			assertEquals(all(learn(LearningRequest.of(chest).method(method).resamples(120))), all(stopped));
		}
	}

	@Test
	public void aStopBeforeTheFirstResampleKeepsTheArcs() {
		for (LearningMethod method : LearningMethod.values()) {
			LearningRequest.Builder request = LearningRequest.of(chest).method(method).resamples(30);
			LearningRun early = new LearningRun(request.build());
			early.stopAndKeep();
			for (LearningResult result : Arrays.asList(early.learn(), learn(request, 0, LearningRun::stopAndKeep))) {
				if (method.isAveraged()) {
					assertEquals(method + ": the first one finishes", all(learn(request.resamples(1))), all(result));
				} else {
					assertEquals(method.name(), NoShares.STOPPED, result.getNoShares().get());
					assertEquals(learn(request.resamples(0)).getArcs().toString(), result.getArcs().toString());
					assertTrue(result.getLeftOut().isEmpty());
				}
			}
		}
	}

	@Test
	public void cancelWinsOverStop() {
		for (LearningMethod method : LearningMethod.values()) {
			for (int at : new int[] { 0, 2 }) {
				try {
					learn(LearningRequest.of(chest).method(method).resamples(5), at, run -> {
						run.stopAndKeep();
						run.cancel();
					});
				} catch (LearningCancelledException expected) {
					continue;
				}
				fail(method + " learned after cancel");
			}
		}
	}

	@Test
	public void anotherThreadCanStopIt() throws Exception {
		LearningRun run = new LearningRun(LearningRequest.of(chest).resamples(1000000).build());
		java.util.concurrent.CountDownLatch some = new java.util.concurrent.CountDownLatch(3);
		run.setListener(progress -> {
			if (progress.getResamplesDone() > 0) {
				some.countDown();
			}
		});
		Thread person = new Thread(() -> {
			try {
				some.await();
				run.stopAndKeep();
			} catch (InterruptedException e) {
				run.cancel();
			}
		});
		person.start();
		LearningResult result = run.learn();
		person.join();
		assertTrue(result.getResamplesUsed() >= 3 && result.getResamplesUsed() < 1000000);
	}

	@Test
	public void theResultSaysWhyThereAreNoShares() throws Exception {
		assertEquals(NoShares.NOT_ASKED_FOR, learn(LearningRequest.of(chest).resamples(0)).getNoShares().get());
		LearningData gaps = LearningData.read(new File("examples/contact-lenses_missing.txt"));
		LearningResult result = learn(LearningRequest.of(gaps));
		assertEquals(NoShares.GAPS, result.getNoShares().get());
		assertEquals(learn(LearningRequest.of(gaps).resamples(0)).getArcs().toString(), result.getArcs().toString());
	}

	/** The search refuses facts with a circle, so facts that change during the run make every resample fail. */
	@Test
	public void whenEveryResampleFailsTheArcsAreStillThere() {
		LearningRequest.Builder request = LearningRequest.of(chest).resamples(5);
		LearningResult result = learn(request, 0, LearningSharesTest::spoil);
		assertEquals(NoShares.ALL_FAILED, result.getNoShares().get());
		assertEquals(0, result.getResamplesUsed());
		assertEquals(5, result.getResamplesFailed());
		assertTrue(result.getFirstFailure().get(), result.getFirstFailure().get().startsWith("resample 1: "));
		assertEquals(learn(request.resamples(0)).getArcs().toString(), result.getArcs().toString());

		LearningResult some = learn(request.resamples(5), 3, LearningSharesTest::spoil);
		assertEquals(3, some.getResamplesUsed());
		assertEquals(2, some.getResamplesFailed());
		assertTrue(some.getArcs().get(0).getStrength().isPresent());
		try {
			learn(request.method(LearningMethod.AVERAGED_TABU), 0, LearningSharesTest::spoil);
			fail("there is nothing to average");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("resample 1: "));
		}
	}

	private static void spoil(LearningRun run) {
		run.getRequest().knowledge().require("Asia", "Fumante").require("Fumante", "Asia");
	}

	@Test
	public void theListenerHearsTheParts() {
		for (LearningMethod method : new LearningMethod[] { LearningMethod.GES, LearningMethod.AVERAGED_TABU }) {
			LearningRun run = new LearningRun(LearningRequest.of(chest).method(method).resamples(2).build());
			List<String> heard = new ArrayList<String>();
			run.setListener(new LearningListener() {
				@Override
				public void progress(LearningProgress progress) {
					heard.add(progress.toString());
				}

				@Override
				public void arcsFound(LearningResult result) {
					heard.add(result.getNoShares().get() + " " + result.getArcs().size());
				}
			});
			int arcs = run.learn().getArcs().size();
			assertEquals(method.isAveraged() ? Arrays.asList("DATA", "ARCS: 0 of 2", "ARCS: 1 of 2", "ARCS: 2 of 2")
					: Arrays.asList("DATA", "ARCS", "NOT_READY " + arcs, "SHARES: 0 of 2", "SHARES: 1 of 2", "SHARES: 2 of 2"),
					heard);
		}
	}

	/** Also one that looks like the run's own: a cancel, or nothing to count. */
	@Test
	public void anExceptionOfTheListenerEndsTheRun() {
		for (RuntimeException own : Arrays.asList(new IllegalStateException("mine"), new LearningCancelledException())) {
			for (int at : new int[] { 0, 1 }) {
				try {
					learn(LearningRequest.of(chest).resamples(3), at, run -> {
						run.stopAndKeep();
						throw own;
					});
				} catch (RuntimeException e) {
					assertSame(own, e);
					continue;
				}
				fail("the run went on");
			}
		}
	}

	/** The share of a required arc is 1 only if every resample has it. */
	@Test
	public void theFactsHoldInEveryResample() {
		StructureConstraints facts = new StructureConstraints().require("Asia", "Tuberculose").require("XRay", "Bronquite")
				.forbid("Cance", "Fumante").forbid("Dispneia", "Asia").forbid("Asia", "Dispneia");
		for (LearningMethod method : LearningMethod.values()) {
			if (!method.obeysKnowledge()) {
				continue;
			}
			LearningRequest.Builder request = LearningRequest.of(chest).method(method).resamples(15).knowledge(facts);
			if (method == LearningMethod.K2) {
				request.order(Arrays.asList("Asia", "Tuberculose", "Fumante", "Cance", "TbOrca", "XRay", "Bronquite",
						"Dispneia"));
			}
			LearningResult result = learn(request);
			int required = 0;
			for (LearnedArc arc : result.getArcs()) {
				assertFalse(method + " " + arc, arc.getFrom().equals("Cance") && arc.getTo().equals("Fumante"));
				if (arc.isRequired()) {
					required++;
					assertFalse(method + " " + arc, arc.isOpen());
					assertEquals(method + " " + arc, 1, arc.getStrength().getAsDouble(), 0);
				}
			}
			assertEquals(method.name(), 2, required);
			for (LeftOutPair pair : result.getLeftOut()) {
				List<String> both = Arrays.asList(pair.getFrom(), pair.getTo());
				assertFalse(method + ": both directions are ruled out", both.containsAll(Arrays.asList("Asia", "Dispneia")));
				assertFalse(method + " " + pair, both.equals(Arrays.asList("Cance", "Fumante")));
			}
		}
	}

	/** The data can't tell the direction of the only arc, so without the facts it is a coin toss. */
	@Test
	public void averagingObeysADirectionThatTheDataCantTell() {
		for (LearningMethod method : new LearningMethod[] { LearningMethod.AVERAGED_TABU,
				LearningMethod.AVERAGED_HILL_CLIMBING }) {
			for (String[] arc : new String[][] { { "Fumante", "Bronquite" }, { "Bronquite", "Fumante" } }) {
				for (StructureConstraints facts : Arrays.asList(new StructureConstraints().require(arc[0], arc[1]),
						new StructureConstraints().forbid(arc[1], arc[0]))) {
					List<LearnedArc> arcs = learn(LearningRequest.of(chest).variables(Arrays.asList(arc)).method(method)
							.resamples(9).knowledge(facts)).getArcs();
					assertEquals(1, arcs.size());
					assertEquals(arc[0], arcs.get(0).getFrom());
					assertFalse(arcs.get(0).isOpen());
				}
			}
		}
	}
}
