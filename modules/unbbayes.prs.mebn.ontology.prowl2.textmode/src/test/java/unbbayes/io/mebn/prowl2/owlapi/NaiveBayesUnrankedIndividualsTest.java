package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.prowl2.ssbn.owlapi.RandomEvidenceCSVGenerator;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.util.Debug;

/**
 * An individual whose findings contradict each other has no probability. {@link NaiveBayesHypothesisManagement} keeps it
 * in the ontology, outside the ranking, and names it. A probability that really is 0 is ranked and removed (#4240). Only
 * the ranking of the class in the evidence can remove an individual (#4253).
 * <p>
 * In the model, A1 always equals the target and A2 is always its opposite. So A1 = A2 is a contradiction, and A1 = false
 * with A2 = true makes the target's probability a real 0.
 */
public class NaiveBayesUnrankedIndividualsTest {

	/** Findings (A1, A2) that make the target certain. */
	private static final String SURE = "true\tfalse";
	/** Findings that make the target's probability a real 0. */
	private static final String ZERO = "false\ttrue";
	/** Findings that can't both be true. */
	private static final String CONTRADICTION = "true\ttrue";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File model;
	private File input;
	private File output;

	@Before
	public void setUp() throws Exception {
		model = write("model.net", model("1 0", "0 1", "0 1", "1 0"));
		output = new File(folder.getRoot(), "output.owl");
	}

	/** One individual of each kind, with place for one in the ranking. */
	@Test
	public void contradictionStaysAndRealZeroGoes() throws Exception {
		input = ontology("", "sure NEO", "zero NEO", "odd NEO");
		byte[] before = Files.readAllBytes(input.toPath());

		String message = run(1, 0f, ".*", row("odd", "NEO", CONTRADICTION), row("zero", "NEO", ZERO), row("sure", "NEO", SURE));

		assertEquals(names("sure", "odd"), individuals());
		assertTrue(message, message.contains("Individuals without a probability: 1."));
		assertTrue(message, message.contains("can't all be true:" + System.lineSeparator() + "  odd"));
		assertFalse(message, message.contains("zero"));
		assertFalse(message, message.contains("  sure"));
		assertArrayEquals("the input must not change", before, Files.readAllBytes(input.toPath()));
	}

	/** The contradictions take no place: the best two are still two ranked ones. The threshold doesn't remove them either. */
	@Test
	public void contradictionsTakeNoPlaceInTheRanking() throws Exception {
		input = ontology("", "sure1 NEO", "sure2 NEO", "zero NEO", "odd1 NEO", "odd2 NEO");

		String message = run(2, 0.5f, ".*", row("odd1", "NEO", CONTRADICTION), row("sure1", "NEO", SURE), row("zero", "NEO", ZERO),
				row("odd2", "NEO", "false\tfalse"), row("sure2", "NEO", SURE));

		assertEquals(names("sure1", "sure2", "odd1", "odd2"), individuals());
		assertTrue(message, message.contains("Individuals without a probability: 2."));
		assertTrue(message, message.contains("  odd1") && message.contains("  odd2"));
	}

	/** Satellite is above NEO and has a ranking of its own, which must not remove an individual of NEO that has no rank. */
	@Test
	public void aClassAboveDoesNotRemoveIt() throws Exception {
		input = ontology(":NEO rdfs:subClassOf :Satellite .", "sat Satellite", "satZero Satellite", "odd NEO");

		run(1, 0f, ".*", row("sat", "Satellite", SURE), row("satZero", "Satellite", ZERO), row("odd", "NEO", CONTRADICTION));

		assertEquals(names("sat", "odd"), individuals());
	}

	/** One ranked individual and one without a probability: nobody has to go. The run used to fail when nothing was removed. */
	@Test
	public void nothingToRemoveIsNoFailure() throws Exception {
		input = ontology("", "sure NEO", "odd NEO");
		String message = run(1, 0f, ".*", row("sure", "NEO", SURE), row("odd", "NEO", CONTRADICTION));
		assertEquals(names("sure", "odd"), individuals());
		assertTrue(message, message.contains("  odd"));
	}

