package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

/**
 * The Portuguese tasks of the assistant evaluation (#1058): the task file has them, the assistant
 * runs in Portuguese for them, and the graders read Portuguese answers (verdicts, the finding
 * that mattered most, decimal commas). Scripted, no model.
 */
public class EvalPortugueseTest {

	private static final JSONObject ASIA_NAMES = new JSONObject()
			.put("S", new org.json.JSONArray().put("fum"))
			.put("X", new org.json.JSONArray().put("raio-x").put("raio x").put("raios-x").put("radiografia"))
			.put("D", new org.json.JSONArray().put("dispn"));

	/** At least 10 Portuguese tasks, across the kinds a beta reports per language. */
	@Test
	public void taskFileHasPortugueseTasks() throws Exception {
		Map<String, Integer> kinds = new HashMap<String, Integer>();
		int pt = 0;
		for (JSONObject t : EvalRunner.list(EvalRunner.tasks())) {
			if ("pt".equals(t.optString("locale"))) {
				pt++;
				assertTrue(t.getString("id"), t.getString("id").startsWith("pt-"));
				Integer n = kinds.get(t.getString("kind"));
				kinds.put(t.getString("kind"), n == null ? 1 : n + 1);
			}
		}
		assertTrue("Portuguese tasks: " + pt, pt >= 10);
		for (String kind : new String[] { "number", "dsep", "explain", "show" }) {
			assertTrue(kind + ": " + kinds, kinds.containsKey(kind));
		}
	}

	/** The task's locale field sets the assistant's language; no field means English. */
	@Test
	public void localeComesFromTheTask() {
		assertEquals("pt", EvalRunner.locale(new JSONObject().put("locale", "pt")).getLanguage());
		assertEquals(Locale.ENGLISH, EvalRunner.locale(new JSONObject()));
		assertEquals(Locale.ENGLISH, EvalRunner.locale(new JSONObject().put("locale", " ")));
		// the system prompt then asks for answers in Portuguese
		assertTrue(Assistant.systemPrompt(EvalRunner.locale(new JSONObject().put("locale", "pt"))).contains("Portuguese"));
	}

	/** A leading sim or não decides, as yes or no does. */
	@Test
	public void portugueseLeadingVerdicts() {
		assertEquals(Boolean.TRUE, EvalGrader.verdict("**Sim.** A e S são independentes."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Não. Depois de observar E, A e S ficam dependentes."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Nao, eles se tornam dependentes."));
	}

	/** Without a leading answer, the first verdict word decides, in Portuguese too. */
	@Test
	public void portugueseVerdictWords() {
		assertEquals(Boolean.TRUE, EvalGrader.verdict("Pelo grafo, L e B são independentes dado S."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Dado E, A e S não são independentes."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Eles não são mais independentes: E é um colisor."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Observar E torna A e S dependentes."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("A e S deixam de ser independentes quando E é observado."));
		assertEquals(Boolean.TRUE, EvalGrader.verdict("Estão d-separados por S."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("Ficam d-conectados por E."));
		// "independentes" contains "dependentes": it must still read as independent
		assertEquals(Boolean.TRUE, EvalGrader.verdict("Os dois são independentes."));
		assertNull(EvalGrader.verdict("Depende do caso."));
	}

	/** The finding named next to "mais", "maior" or "principal" is the one that mattered most. */
	@Test
	public void portugueseBiggestMover() {
		assertEquals("X", EvalGrader.biggestNamed("O raio-X alterado foi o achado que mais aumentou a chance.", ASIA_NAMES));
		assertEquals("S", EvalGrader.biggestNamed("O maior efeito veio do fumo; a dispneia pesou pouco.", ASIA_NAMES));
		assertEquals("D", EvalGrader.biggestNamed("A dispneia é o principal fator aqui.", ASIA_NAMES));
		assertEquals("X", EvalGrader.biggestNamed("O raio-X pesou mais.", ASIA_NAMES)); // #4386
	}

	/** A negated finding is not the one named: "não o raio-X", "em vez do fumo". */
	@Test
	public void portugueseNegation() {
		assertEquals("S", EvalGrader.biggestNamed("O fumo, e não o raio-X, foi o que mais aumentou.", ASIA_NAMES));
		assertEquals("X", EvalGrader.biggestNamed("Mais do que o fumo, pesou o raio-X.", ASIA_NAMES));
		// "que o fumo" is not a negation: "mostra que o fumo aumentou mais"
		assertEquals("S", EvalGrader.biggestNamed("A conta mostra que o fumo aumentou mais a chance.", ASIA_NAMES));
	}

	/** A probability with a decimal comma, or as a percentage with a comma, counts as stated. */
	@Test
	public void portugueseNumbers() {
		assertTrue(EvalGrader.statesProbability("A probabilidade é de 0,4888.", 0.4888));
		assertTrue(EvalGrader.statesProbability("Cerca de 48,9%.", 0.4888));
		assertTrue(NumberCheck.unsupported("Cerca de 48,9%.", java.util.Collections.singletonList("0.48882")).isEmpty());
	}

	/** The English grading is unchanged by the Portuguese words. */
	@Test
	public void englishStillGradedTheSame() {
		assertEquals(Boolean.TRUE, EvalGrader.verdict("Yes, they are independent."));
		assertEquals(Boolean.FALSE, EvalGrader.verdict("They are not independent once E is observed."));
		JSONObject en = new JSONObject().put("S", new org.json.JSONArray().put("smok"))
				.put("X", new org.json.JSONArray().put("x-ray"));
		assertEquals("S", EvalGrader.biggestNamed("Smoking, not the X-ray, raised it most.", en));
	}
}
