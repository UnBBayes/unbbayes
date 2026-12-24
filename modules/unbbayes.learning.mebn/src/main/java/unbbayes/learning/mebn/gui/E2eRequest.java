package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * What the "Learn MTheory from data..." dialog asks the E1 pipeline to do (#2582): the original MTheory, the
 * population file (which individuals to sample, a JSON file as python/mebn-learning/docs/sampling.md describes), the
 * seed and the run folder, which must not exist or must be empty (E1 never overwrites a run). It turns them into the
 * argument list of {@code mebn-learning e2e}; the files go in as arguments, never through a shell (Uber TL's
 * condition 2 on #2582).
 */
public final class E2eRequest implements RunRequest {

	/** The subcommand of {@code mebn-learning} that runs the whole pipeline (E1, #2580). */
	public static final String SUBCOMMAND = "e2e";

	private final File mtheory;
	private final File population;
	private final long seed;
	private final File outDir;

	/**
	 * @param mtheory the original MTheory (a .ubf file)
	 * @param population the population file (JSON)
	 * @param seed the seed; the same seed gives the same run
	 * @param outDir the run folder the pipeline writes
	 */
	public E2eRequest(File mtheory, File population, long seed, File outDir) {
		this.mtheory = mtheory;
		this.population = population;
		this.seed = seed;
		this.outDir = outDir;
	}

	/**
	 * Reads the dialog's fields (the dialog's logic, kept out of Swing so it is tested headless).
	 *
	 * @param problems gets the resource keys of what is wrong
	 * @return the request, or null when a problem was found
	 */
	public static E2eRequest fromForm(String mtheory, String population, String seed, String outDir,
			List<String> problems) {
		long s;
		try {
			s = Long.parseLong(seed.trim());
		} catch (NumberFormatException e) {
			problems.add("problemNumber");
			return null;
		}
		E2eRequest request = new E2eRequest(file(mtheory), file(population), s, file(outDir));
		problems.addAll(request.problems());
		return problems.isEmpty() ? request : null;
	}

	private static File file(String text) {
		String t = text.trim();
		return t.isEmpty() ? null : new File(t);
	}

	/** @return whether a folder does not exist or holds nothing */
	static boolean isEmptyOrAbsent(File dir) {
		if (!dir.exists()) {
			return true;
		}
		String[] names = dir.list();
		return names != null && names.length == 0;
	}

	/**
	 * @return the run folder suggested for an MTheory and a seed: a sibling folder named after both, with -2, -3, ...
	 *         added when that folder already holds a run; in the user's own folder when nothing can be written beside the MTheory
	 */
	public static File defaultOutDir(File mtheory, String seed) {
		File parent = mtheory.getAbsoluteFile().getParentFile();
		return newDir(parent == null || parent.isDirectory() && !parent.canWrite() ? new File(System.getProperty("user.home")) : parent, runName(mtheory, seed));
	}

	static String runName(File mtheory, String seed) {
		return mtheory.getName().replaceFirst("(?i)\\.ubf$", "") + "-learned-seed" + seed.trim();
	}

	/** @return a folder with this name that no run has, with -2, -3, ... added when it takes that */
	static File newDir(File parent, String name) {
		File dir = new File(parent, name);
		for (int i = 2; !isEmptyOrAbsent(dir) || LearnRun.going(dir) != null; i++) {
			dir = new File(parent, name + "-" + i);
		}
		return dir;
	}

	/** @return whether a folder is there and can't be written in, or can't be made because the one it goes in is so */
	private static boolean isClosed(File dir) {
		File there = dir.getAbsoluteFile();
		while (there != null && !there.exists()) {
			there = there.getParentFile();
		}
		return there == null || !there.canWrite();
	}

	/**
	 * @return the population file suggested for an MTheory: {@code <name>.population.json} next to it, or null
	 */
	public static File defaultPopulation(File mtheory) {
		String name = mtheory.getName().replaceFirst("(?i)\\.ubf$", "");
		File f = new File(mtheory.getAbsoluteFile().getParentFile(), name + ".population.json");
		return f.isFile() ? f : null;
	}

	public File getMtheory() {
		return mtheory;
	}

	public File getPopulation() {
		return population;
	}

	public long getSeed() {
		return seed;
	}

	@Override
	public File getOutDir() {
		return outDir;
	}

	/**
	 * @return the problems that stop a run, as resource keys of {@link unbbayes.learning.mebn.gui.resources.Resources};
	 *         empty when the request can run
	 */
	public List<String> problems() {
		List<String> problems = new ArrayList<String>();
		if (mtheory == null || !mtheory.isFile()) {
			problems.add("problemNoMTheory");
		} else if (!mtheory.getName().toLowerCase().endsWith(".ubf")) {
			problems.add("problemNotUbf");
		}
		if (population == null || !population.isFile()) {
			problems.add("problemPopulation");
		}
		if (outDir == null) {
			problems.add("problemNoOutDir");
		} else if (outDir.isFile()) {
			problems.add("problemOutDirIsFile");
		} else if (!isEmptyOrAbsent(outDir)) {
			problems.add("problemOutDirNotEmpty");
		} else if (isClosed(outDir)) {
			problems.add("problemOutDirClosed");
		}
		return problems;
	}

	@Override
	public List<File> missing() {
		return new RunFolder(outDir).missing();
	}

	@Override
	public JSONObject toJson() {
		return new JSONObject().put("mtheory", mtheory.getAbsolutePath()).put("population", population.getAbsolutePath()).put("seed", seed);
	}

	/** @return the request {@link #toJson} came from, or null when something is missing in it */
	static E2eRequest fromJson(JSONObject json, File outDir) {
		String mtheory = json.optString("mtheory"), population = json.optString("population");
		return mtheory.isEmpty() || population.isEmpty() || !json.has("seed") ? null
				: new E2eRequest(new File(mtheory), new File(population), json.optLong("seed"), outDir);
	}

	@Override
	public List<String> argv(List<String> program) {
		List<String> argv = new ArrayList<String>(program);
		argv.add(SUBCOMMAND);
		argv.add("--mtheory");
		argv.add(mtheory.getAbsolutePath());
		argv.add("--population");
		argv.add(population.getAbsolutePath());
		argv.add("--seed");
		argv.add(Long.toString(seed));
		argv.add("--out");
		argv.add(outDir.getAbsolutePath());
		return Collections.unmodifiableList(argv);
	}
}
