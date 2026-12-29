package unbbayes.learning.mebn.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.swing.Timer;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.learning.mebn.gui.AskProgram.Reply;

/**
 * The questions to both models on the page <i>Ask</i> of a check (#3024): those of the report, with the answers it has, and the user's own. The page can be
 * built again at any time and shows the same. The program works on one question at a time. It only reads; every number is the program's. Swing thread only.
 */
final class AskBothModel {

	/** Why a model has no answer. */
	static final class Failure {
		final String code, message;

		private Failure(JSONObject error) {
			code = error.optString("code");
			message = error.optString("message");
		}

		private static boolean isTimeout(Failure f) {
			return f != null && f.code.equals("TIMEOUT");
		}
	}

	/** The answers of the two models to one question, or why one of them has none. */
	static final class Answers {
		/** The original's states, in its order; empty when a model failed. */
		final List<String> states = new ArrayList<String>();
		final List<Double> original = new ArrayList<Double>(), learned = new ArrayList<Double>();
		/** How far apart the answers are, or null when a model failed. */
		final Double apart;
		/** Null for a model that answered. */
		final Failure originalFailure, learnedFailure;
		/** MEBN's words when it left something out and the model's answer can be wrong, else null (#4178). */
		final String originalLeftOut, learnedLeftOut;

		/** @param a as {@code ask-both} writes it (docs/ask-both.md) */
		private Answers(JSONObject a) {
			JSONObject errors = a.optJSONObject("error");
			originalFailure = errors == null || !errors.has("original") ? null : new Failure(errors.getJSONObject("original"));
			learnedFailure = errors == null || !errors.has("learned") ? null : new Failure(errors.getJSONObject("learned"));
			JSONObject leftOut = a.optJSONObject("left_out");
			originalLeftOut = leftOut == null ? null : leftOut.optString("original", null);
			learnedLeftOut = leftOut == null ? null : leftOut.optString("learned", null);
			apart = errors == null ? (Double) a.getDouble("tv") : null;
			if (errors == null) {
				JSONArray names = a.getJSONArray("states"), one = a.getJSONArray("original"), other = a.getJSONArray("learned");
				if (one.length() != names.length() || other.length() != names.length()) {
					throw new JSONException("an answer has another number of values than of states");
				}
				for (int i = 0; i < names.length(); i++) {
					states.add(names.getString(i));
					original.add(one.getDouble(i));
					learned.add(other.getDouble(i));
				}
			}
		}

		boolean isFailed() {
			return apart == null;
		}

		private boolean ranOutOfTime() {
			return Failure.isTimeout(originalFailure) || Failure.isTimeout(learnedFailure);
		}

		/** @return the answers of a question of report.json, or null when it doesn't have them. @param mapped the learned state's number in the original's words */
		private static Answers ofReport(JSONObject row, JSONObject mapped) {
			JSONObject one = row.getJSONObject("original"), other = row.getJSONObject("learned"), errors = new JSONObject();
			for (JSONObject side : new JSONObject[] { one, other }) {
				if (side.has("error")) {
					errors.put(side == one ? "original" : "learned", side.getJSONObject("error"));
				}
			}
			if (errors.length() > 0) {
				return new Answers(new JSONObject().put("error", errors));
			}
			if (row.isNull("tv")) {
				return null; // the two have different states; Compare says so
			}
			Map<String, Double> learned = new TreeMap<String, Double>();
			for (int i = 0; i < other.getJSONArray("states").length(); i++) {
				String state = other.getJSONArray("states").getString(i);
				String number = state.substring(state.lastIndexOf("_s") + 2);
				learned.put(mapped != null && mapped.has(number) ? mapped.getString(number) : state, other.getJSONArray("marginals").getDouble(i));
			}
			JSONArray all = new JSONArray();
			for (Object state : one.getJSONArray("states")) {
				Double p = learned.remove(state);
				all.put(p == null ? 0 : p); // a state that was never drawn: the learned model doesn't have it
			}
			JSONObject leftOut = new JSONObject().putOpt("original", one.opt("left_out")).putOpt("learned", other.opt("left_out"));
			return !learned.isEmpty() ? null
					: new Answers(new JSONObject().put("left_out", leftOut).put("states", one.getJSONArray("states")).put("original", one.getJSONArray("marginals")).put("learned", all).put("tv", row.getDouble("tv")));
		}
	}

