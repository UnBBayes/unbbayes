package unbbayes.learning.api;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.util.Optional;
import java.util.UUID;

import unbbayes.learning.StructureConstraints;


/**
 * The choices of a {@link LearningRequest} as a small text file, so that somebody else gets the same network (#1304): the
 * columns, the method and what was set, the seed and what the person already knew. It names the data file, its number of
 * rows and their {@linkplain LearningData#getFingerprint() fingerprint}; the rows themselves aren't in it.
 */
public final class LearningSettings {

	/** How such a file ends. */
	public static final String EXTENSION = ".learning-settings";

	private static final String FORMAT = "unbbayes.learning-settings";
	private static final String END = "end";

	private final Properties values;

	private LearningSettings(Properties values) {
		this.values = values;
	}

	/**
	 * @param file where to write
	 * @param request the choices
	 * @param dataName the name of the data file
	 * @param version the version of Learning, because a later one can find other arcs
	 */
	public static void write(File file, LearningRequest request, String dataName, String version) throws IOException {
		write(file, request, dataName, version, null);
	}

	/**
	 * @param review the person's changes to what was learned, or null if there are none to keep
	 * @see #write(File, LearningRequest, String, String)
	 */
	public static void write(File file, LearningRequest request, String dataName, String version, ReviewModel review)
			throws IOException {
		Properties values = choices(request);
		LearningData data = request.getData();
		values.setProperty("format", FORMAT);
		values.setProperty("learning", version);
		values.setProperty("data", dataName);
		values.setProperty("rows", String.valueOf(data.getRowCount()));
		values.setProperty("fingerprint", data.getFingerprint());
		if (data.getReader().isPresent()) {
			putReading(values, data, data.getReader().get());
		}
		if (review != null) {
			for (int i = 0; i < review.steps().size(); i++) {
				put(values, "review." + i, Arrays.asList(review.steps().get(i)));
			}
		}
		store(values, file.toPath().toAbsolutePath());
	}

