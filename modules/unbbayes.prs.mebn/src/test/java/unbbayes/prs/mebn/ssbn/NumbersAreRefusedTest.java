package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.bayesballalgorithm.BayesBallSSBNGenerator;
import unbbayes.prs.mebn.ssbn.giaalgorithm.ExplosiveSSBNGenerator;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/** No way of building networks takes a node that stands for a number as a node without states (#2595). */
public class NumbersAreRefusedTest {

	private static ResidentNode number(boolean withType) throws Exception {
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(
				new File("../../examples/mebn/VehicleIdentification/VehicleIdentification.ubf"));
		ResidentNode weather = mebn.getDomainResidentNode("Weather");
		weather.removeAllPossibleValues();
		if (withType) {
			weather.setNumber(new NodeNumber(NumericType.REAL));
		} else {
			weather.setNumberWithoutType(true);
		}
		return weather;
	}

	private static List<Query> questions(ResidentNode node) {
		return Collections.singletonList(new Query(node, new ArrayList<OVInstance>()));
	}

	private interface Ask {
		Object ask() throws Exception;
	}

	private static void refuses(String who, Ask ask) throws Exception {
		try {
			ask.ask();
		} catch (NumberNotAnsweredException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Weather") && !e.getMessage().contains("Exception"));
			return;
		}
		fail(who + " answers");
	}

	@Test
	public void everyGeneratorRefusesANumber() throws Exception {
		for (boolean withType : new boolean[] {true, false}) {
			List<Query> questions = questions(number(withType));
			LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
			parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
			LaskeySSBNGenerator laskey = new LaskeySSBNGenerator(parameters);
			laskey.setRunSanityCheck(false);
			if (!withType) { // the only one that can answer: NumberNetworkTest
				refuses("Laskey", () -> laskey.generateSSBN(questions, null));
			}
			refuses("Bayes ball", () -> new BayesBallSSBNGenerator().generateSSBN(questions, null));
			refuses("Explosive", () -> new ExplosiveSSBNGenerator().generateSSBN(questions, null));
			// stands for the generator of a plug-in that is older than numbers
			refuses("A plug-in", () -> new MEBNQueryService().generateSSBN(questions, null, new BayesBallSSBNGenerator() {
				@Override
				public SSBN generateSSBN(List<Query> queries, KnowledgeBase base) {
					return new SSBN();
				}
			}));
		}
	}

	/** A window offers to change the algorithm only if that can help (#4151). */
	@Test
	public void anotherAlgorithmHelpsOnlyIfEveryNumberHasAType() throws Exception {
		for (boolean withType : new boolean[] { true, false }) {
			try {
				NumberNotAnsweredException.check(number(withType).getMFrag().getMultiEntityBayesianNetwork());
				fail("not refused");
			} catch (NumberNotAnsweredException e) {
				assertEquals(withType, e.anotherAlgorithmCan());
			}
		}
	}

	@Test
	public void theWindowAndTheProgramSayWhy() throws Exception {
		ResidentNode weather = number(false);
		MultiEntityBayesianNetwork mebn = weather.getMFrag().getMultiEntityBayesianNetwork();
		refuses("The window", () -> new ModelController(mebn).query(questions(weather)));
		try {
			HeadlessMebn.checkEveryNodeHasStates(mebn);
			fail("a program gets an answer");
		} catch (HeadlessMebn.HeadlessMebnException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Weather") && !e.getMessage().contains("unfinished"));
		}
	}

	/** The body of a method that is declared like this, or null. */
	private static String body(String source, String declaration) {
		Matcher start = Pattern.compile("(?m)^\\s*public [^;{}/*]*" + declaration + "[^;{}]*\\{").matcher(source);
		if (!start.find()) {
			return null;
		}
		int depth = 1;
		int i = start.end();
		for (; i < source.length() && depth > 0; i++) {
			depth += source.charAt(i) == '{' ? 1 : source.charAt(i) == '}' ? -1 : 0;
		}
		return source.substring(start.end(), i);
	}

	/** Every plug-in in this repository: a new generator or file format that forgets numbers fails here. */
	@Test
	public void everyPlugInRefusesNumbersOrLeavesItToOneThatDoes() throws IOException {
		List<Path> sources;
		try (Stream<Path> all = Files.walk(new File("..").toPath())) {
			sources = all.filter(path -> path.toString().endsWith(".java") && path.toString().replace('\\', '/').contains("/src/main/"))
					.collect(Collectors.toList());
		}
		List<String> forgetful = new ArrayList<String>();
		int generators = 0;
		int savers = 0;
		for (Path path : sources) {
			String source = new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1);
			String name = path.getFileName().toString();
			String generate = body(source, "SSBN generateSSBN\\s*\\(List<Query>");
			if (generate != null) {
				generators++;
				// Laskey's checks while it starts, because the model comes from there
				// a plug-in that hands the question to another generator has to refuse it first, because Laskey's answers
				String handsOn = path.toString().replace('\\', '/').contains("/unbbayes.prs.mebn/src/") ? "enerateSSBN(" : "super.generateSSBN(";
				if (!generate.contains("NumberNotAnsweredException.check(") && !generate.contains(handsOn)
						&& !name.equals("LaskeySSBNGenerator.java")) {
					forgetful.add(name);
				}
			}
			String save = body(source, "void saveMebn\\s*\\(File");
			if (save != null) {
				savers++;
				// UbfIO keeps numbers, and the other two write the .owl file beside its .ubf
				if (!save.contains("refuseNumbers(") && !name.matches("(UbfIO|PrOwlIO|SaverPrOwlIO)\\.java")) {
					forgetful.add(name);
				}
			}
		}
		assertEquals(Collections.emptyList(), forgetful);
		assertTrue("found " + generators + " and " + savers, generators >= 9 && savers >= 8);
	}

	@Test
	public void theOwlFileAloneIsNotSaved() throws Exception {
		File file = File.createTempFile("number", ".owl");
		assertTrue(file.delete());
		try {
			new unbbayes.io.mebn.PrOwlIO().save(file, number(true).getMFrag().getMultiEntityBayesianNetwork());
			fail("the type is lost");
		} catch (unbbayes.io.SaveRefusedException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Weather"));
			// what Save as offers
			assertEquals(unbbayes.io.mebn.UbfIO.class, e.getFormatThatKeeps());
		}
		assertFalse(file.exists());
	}
}