	/** One question. */
	static final class Question {
		final String node, thing;
		/** The answers when only the links are known; null before they were asked for. */
		private Answers alone;
		/** What was known the second time, as attribute, thing and value; null before it was asked. */
		private List<String[]> values;
		/** The answers then; null before, and when nothing was known. */
		private Answers known;
		/** Why the program ended without any answer, or null. */
		private Reply failed;

		private Question(String node, String thing) {
			this.node = node;
			this.thing = thing;
		}

		Answers getAlone() {
			return alone;
		}

		List<String[]> getValues() {
			return values;
		}

		Answers getKnown() {
			return known;
		}

		Reply getFailed() {
			return failed;
		}

		/** @return whether the program has answered it with the values that are known */
		boolean isAsked() {
			return values != null;
		}

		/** @return whether a model ran out of time: on a computer that is less busy, another try can work */
		private boolean ranOutOfTime() {
			return alone != null && alone.ranOutOfTime() || known != null && known.ranOutOfTime();
		}
	}

	private final List<Question> questions = new ArrayList<Question>();
	/** The attributes that can be asked about, each with the things it belongs to in the population's order. */
	private final Map<String, List<String>> things = new TreeMap<String, List<String>>();
	private final AskBothProgram program;
	private AskModel.Listener listener;
	private Question chosen, working;
	private Runnable cancel;
	private int seconds;
	private final Timer clock = new Timer(1000, new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			seconds++;
			listener.tick();
		}
	});

	/** @param report report.json; @param mapping mapping.json; @param given the {@code links} of queries.json: what the population gave */
	AskBothModel(JSONObject report, JSONObject mapping, JSONArray given, AskBothProgram program) {
		this.program = program;
		if (!CompareResults.FORMAT.equals(report.optString("schema"))) {
			throw new JSONException("not a " + CompareResults.FORMAT + " file: " + report.optString("schema"));
		}
		Map<String, TreeMap<Integer, String>> of = new LinkedHashMap<String, TreeMap<Integer, String>>();
		JSONObject entities = mapping.getJSONObject("entities"), attributes = mapping.getJSONObject("attributes");
		for (String name : entities.keySet()) {
			JSONArray place = entities.getJSONArray(name);
			if (!of.containsKey(place.getString(0))) {
				of.put(place.getString(0), new TreeMap<Integer, String>());
			}
			of.get(place.getString(0)).put(place.getInt(1), name);
		}
		Map<String, JSONObject> states = new TreeMap<String, JSONObject>();
		for (String column : attributes.keySet()) {
			JSONObject a = attributes.getJSONObject(column);
			states.put(a.getString("resident"), a.getJSONObject("states"));
			if (of.containsKey(HeldOutResults.tableOf(column))) { // an attribute of several things at once isn't asked about
				things.put(a.getString("resident"), new ArrayList<String>(of.get(HeldOutResults.tableOf(column)).values()));
			}
		}
		for (JSONObject g : TablesCheck.objects(given)) { // only the original would be told such a value, so the program refuses to ask about it
			if (g.getJSONArray("arguments").length() == 1 && things.containsKey(g.getString("node"))) {
				things.get(g.getString("node")).remove(g.getJSONArray("arguments").getString(0));
			}
		}
		things.values().removeAll(Collections.singleton(Collections.emptyList()));
		JSONObject asked = report.getJSONObject("queries");
		for (String id : new TreeSet<String>(asked.keySet())) {
			JSONObject row = asked.getJSONObject(id), question = row.getJSONObject("question");
			if (question.getJSONArray("arguments").length() == 1) {
				String thing = question.getJSONArray("arguments").getString(0);
				Question q = new Question(question.getString("node"), thing.substring(thing.indexOf(':') + 1)); // the sampler writes 0:o195
				q.alone = Answers.ofReport(row, states.get(q.node));
				questions.add(q);
			}
		}
		Collections.sort(questions, new Comparator<Question>() { // the farthest apart first, as in Compare
			public int compare(Question a, Question b) {
				return Double.compare(apart(b), apart(a));
			}

			private double apart(Question q) {
				return q.alone == null || q.alone.isFailed() ? -1 : q.alone.apart;
			}
		});
		chosen = questions.isEmpty() ? null : questions.get(0);
	}

	/** A check of mebn-learning 0.2.0: it doesn't say what the population gave, so the program refuses to ask. */
	static final class TooOld extends IOException {
		private static final long serialVersionUID = 1L;
	}

	static AskBothModel read(RunFolder folder, AskBothProgram program) throws IOException {
		if (json(folder.queries()).optJSONArray("links") == null) {
			throw new TooOld();
		}
		return new AskBothModel(json(folder.report()), json(folder.mapping()), json(folder.queries()).getJSONArray("links"), program);
	}

	private static JSONObject json(File f) throws IOException {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	void setListener(AskModel.Listener listener) {
		this.listener = listener;
	}

	List<Question> getQuestions() {
		return Collections.unmodifiableList(questions);
	}

	/** @return the attributes that a new question can be about, by name */
	List<String> attributes() {
		return new ArrayList<String>(things.keySet());
	}

	List<String> thingsOf(String attribute) {
		return Collections.unmodifiableList(things.get(attribute));
	}

	boolean canAskAbout(String attribute) {
		return things.containsKey(attribute);
	}

	/** @return the question that the page shows, or null when there is none */
	Question getChosen() {
		return chosen;
	}

	void choose(Question q) {
		if (q != chosen) {
			chosen = q;
			listener.changed();
		}
	}

	/** @return the first question about this attribute, or null */
	Question about(String attribute) {
		for (Question q : questions) {
			if (q.node.equals(attribute)) {
				return q;
			}
		}
		return null;
	}

	/** Puts a question on the list, unless it is there, and shows it. It isn't asked yet. */
	void add(String attribute, String thing) {
		Question wanted = null;
		for (Question q : questions) {
			wanted = q.node.equals(attribute) && q.thing.equals(thing) ? q : wanted;
		}
		if (wanted == null) {
			wanted = new Question(attribute, thing);
			questions.add(wanted);
		}
		chosen = wanted;
		listener.changed();
	}

	boolean canAsk() {
		return working == null && chosen != null && (!chosen.isAsked() || chosen.ranOutOfTime()) && canAsk(chosen);
	}

	/** @return whether the program can ask it: not about several things at once, nor about what the population gave */
	boolean canAsk(Question q) {
		return canAskAbout(q.node) && things.get(q.node).contains(q.thing);
	}

	/** Asks both models what the page shows. */
	void ask() {
		if (!canAsk()) {
			return;
		}
		final Question q = chosen;
		working = q;
		q.failed = null;
		seconds = 0;
		clock.restart();
		cancel = program.askBoth(q.node, q.thing, new AskProgram.Asker() {
			public void answered(Reply reply) {
				end();
				try {
					if (reply.written == null) {
						q.failed = reply;
					} else {
						read(q, reply.written);
					}
				} catch (JSONException e) {
					q.failed = new Reply(null, String.valueOf(e.getMessage()));
				}
				listener.changed();
			}
		});
		listener.changed();
	}

	private static void read(Question q, JSONObject written) {
		Answers alone = new Answers(written.getJSONObject("links_known")), known = written.isNull("values_known") ? null : new Answers(written.getJSONObject("values_known"));
		List<String[]> values = new ArrayList<String[]>();
		for (JSONObject v : TablesCheck.objects(written.getJSONArray("values"))) {
			values.add(new String[] { v.getString("node"), v.getJSONArray("arguments").getString(0), v.getString("state") });
		}
		q.alone = alone;
		q.known = known;
		q.values = values;
	}

	private void end() {
		working = null;
		cancel = null;
		clock.stop();
	}

	/** Stops the program, if it works. */
	void close() {
		if (cancel != null) {
			Runnable c = cancel;
			end();
			c.run();
		}
	}

	/** The user doesn't want to wait. */
	void cancel() {
		close();
		listener.changed();
	}

	/** @return the question that the program works on, or null */
	Question getWorking() {
		return working;
	}

	/** @return how long the program has worked on it */
	int getSeconds() {
		return seconds;
	}
}
