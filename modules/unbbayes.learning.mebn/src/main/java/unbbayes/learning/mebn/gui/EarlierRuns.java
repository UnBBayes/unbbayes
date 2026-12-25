package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The finished checks of the learner on one model (#3024), to show what more data buys. A model has changed when one of its two files has, so each run is
 * compared with the copy that it kept.
 */
final class EarlierRuns {

	/** One run: how much data it drew, and what came back. */
	static final class One {
		final long seed;
		/** How many there were of each thing. */
		final Map<String, Integer> things;
		final CompareResults results;

		private One(long seed, Map<String, Integer> things, CompareResults results) {
			this.seed = seed;
			this.things = things;
			this.results = results;
		}

		int many(String thing) {
			return things.containsKey(thing) ? things.get(thing) : 0;
		}
	}

	/** The one with the least data first. */
	final List<One> runs = new ArrayList<One>();
	/** The thing whose number tells the runs apart best, or null without runs. */
	final String thing;

	/** Reads the folders of the runs, so call it off the Swing thread. @param all the newest first */
	EarlierRuns(File model, List<RunFolders.Run> all) {
		String[] wanted = files(model);
		Set<String> had = new HashSet<String>();
		JSONObject learner = null;
		for (RunFolders.Run run : all) {
			RunFolder folder = new RunFolder(run.getDir());
			JSONObject sizes = run.getRecord().optJSONObject("sizes"), population = run.getRecord().optJSONObject("population");
			if (wanted == null || run.getPath() != LearningPaths.CHECK || sizes == null || run.isGoing() || !folder.report().isFile()) {
				continue;
			}
			String[] its = files(folder.original());
			if (its == null || !its[0].equals(wanted[0]) || !its[1].equals(wanted[1])) {
				continue;
			}
			JSONObject how = run.getRecord().optJSONObject("learner");
			if (learner != null && !learner.similar(how)) { // then more isn't the only difference
				continue;
			}
			long seed = run.getRecord().optLong("seed");
			try {
				One one = new One(seed, things(sizes, folder.mapping()), CompareResults.read(folder.report()));
				if (had.add(seed + " " + (population == null ? one.things : population.optString("sha256")))) { // the same again has the same result
					runs.add(one);
					learner = learner == null ? how : learner;
				}
			} catch (IOException e) {
				System.err.println("MEBN Learning: " + folder.report() + ": " + e);
			} catch (JSONException e) {
				System.err.println("MEBN Learning: " + folder.report() + ": " + e);
			}
		}
		thing = best();
		Collections.sort(runs, new Comparator<One>() {
			public int compare(One a, One b) {
				int less = Integer.compare(a.many(thing), b.many(thing));
				return less != 0 ? less : Long.compare(a.seed, b.seed);
			}
		});
	}

	/** @return whether there is something to compare */
	boolean isWorthShowing() {
		return runs.size() > 1;
	}

	/** @return the seed of all runs, or null when they have several */
	Long seed() {
		for (One one : runs) {
			if (one.seed != runs.get(0).seed) {
				return null;
			}
		}
		return runs.isEmpty() ? null : Long.valueOf(runs.get(0).seed);
	}

	/** The thing with the most different numbers; of several, the one there are most of. */
	private String best() {
		String best = null;
		long most = -1;
		Set<String> names = new TreeSet<String>();
		for (One one : runs) {
			names.addAll(one.things.keySet());
		}
		for (String name : names) {
			Set<Integer> different = new HashSet<Integer>();
			int greatest = 0;
			for (One one : runs) {
				different.add(one.many(name));
				greatest = Math.max(greatest, one.many(name));
			}
			long worth = ((long) different.size() << 32) + greatest;
			if (worth > most) {
				most = worth;
				best = name;
			}
		}
		return best;
	}

	/** The run counts the rows of every table, also of those about two things and of relations. A thing is what the population has: the mapping names the type of each one. */
	private static Map<String, Integer> things(JSONObject sizes, File mapping) throws IOException {
		JSONObject entities = new JSONObject(new String(Files.readAllBytes(mapping.toPath()), StandardCharsets.UTF_8)).getJSONObject("entities");
		Map<String, Integer> things = new TreeMap<String, Integer>();
		for (String entity : entities.keySet()) {
			String type = entities.getJSONArray(entity).getString(0);
			if (sizes.has(type)) {
				things.put(type, sizes.getInt(type));
			}
		}
		return things;
	}

	/** @return what is in the two files of a model, without the name of the second one, which a run changes; or null when they can't be read */
	private static String[] files(File ubf) {
		try {
			String text = text(ubf);
			Matcher name = Pattern.compile("(?m)^PrOwl=\"([^\"\r\n]*)\"").matcher(text);
			if (!name.find()) {
				return null;
			}
			File owl = new File(ubf.getAbsoluteFile().getParentFile(), new String(name.group(1).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
			return new String[] { text.substring(0, name.start(1)) + text.substring(name.end(1)), text(owl) };
		} catch (IOException e) {
			return null;
		}
	}

	private static String text(File file) throws IOException {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1); // every byte stays as it is
	}
}