	/**
	 * Writes beside the file and then moves over it, so that a save that fails leaves the old file as it was. The core does
	 * the same in {@code unbbayes.io.AtomicFileWrite}, which isn't public.
	 */
	private static void store(Properties values, Path file) throws IOException {
		// not Files.createTempFile: its file is readable by its owner only, and the move would keep that
		Path written = file.resolveSibling("." + file.getFileName() + "." + UUID.randomUUID() + ".tmp");
		try {
			try (Writer out = new OutputStreamWriter(Files.newOutputStream(written), StandardCharsets.UTF_8)) {
				values.store(out, "UnBBayes Learning: the choices of a learned network");
				out.write(END + "=yes\n"); // the last line: a file that was cut doesn't have it
			}
			keepPermissions(file, written);
			try {
				Files.move(written, file, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(written);
		}
	}

	/** The replaced file's permissions go to the new one, where the file system has any. */
	private static void keepPermissions(Path old, Path replacement) {
		try {
			if (Files.exists(old)) {
				Files.setPosixFilePermissions(replacement, Files.getPosixFilePermissions(old));
			}
		} catch (UnsupportedOperationException | IOException e) {
			// not POSIX (Windows) or not allowed: the new file keeps the usual permissions
		}
	}

	/** Every line that a settings file can have. */
	private static final Pattern KEYS = Pattern.compile("format|end|learning|data|rows|fingerprint|method"
			+ "|set\\.(" + Arrays.stream(LearningSetting.values()).map(Enum::name).collect(Collectors.joining("|")) + ")"
			+ "|read\\.(separator|names|countColumn)|(variable|order|read\\.missing)\\.(\\d+|count)"
			+ "|parentsOf\\.\\d+\\.(name|most)|(require|forbid|before)\\.\\d+\\.(from|to)|(tier|review)\\.\\d+\\.(\\d+|count)");

	/**
	 * @throws IOException if the file can't be read, isn't a settings file of Learning or isn't whole
	 */
	public static LearningSettings read(File file) throws IOException {
		Properties values = new Properties();
		try (InputStream in = Files.newInputStream(file.toPath())) {
			values.load(new InputStreamReader(in, StandardCharsets.UTF_8));
		} catch (IllegalArgumentException e) {
			throw new IOException("Not a settings file of Learning", e);
		}
		if (!FORMAT.equals(values.getProperty("format")) || !"yes".equals(values.getProperty(END))) {
			throw new IOException("Not a settings file of Learning");
		}
		for (String key : values.stringPropertyNames()) {
			if (!KEYS.matcher(key).matches()) {
				// a misspelt line would leave its setting at the default, and nothing would say so
				throw new IOException("A settings file of Learning with an unknown line: " + key);
			}
		}
		if (values.getProperty("learning", "").isEmpty() || values.getProperty("data", "").isEmpty() || !isComplete(values)) {
			throw new IOException("A settings file of Learning with lines missing");
		}
		return new LearningSettings(values);
	}

	/** @return whether no list has a line missing: they are numbered from 0, and newer files say how long each is */
	private static boolean isComplete(Properties values) {
		Pattern entry = Pattern.compile("(.*?)\\.(\\d{1,9})(\\..*)?");
		Set<String> keys = values.stringPropertyNames();
		Set<String> starts = new HashSet<String>(keys); // every key, and what stands before each of its dots
		for (String key : keys) {
			for (int dot = key.indexOf('.'); dot >= 0; dot = key.indexOf('.', dot + 1)) {
				starts.add(key.substring(0, dot));
			}
		}
		for (String key : keys) {
			Matcher found = entry.matcher(key);
			if (found.matches() && !"0".equals(found.group(2))) {
				if (!starts.contains(found.group(1) + "." + (Integer.parseInt(found.group(2)) - 1))) {
					return false;
				}
			}
			// a pair of lines: both or none
			for (String[] pair : new String[][] { { ".from", ".to" }, { ".name", ".most" } }) {
				for (int i = 0; i < 2; i++) {
					if (key.endsWith(pair[i])
							&& values.getProperty(key.substring(0, key.length() - pair[i].length()) + pair[1 - i]) == null) {
						return false;
					}
				}
			}
			if (key.endsWith(".count")) {
				String list = key.substring(0, key.length() - ".count".length());
				String count = values.getProperty(key);
				if (!count.matches("\\d{1,9}") || Integer.parseInt(count) > 0
						&& values.getProperty(list + "." + (Integer.parseInt(count) - 1)) == null) {
					return false;
				}
			}
		}
		return true;
	}

	/** @return every column that the file names: the ones to learn from, the count's and what the person knew of */
	public List<String> getColumns() {
		Set<String> columns = new LinkedHashSet<String>(getVariables());
		getCountColumn().ifPresent(columns::add);
		columns.addAll(list("order"));
		for (int i = 0; values.containsKey("parentsOf." + i + ".name"); i++) {
			columns.add(values.getProperty("parentsOf." + i + ".name"));
		}
		for (String key : new String[] { "require", "forbid", "before" }) {
			for (String[] arc : arcs(key)) {
				columns.add(arc[0]);
				columns.add(arc[1]);
			}
		}
		for (int i = 0; values.containsKey("tier." + i + ".0"); i++) {
			columns.addAll(list("tier." + i));
		}
		return new ArrayList<String>(columns);
	}

	/** @return the column that says how often each row occurs, if the data were read with one */
	public Optional<String> getCountColumn() {
		return Optional.ofNullable(values.getProperty("read.countColumn"));
	}

	/** @return whether the two ask for the same learning, whatever their data */
	public static boolean hasSameChoices(LearningRequest one, LearningRequest other) {
		return choices(one).equals(choices(other));
	}

	/** The method, the columns, the settings and what the person knew, as the file writes them. */
	private static Properties choices(LearningRequest request) {
		Properties values = new Properties();
		values.setProperty("method", request.getMethod().name());
		put(values, "variable", request.getVariables());
		values.setProperty("variable.count", String.valueOf(request.getVariables().size()));
		for (LearningSetting setting : LearningSetting.values()) {
			if (request.isSet(setting)) {
				putSetting(values, request, setting);
			}
		}
		int limit = 0;
		for (String name : request.getVariables()) {
			int own = request.getMostParents(name);
			if (own != request.getMostParents()) {
				values.setProperty("parentsOf." + limit + ".name", name);
				values.setProperty("parentsOf." + limit++ + ".most", String.valueOf(own));
			}
		}
		putKnowledge(values, request.getKnowledge(), request.getData().getNames());
		return values;
	}

	private static void putReading(Properties values, LearningData data, LearningDataReader reader) {
		if (data.getSeparator().isPresent()) {
			values.setProperty("read.separator", String.valueOf(data.getSeparator().get()));
		}
		values.setProperty("read.names", String.valueOf(reader.hasNamesInFirstRow()));
		if (reader.getCountColumn().isPresent()) {
			values.setProperty("read.countColumn", reader.getCountColumn().get());
		}
		put(values, "read.missing", new ArrayList<String>(reader.getMissing()));
	}

	/** @return what reads this data file as the one of the choices was read */
	public LearningDataReader reader(File data) {
		LearningDataReader reader = LearningData.from(data)
				.firstRowHasNames(!"false".equals(values.getProperty("read.names")))
				.missing(list("read.missing").toArray(new String[0]));
		String separator = values.getProperty("read.separator", "");
		if (!separator.isEmpty()) {
			reader = reader.separator(separator.charAt(0));
		}
		String countColumn = values.getProperty("read.countColumn");
		return countColumn == null ? reader : reader.countColumn(countColumn);
	}

	/**
	 * Makes the person's changes again, one by one as they were made.
	 *
	 * @param review what was just learned with {@link #on(LearningData)}
	 * @return the arcs, each as {@code from, to}, that couldn't be drawn or turned and were left as they are
	 */
	public List<List<String>> changeAgain(ReviewModel review) {
		List<List<String>> impossible = new ArrayList<List<String>>();
		for (int i = 0; !list("review." + i).isEmpty(); i++) {
			List<String> step = list("review." + i);
			switch (step.get(0)) {
			case "add":
				if (review.add(step.get(1), step.get(2)).isPresent()) {
					impossible.add(Arrays.asList(step.get(1), step.get(2)));
				}
				break;
			case "remove":
				for (LearnedArc arc : review.getArcs()) {
					if (Arrays.asList(arc.getFrom(), arc.getTo()).containsAll(step.subList(1, 3))) {
						review.remove(step.get(1), step.get(2));
						break;
					}
				}
				break;
			case "level":
				review.leaveOutBelow(Double.parseDouble(step.get(1)));
				break;
			case "fit":
				review.useDirectionsThatFit();
				break;
			default:
				throw new IllegalArgumentException("A change that this version doesn't know: " + step.get(0));
			}
		}
		return impossible;
	}

	/** @return the version of Learning that is running */
	public static String currentVersion() {
		Properties built = new Properties();
		try (InputStream in = LearningSettings.class.getResourceAsStream("/unbbayes/learning/version.properties")) {
			if (in != null) {
				built.load(in);
			}
		} catch (IOException e) {
			return "";
		}
		return built.getProperty("version", "").replace("-SNAPSHOT", "");
	}

	/** @return the name of the data file that the choices were made with */
	public String getDataName() {
		return values.getProperty("data");
	}

	/** @return the version of Learning that wrote the file */
	public String getVersion() {
		return values.getProperty("learning");
	}

	/** @return whether these are the rows that the choices were made with */
	public boolean hasRowsOf(LearningData data) {
		return data.getFingerprint().equals(values.getProperty("fingerprint"));
	}

	/** @return the columns that the choices need */
	public List<String> getVariables() {
		return list("variable");
	}

	/**
	 * @return the choices, made for these data
	 * @throws IllegalArgumentException if the data lack a column that the choices need, or a value in the file is no choice
	 */
	public LearningRequest on(LearningData data) {
		for (String name : getVariables()) {
			data.indexOf(name);
		}
		LearningRequest.Builder builder = LearningRequest.of(data).variables(getVariables())
				.method(LearningMethod.valueOf(values.getProperty("method", "")));
		for (LearningSetting setting : LearningSetting.values()) {
			String value = values.getProperty("set." + setting.name());
			if (value != null) {
				set(builder, setting, value);
			}
		}
		for (int i = 0; values.containsKey("parentsOf." + i + ".name"); i++) {
			builder.mostParents(values.getProperty("parentsOf." + i + ".name"),
					Integer.parseInt(values.getProperty("parentsOf." + i + ".most", "")));
		}
		for (String key : new String[] { "require", "forbid", "before" }) {
			for (String[] arc : arcs(key)) {
				data.indexOf(arc[0]); // throws for a column that isn't there
				data.indexOf(arc[1]);
			}
		}
		return builder.knowledge(knowledge()).build();
	}

	private static void putSetting(Properties values, LearningRequest request, LearningSetting setting) {
		Object value;
		switch (setting) {
		case SCORE: value = request.getScore().name(); break;
		case EQUIVALENT_ROWS: value = request.getEquivalentRows(); break;
		case MOST_PARENTS: value = request.getMostParents(); break;
		case ORDER:
			List<String> order = new ArrayList<String>(request.getOrder());
			order.retainAll(request.getVariables()); // a column that is left out is not needed to open the file
			put(values, "order", order);
			value = "";
			break;
		case LEAST_GAIN: value = request.getLeastGain(); break;
		case SIGNIFICANCE: value = request.getSignificance(); break;
		case LIMIT_SPARSE_TESTS: value = request.isLimitSparseTests(); break;
		case MOST_CONDITIONS: value = request.getMostConditions().getAsInt(); break;
		case MOST_STEPS: value = request.getMostSteps().getAsInt(); break;
		case TURNING: value = request.isTurning(); break;
		case TABU_LENGTH: value = request.getTabuLength(); break;
		case STEPS_WITHOUT_GAIN: value = request.getStepsWithoutGain(); break;
		case RESTARTS: value = request.getRestarts(); break;
		case CHANGES_AT_RESTART: value = request.getChangesAtRestart(); break;
		case RESAMPLES: value = request.getResamples(); break;
		case SHARE_TO_KEEP: value = request.getShareToKeep(); break;
		case SEED: value = request.getSeed(); break;
		default: throw new IllegalStateException("A setting that the file doesn't know: " + setting);
		}
		values.setProperty("set." + setting.name(), String.valueOf(value));
	}

	private void set(LearningRequest.Builder builder, LearningSetting setting, String value) {
		switch (setting) {
		case SCORE: builder.score(LearningScore.valueOf(value)); break;
		case EQUIVALENT_ROWS: builder.equivalentRows(Double.parseDouble(value)); break;
		case MOST_PARENTS: builder.mostParents(Integer.parseInt(value)); break;
		case ORDER: builder.order(list("order")); break;
		case LEAST_GAIN: builder.leastGain(Double.parseDouble(value)); break;
		case SIGNIFICANCE: builder.significance(Double.parseDouble(value)); break;
		case LIMIT_SPARSE_TESTS: builder.limitSparseTests(Boolean.parseBoolean(value)); break;
		case MOST_CONDITIONS: builder.mostConditions(Integer.parseInt(value)); break;
		case MOST_STEPS: builder.mostSteps(Integer.parseInt(value)); break;
		case TURNING: builder.turning(Boolean.parseBoolean(value)); break;
		case TABU_LENGTH: builder.tabuLength(Integer.parseInt(value)); break;
		case STEPS_WITHOUT_GAIN: builder.stepsWithoutGain(Integer.parseInt(value)); break;
		case RESTARTS: builder.restarts(Integer.parseInt(value)); break;
		case CHANGES_AT_RESTART: builder.changesAtRestart(Integer.parseInt(value)); break;
		case RESAMPLES: builder.resamples(Integer.parseInt(value)); break;
		case SHARE_TO_KEEP: builder.shareToKeep(Double.parseDouble(value)); break;
		case SEED: builder.seed(Long.parseLong(value)); break;
		default: throw new IllegalStateException("A setting that the file doesn't know: " + setting);
		}
	}

	private static void putKnowledge(Properties values, StructureConstraints knowledge, List<String> names) {
		putArcs(values, "require", knowledge.getRequiredArcs());
		putArcs(values, "forbid", knowledge.getForbiddenArcs());
		List<String[]> before = new ArrayList<String[]>();
		for (String first : names) {
			for (String later : names) {
				if (knowledge.isBefore(first, later)) {
					before.add(new String[] { first, later });
				}
			}
		}
		putArcs(values, "before", before);
		int tier = 0;
		for (List<String> of : knowledge.getTiers()) {
			if (!of.isEmpty()) { // the tiers are read until a number is missing
				put(values, "tier." + tier++, of);
			}
		}
	}

	private StructureConstraints knowledge() {
		StructureConstraints knowledge = new StructureConstraints();
		for (String[] arc : arcs("require")) {
			knowledge.require(arc[0], arc[1]);
		}
		for (String[] arc : arcs("forbid")) {
			knowledge.forbid(arc[0], arc[1]);
		}
		for (String[] pair : arcs("before")) {
			knowledge.comesBefore(pair[0], pair[1]);
		}
		for (int i = 0; values.containsKey("tier." + i + ".0"); i++) {
			knowledge.addTier(list("tier." + i));
		}
		return knowledge;
	}

	private static void put(Properties values, String key, List<String> texts) {
		for (int i = 0; i < texts.size(); i++) {
			values.setProperty(key + "." + i, texts.get(i));
		}
	}

	private List<String> list(String key) {
		List<String> texts = new ArrayList<String>();
		for (int i = 0; values.containsKey(key + "." + i); i++) {
			texts.add(values.getProperty(key + "." + i));
		}
		return Collections.unmodifiableList(texts);
	}

	private static void putArcs(Properties values, String key, List<String[]> arcs) {
		for (int i = 0; i < arcs.size(); i++) {
			values.setProperty(key + "." + i + ".from", arcs.get(i)[0]);
			values.setProperty(key + "." + i + ".to", arcs.get(i)[1]);
		}
	}

	private List<String[]> arcs(String key) {
		List<String[]> arcs = new ArrayList<String[]>();
		for (int i = 0; values.containsKey(key + "." + i + ".from"); i++) {
			arcs.add(new String[] { values.getProperty(key + "." + i + ".from"), values.getProperty(key + "." + i + ".to") });
		}
		return arcs;
	}
}