	/** Without any probability the run stops, names the individuals and writes no file. */
	@Test
	public void nothingToRankStopsWithoutAFile() throws Exception {
		input = ontology("", "odd1 NEO", "odd2 NEO", "other MEO");
		try {
			// MEO isn't ranked here, so its probability doesn't count
			run(1, 0f, "NEO", row("odd1", "NEO", CONTRADICTION), row("odd2", "NEO", CONTRADICTION), row("other", "MEO", SURE));
			fail("The run must stop");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("No individual can be ranked"));
			assertTrue(e.getMessage(), e.getMessage().contains("  odd1") && e.getMessage().contains("  odd2"));
		}
		assertFalse("no file may be written", output.exists());
	}

	/** The run that stops doesn't touch an old output file, and says that it is old. */
	@Test
	public void theOldOutputFileIsCalledOld() throws Exception {
		input = ontology("", "odd NEO");
		write("output.owl", "old");
		try {
			run(1, 0f, ".*", row("odd", "NEO", CONTRADICTION));
			fail("The run must stop");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("The file that is there is from an earlier run."));
		}
		assertEquals("old", new String(Files.readAllBytes(output.toPath()), StandardCharsets.UTF_8));
	}

	/** Each class keeps its own best one. The class above doesn't remove the ranked individual of the class below. */
	@Test
	public void aClassAboveDoesNotRemoveARankedIndividual() throws Exception {
		input = ontology(":NEO rdfs:subClassOf :Satellite .", "sat Satellite", "satZero Satellite", "neo NEO", "neoZero NEO");
		String message = run(1, 0f, ".*", row("sat", "Satellite", SURE), row("satZero", "Satellite", ZERO), row("neo", "NEO", SURE),
				row("neoZero", "NEO", ZERO));
		assertEquals(names("sat", "neo"), individuals());
		assertEquals("", message);
	}

	/** An individual in two classes is judged only in the one that the evidence names. */
	@Test
	public void aSecondClassDoesNotRemoveARankedIndividual() throws Exception {
		input = ontology(":neo a :MEO .", "neo NEO", "neoZero NEO", "meo MEO");
		run(1, 0f, ".*", row("neo", "NEO", SURE), row("neoZero", "NEO", ZERO), row("meo", "MEO", SURE));
		assertEquals(names("neo", "meo"), individuals());
	}

	/** Nobody in NEO reaches the threshold, so all of them go, and the message names the class. The contradiction stays. */
	@Test
	public void aClassBelowTheThresholdBecomesEmpty() throws Exception {
		input = ontology("", "zero NEO", "zero2 NEO", "m MEO", "m0 MEO", "sat Satellite", "odd Satellite");
		String message = run(1, 0.5f, "NEO|MEO", row("zero", "NEO", ZERO), row("zero2", "NEO", ZERO), row("m", "MEO", SURE),
				row("m0", "MEO", ZERO), row("sat", "Satellite", ZERO), row("odd", "Satellite", CONTRADICTION));
		// Satellite isn't ranked, so its individuals stay, whatever their probability is
		assertEquals(names("m", "sat", "odd"), individuals());
		String line = System.lineSeparator();
		assertTrue(message, message.endsWith("Nobody in these classes reaches the threshold of 0.5, so all their individuals with a "
				+ "probability were removed:" + line + "  NEO" + line));
	}

	/** Nobody calculated anything for an individual without evidence: it stays and is named, if its class is ranked. */
	@Test
	public void withoutEvidenceItStaysAndIsNamed() throws Exception {
		input = ontology("", "sure NEO", "zero NEO", "missing NEO", "other MEO");
		String message = run(1, 0f, "NEO", row("sure", "NEO", SURE), row("zero", "NEO", ZERO));
		assertEquals(names("sure", "missing", "other"), individuals());
		String line = System.lineSeparator();
		assertEquals("Individuals without evidence: 1. Their class is ranked, but the evidence has no row for them. They stay in "
				+ "the ontology:" + line + "  missing" + line, message);
	}

	/** Two rows for one individual, a real 0 and a contradiction, in either order: it stays, as the message says. */
	@Test
	public void aContradictionInOneOfTwoRowsKeepsIt() throws Exception {
		input = ontology("", "sure NEO", "two NEO", "sure2 MEO");
		String zero = row("two", "NEO", ZERO);
		String contradiction = row("two", "MEO", CONTRADICTION);
		for (String[] rows : new String[][] { { zero, contradiction }, { contradiction, zero } }) {
			String message = run(1, 0f, ".*", row("sure", "NEO", SURE), row("sure2", "MEO", SURE), rows[0], rows[1]);
			assertEquals(names("sure", "sure2", "two"), individuals());
			assertTrue(message, message.contains("can't all be true:" + System.lineSeparator() + "  two"));
		}
	}

	/** An address without a name at its end is shown in full. */
	@Test
	public void anIndividualWithoutANameIsShownWithItsAddress() throws Exception {
		input = ontology("<http://example.org/x/5> a owl:NamedIndividual , :NEO .\n<http://example.org/x/6> a owl:NamedIndividual , :NEO .",
				"sure NEO");
		String message = run(1, 0f, ".*", row("sure", "NEO", SURE));
		String line = System.lineSeparator();
		assertTrue(message, message.contains("Individuals without evidence: 2."));
		assertTrue(message, message.endsWith(line + "  http://example.org/x/5" + line + "  http://example.org/x/6" + line));
	}

	/** There can be thousands without evidence: all of them stay and are counted, and the first 20 are named. */
	@Test
	public void onlyTwentyWithoutEvidenceAreNamed() throws Exception {
		String[] all = new String[23];
		all[0] = "sure NEO";
		for (int i = 1; i < all.length; i++) {
			all[i] = "missing" + (100 + i) + " NEO";
		}
		input = ontology("", all);
		String message = run(1, 0f, ".*", row("sure", "NEO", SURE));
		assertEquals(23, individuals().size());
		assertTrue(message, message.contains("Individuals without evidence: 22."));
		String line = System.lineSeparator();
		assertTrue(message, message.endsWith(line + "  missing120" + line + "  and 2 more" + line));
	}

	/** Very improbable findings are no contradiction: the individual has a probability and is ranked by it. */
	@Test
	public void improbableFindingsAreRanked() throws Exception {
		String tiny = "0.0000000000000000000000000000000000001";
		model = write("model.net", model("1 " + tiny, "1 " + tiny, "1 " + tiny, "1 " + tiny));
		input = ontology("", "rare NEO", "usual NEO");
		assertEquals("", run(2, 0.3f, ".*", row("rare", "NEO", CONTRADICTION), row("usual", "NEO", "false\tfalse")));
		assertEquals(names("rare", "usual"), individuals());
	}

	/**
	 * When there is no answer because the findings are too improbable for the numbers, the message doesn't call them a
	 * contradiction. The junction tree nearly always finds the answer in such a small model, so this only checks the text.
	 */
	@Test
	public void theMessageTellsTheTwoReasonsApart() {
		Map<String, ImpossibleEvidenceException> unranked = new LinkedHashMap<>();
		unranked.put("rare", new ImpossibleEvidenceException("", true));
		unranked.put("odd", new ImpossibleEvidenceException("", false));
		String line = System.lineSeparator();
		assertEquals("Individuals without a probability: 2." + line + "Their findings can't all be true:" + line + "  odd" + line
				+ "Their findings are too improbable to calculate with:" + line + "  rare",
				NaiveBayesHypothesisManagement.getInstance(null, null).describeUnrankedIndividuals(unranked));
	}

	/** Nothing is printed when every individual has a probability. */
	@Test
	public void noMessageWithoutContradictions() throws Exception {
		input = ontology("", "sure NEO", "zero NEO");
		assertEquals("", run(1, 0f, ".*", row("sure", "NEO", SURE), row("zero", "NEO", ZERO)));
		assertEquals(names("sure"), individuals());
	}

	/** Runs with these findings, with debug off, and returns what was printed on the error output. */
	private String run(int best, float threshold, String classes, String... rows) throws Exception {
		NaiveBayesHypothesisManagement manager = NaiveBayesHypothesisManagement.getInstance(model.getPath(), input.getPath(),
				output.getPath(), 1, best, classes, threshold);
		manager.setIndividualGenerator(new RandomEvidenceCSVGenerator() {
			@Override
			public void setInputSpecification(InputStream stream) throws IOException {
				stream.close(); // the findings are given: the ontology isn't read here
			}

			@Override
			public String call() {
				return "ID\tCLASS\tA1\tA2\n" + String.join("\n", rows) + "\n";
			}
		});
		PrintStream error = System.err;
		boolean debug = Debug.isDebugMode();
		ByteArrayOutputStream printed = new ByteArrayOutputStream();
		System.setErr(new PrintStream(printed, true, "UTF-8"));
		Debug.setDebug(false);
		try {
			manager.run();
		} finally {
			Debug.setDebug(debug);
			System.setErr(error);
		}
		// OWLAPI's logger prints notes of its own, once, in whichever test comes first
		return new String(printed.toByteArray(), StandardCharsets.UTF_8).replaceAll("(?m)^SLF4J:.*\\R", "");
	}

	private static String row(String id, String className, String findings) {
		return id + "\t" + className + "\t" + findings;
	}

	private static Set<String> names(String... names) {
		return new TreeSet<>(Arrays.asList(names));
	}

	/** The individuals of the ontology that was written. */
	private Set<String> individuals() {
		return NaiveBayesHypothesisManagement.getInstance(null, null).getOWLOntology(output.getPath()).individualsInSignature()
				.map(individual -> individual.getIRI().getFragment()).collect(Collectors.toCollection(TreeSet::new));
	}

	/** An ontology with the given individuals, each written as "name Class". */
	private File ontology(String axioms, String... individuals) throws IOException {
		StringBuilder text = new StringBuilder("@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
				+ "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n@prefix : <http://example.org/test#> .\n"
				+ "<http://example.org/test> a owl:Ontology .\n:Satellite a owl:Class .\n:NEO a owl:Class .\n:MEO a owl:Class .\n");
		text.append(axioms).append("\n");
		for (String individual : individuals) {
			String[] parts = individual.split(" ");
			text.append(":" + parts[0] + " a owl:NamedIndividual , :" + parts[1] + " .\n");
		}
		return write("input.owl", text.toString());
	}

	/** Root with two attributes. The four texts are the rows of A1 for Root = false and true, then those of A2. */
	private static String model(String a1False, String a1True, String a2False, String a2True) {
		String states = " { states = (\"false\" \"true\"); }\n";
		return "net { name = \"test\"; }\nnode Root" + states + "node A1" + states + "node A2" + states
				+ "potential (Root) { data = ( 0.6 0.4 ); }\n"
				+ "potential (A1 | Root) { data = (( " + a1False + " )( " + a1True + " )); }\n"
				+ "potential (A2 | Root) { data = (( " + a2False + " )( " + a2True + " )); }\n";
	}

	private File write(String name, String text) throws IOException {
		File file = new File(folder.getRoot(), name);
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}
}
