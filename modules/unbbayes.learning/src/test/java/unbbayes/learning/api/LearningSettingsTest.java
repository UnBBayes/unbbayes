package unbbayes.learning.api;

import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Random;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.StructureConstraints;

public class LearningSettingsTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theChoicesComeBackAsTheyWere() throws Exception {
		LearningData data = data("a b c d", "x x x x", "y y y y", "x y ? y");
		LearningRequest made = LearningRequest.of(data).variables(Arrays.asList("a", "b", "c"))
				.method(LearningMethod.TABU).score(LearningScore.values()[1]).equivalentRows(2.5).mostParents(3)
				.mostParents("b", 1).tabuLength(7).stepsWithoutGain(9).seed(-4L)
				.knowledge(new StructureConstraints().require("a", "b").forbid("c", "a").comesBefore("b", "c")
						.addTier(Arrays.asList("a")).addTier(Arrays.asList("b", "c")))
				.build();

		LearningSettings read = saved(made);
		LearningRequest again = read.on(data);

		assertEquals("rows.txt", read.getDataName());
		assertEquals("2.0.0", read.getVersion());
		assertTrue(read.hasRowsOf(data));
		assertEquals(made.getVariables(), again.getVariables());
		assertEquals(made.getMethod(), again.getMethod());
		for (LearningSetting setting : LearningSetting.values()) {
			assertEquals(setting.name(), made.isSet(setting), again.isSet(setting));
		}
		assertEquals(made.getScore(), again.getScore());
		assertEquals(2.5, again.getEquivalentRows(), 0);
		assertEquals(3, again.getMostParents("a"));
		assertEquals(1, again.getMostParents("b"));
		assertEquals(7, again.getTabuLength());
		assertEquals(9, again.getStepsWithoutGain());
		assertEquals(-4L, again.getSeed());
		assertEquals(made.getKnowledge().toString(), again.getKnowledge().toString());
		assertTrue(again.getKnowledge().isBefore("b", "c"));
	}

	@Test
	public void theSeparatorDoesNotChangeTheFingerprintAndTheOrderOfTheRowsDoes() throws Exception {
		String fingerprint = data("a b", "x x", "y y").getFingerprint();

		assertEquals(64, fingerprint.length());
		assertEquals(fingerprint, data("a,b", "x,x", "y,y").getFingerprint());
		assertFalse(fingerprint.equals(data("a b", "y y", "x x").getFingerprint()));
		assertFalse(fingerprint.equals(data("a b", "x x", "y ?").getFingerprint()));
	}

	@Test
	public void otherRowsAreSeenAndAMissingColumnIsNamed() throws Exception {
		LearningSettings read = saved(LearningRequest.of(data("a b", "x x", "y y")).build());

		assertFalse(read.hasRowsOf(data("a b", "x y", "y y")));
		try {
			read.on(data("a c", "x x", "y y"));
			fail("there is no column b");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().endsWith("b"));
		}
	}

	@Test
	public void anEmptyTierAndALeftOutColumnInTheOrderLoseNothing() throws Exception {
		LearningData data = data("a b c", "x x x", "y y y");
		LearningRequest made = LearningRequest.of(data).variables(Arrays.asList("a", "b"))
				.order(Arrays.asList("c", "b", "a"))
				.knowledge(new StructureConstraints().addTier(Arrays.<String>asList()).addTier(Arrays.asList("a")))
				.build();

		LearningRequest again = saved(made).on(data("a b", "x x", "y y"));

		assertEquals(Arrays.asList("b", "a"), again.getOrder());
		assertEquals(Arrays.asList(Arrays.asList("a")), again.getKnowledge().getTiers());
	}

	@Test
	public void aSavedFileHasTheUsualPermissionsAndKeepsThoseItHad() throws Exception {
		assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
		LearningRequest request = LearningRequest.of(data("a b", "x x", "y y")).build();
		Path file = folder.getRoot().toPath().resolve("new" + LearningSettings.EXTENSION);
		Path usual = Files.createFile(folder.getRoot().toPath().resolve("usual"));

		LearningSettings.write(file.toFile(), request, "rows.txt", "2.0.0");
		assertEquals(Files.getPosixFilePermissions(usual), Files.getPosixFilePermissions(file));

		Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-rw-r--"));
		LearningSettings.write(file.toFile(), request, "rows.txt", "2.0.0");
		assertEquals(PosixFilePermissions.fromString("rw-rw-r--"), Files.getPosixFilePermissions(file));
	}

	@Test(expected = IOException.class)
	public void aFileThatWasCutIsRefused() throws Exception {
		File file = folder.newFile("cut" + LearningSettings.EXTENSION);
		LearningSettings.write(file, LearningRequest.of(data("a b", "x x", "y y")).build(), "rows.txt", "2.0.0");
		byte[] whole = Files.readAllBytes(file.toPath());
		Files.write(file.toPath(), Arrays.copyOf(whole, whole.length - 10));
		LearningSettings.read(file);
	}

	@Test(expected = IOException.class)
	public void anotherTextFileIsNotASettingsFile() throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), Arrays.asList("a b", "x x"), StandardCharsets.UTF_8);
		LearningSettings.read(file);
	}

	private LearningSettings saved(LearningRequest request) throws IOException {
		File file = folder.newFile("c" + System.nanoTime() + LearningSettings.EXTENSION);
		LearningSettings.write(file, request, "rows.txt", "2.0.0");
		return LearningSettings.read(file);
	}

	@Test
	public void theReadingOptionsComeBack() throws Exception {
		File rows = folder.newFile("r.txt");
		Files.write(rows.toPath(), Arrays.asList("x;x;2", "y;NA;1", "x;y;3"), StandardCharsets.UTF_8);
		LearningData data = LearningData.from(rows).separator(';').firstRowHasNames(false).missing("NA")
				.countColumn("V3").read();
		File file = folder.newFile("s" + System.nanoTime() + LearningSettings.EXTENSION);
		LearningSettings.write(file, LearningRequest.of(data).build(), "r.txt", "2.0.0");

		LearningSettings read = LearningSettings.read(file);
		LearningData again = read.reader(rows).read();

		assertTrue(read.hasRowsOf(again));
		assertEquals(data.getNames(), again.getNames());
		assertEquals(data.getCaseCount(), again.getCaseCount());
	}

	@Test
	public void theChangesOfReviewAreMadeAgain() throws Exception {
		LearningData data = data("a b c", "x x x", "x x x", "y y y", "y y y", "x x y", "y y x");
		LearningRequest made = LearningRequest.of(data).resamples(0).build();
		ReviewModel review = new ReviewModel(new LearningRun(made).learn());
		List<LearnedArc> learned = review.getArcs();
		assertFalse("something to change", learned.isEmpty());
		LearnedArc first = learned.get(0);
		assertFalse(review.remove(first.getFrom(), first.getTo()).isPresent());
		assertFalse(review.add(first.getTo(), first.getFrom()).isPresent());
		File file = folder.newFile("s" + System.nanoTime() + LearningSettings.EXTENSION);
		LearningSettings.write(file, made, "rows.txt", "2.0.0", review);

		LearningSettings read = LearningSettings.read(file);
		ReviewModel again = new ReviewModel(new LearningRun(read.on(data)).learn());

		assertTrue(read.changeAgain(again).isEmpty());
		assertEquals(review.getArcs().toString(), again.getArcs().toString());
		assertFalse("the version is set by the build", LearningSettings.currentVersion().startsWith("$"));
		assertFalse(LearningSettings.currentVersion().isEmpty());
	}

	/** Random changes, also turning back and undo, come back as the same network. */
	@Test
	public void anyChangesOfReviewGiveTheSameNetworkAgain() throws Exception {
		Random random = new Random(1);
		String[] rows = new String[60];
		for (int i = 0; i < rows.length; i++) {
			int a = random.nextInt(2);
			int b = random.nextInt(4) == 0 ? 1 - a : a;
			int c = random.nextInt(4) == 0 ? 1 - b : b;
			int d = random.nextInt(4) == 0 ? 1 - c : c;
			rows[i] = a + " " + b + " " + c + " " + d;
		}
		List<String> lines = new ArrayList<String>(Arrays.asList("a b c d"));
		lines.addAll(Arrays.asList(rows));
		LearningData data = data(lines.toArray(new String[0]));
		LearningRequest made = LearningRequest.of(data).resamples(20).build();
		LearningResult result = new LearningRun(made).learn();
		File file = folder.newFile("s" + System.nanoTime() + LearningSettings.EXTENSION);
		for (int sequence = 0; sequence < 200; sequence++) {
			ReviewModel review = new ReviewModel(result);
			for (int step = 0; step < 6; step++) {
				int one = random.nextInt(4);
				String from = made.getVariables().get(one);
				String to = made.getVariables().get((one + 1 + random.nextInt(3)) % 4);
				switch (random.nextInt(6)) {
				case 0:
					review.leaveOutBelow(random.nextDouble());
					break;
				case 1:
					review.useDirectionsThatFit();
					break;
				case 2:
					review.undo();
					break;
				case 3:
					if (review.getArcs().stream().anyMatch(arc -> Arrays.asList(arc.getFrom(), arc.getTo()).containsAll(Arrays.asList(from, to)))) {
						review.remove(from, to);
					}
					break;
				default:
					review.add(from, to);
				}
			}
			LearningSettings.write(file, made, "rows.txt", "2.0.0", review);
			ReviewModel again = new ReviewModel(result);

			assertTrue(LearningSettings.read(file).changeAgain(again).isEmpty());
			assertEquals("sequence " + sequence, review.getArcs().toString(), again.getArcs().toString());
		}
	}

	private LearningData data(String... lines) throws IOException {
		File file = folder.newFile("d" + System.nanoTime() + ".txt");
		Files.write(file.toPath(), Arrays.asList(lines), StandardCharsets.UTF_8);
		return LearningData.read(file);
	}
}
