package unbbayes.actions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.DoubleBinaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import unbbayes.prs.bn.numeric.DistributionLine;
import unbbayes.prs.bn.numeric.DistributionLine.Part;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.prs.bn.numeric.DistributionText;
import unbbayes.prs.bn.numeric.DistributionText.Obstacle;
import unbbayes.prs.bn.numeric.DistributionText.Place;
import unbbayes.prs.bn.numeric.Expression;
import unbbayes.prs.bn.numeric.NodeDistribution;
import unbbayes.prs.bn.numeric.NumericDistribution;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentReference;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.bn.numeric.ParentValues;

/**
 * What the user fills in for a node that is a number: its scale and the lines of its distribution, as they are typed, also while
 * something in them is wrong (#2804, docs/design/numeric-nodes.md). It can't be changed: each step makes a new one. It knows no
 * window.
 * <p>
 * The first line whose conditions hold is used. The last one has no conditions: it is for everything else. Methods without the
 * number of a line are about the first one, for a distribution that has only that.
 * <p>
 * The same distribution can be a text instead ({@link #asText()}), in the language of docs/design/lpd2.md. Then there are lines
 * only if they can show what the text says, and nobody types in them.
 * <p>
 * <b>Not yet public API:</b> only the network window uses it, and it changes with the next pieces of #2804.
 */
public final class CaseLines {

	/** The shape of a line. */
	public enum Shape {
		NORMAL, UNIFORM
	}

	/** A place where the user fills something in. */
	public enum Field {
		LOWEST, HIGHEST, UNIT,
		/** the conditions of a line */
		WHEN,
		/** the average of a normal, or where a uniform starts: a number or a formula */
		FIRST,
		/** the standard deviation of a normal, or where a uniform ends: a number or a formula */
		SECOND,
		/** where the chances of a node with states change: a value of the number above */
		LIMIT,
		/** the chance of a state, in percent */
		CHANCE,
		/** the whole distribution, as a text */
		TEXT;

		/** @return whether it belongs to the scale, and not to a line */
		public boolean isScale() {
			return this == LOWEST || this == HIGHEST || this == UNIT;
		}
	}

	/** What is wrong in a field. */
	public enum Problem {
		EMPTY, NOT_A_NUMBER,
		/** 1,000 where a comma separates thousands: it could be 1 or 1000 */
		TWO_WAYS,
		/** 14.125 in a formula where a point separates thousands: it could be 14125 or have decimals */
		POINT_TWO_WAYS, NOT_WHOLE, ENDS_ORDER, DEVIATION_NOT_POSITIVE, UNIFORM_ORDER, OUTSIDE_THE_ENDS,
		/** below 0 % or above 100 % */
		NOT_A_CHANCE,
		/** the chances of a line don't add up to 100 % */
		CHANCES_SUM,
		/** a limit that isn't above the one before it */
		LIMIT_ORDER,
		/** a limit that the number above can't reach; it does no harm, so only {@link CaseLines#getLimitsOutside} has it */
		LIMIT_OUTSIDE,
		/** a formula has a name that isn't a node above */
		UNKNOWN_NAME,
		/** a formula has a node with states */
		HAS_STATES,
		/** 0,5 in a formula, where the comma separates things */
		DECIMAL_COMMA,
		/** a formula, or the text, can't be read from some place on */
		NOT_A_FORMULA,
		/** the text has a distribution that numbers don't have */
		UNKNOWN_DISTRIBUTION,
		/** a normal distribution for whole numbers */
		NORMAL_NOT_WHOLE,
		/** a condition is about a node that isn't above any more */
		PARENT_GONE,
		/** a condition is about a state that the node doesn't have any more */
		STATE_GONE,
		/** a condition compares a node with states with a number, or the other way round */
		OTHER_VALUES;

		/** @return whether something above the number isn't there any more, or never was */
		public boolean isAboutNodesAbove() {
			return this == PARENT_GONE || this == STATE_GONE || this == OTHER_VALUES || this == UNKNOWN_NAME || this == HAS_STATES;
		}
	}

	/** A node above the number: one with states, or another number. */
	public static final class Parent {
		private final String name;
		private final String description;
		private final List<String> states;
		private final NumericType type;

		private Parent(String name, String description, List<String> states, NumericType type) {
			this.name = name;
			this.description = description;
			this.states = states;
			this.type = type;
		}

		/** @param description the long name, or null */
		public static Parent withStates(String name, String description, List<String> states) {
			return new Parent(name, description, Collections.unmodifiableList(new ArrayList<String>(states)), null);
		}

		/** @param description the long name, or null */
		public static Parent number(String name, String description, NumericType type) {
			return new Parent(name, description, null, type);
		}

		public String getName() {
			return name;
		}

		/** @return its states, or null if it is a number */
		public List<String> getStates() {
			return states;
		}

		public boolean isNumber() {
			return states == null;
		}

		/** @return whether it is a number that has whole values only */
		public boolean isWhole() {
			return type != null && type.isWhole();
		}

		/** @return the unit of a number; empty if there is none */
		public String getUnit() {
			return type == null || type.getUnit() == null ? "" : type.getUnit();
		}
	}

	/** One condition of a line, with its numbers as they are typed. */
	public static final class Condition {
		private final String parent;
		private final Relation relation;
		private final String state;
		private final String low;
		private final String high;

		private Condition(String parent, Relation relation, String state, String low, String high) {
			this.parent = parent;
			this.relation = relation;
			this.state = state;
			this.low = low;
			this.high = high;
		}

		/** @param relation {@link Relation#IS} or {@link Relation#IS_NOT} */
		public static Condition state(String parent, Relation relation, String state) {
			return new Condition(parent, relation, state, "", "");
		}

		/**
		 * @param relation one of those of a number
		 * @param low what {@link Relation#BELOW} doesn't use
		 * @param high what {@link Relation#FROM} doesn't use
		 */
		public static Condition number(String parent, Relation relation, String low, String high) {
			return new Condition(parent, relation, "", relation == Relation.BELOW ? "" : low.trim(), relation == Relation.FROM ? "" : high.trim());
		}

		public String getParent() {
			return parent;
		}

		public Relation getRelation() {
			return relation;
		}

		public String getState() {
			return state;
		}

		public String getLow() {
			return low;
		}

		public String getHigh() {
			return high;
		}

		/** @return whether it is about a state, and not about a number */
		public boolean isState() {
			return relation == Relation.IS || relation == Relation.IS_NOT;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Condition && toString().equals(other.toString());
		}

		@Override
		public int hashCode() {
			return toString().hashCode();
		}

		@Override
		public String toString() {
			return parent + "|" + relation + "|" + state + "|" + low + "|" + high;
		}
	}

	/** Something that is wrong, and how to correct it, if that is clear. */
	public static final class Mistake {
		private final int line;
		private final Field field;
		private final Problem problem;
		private final List<String> about;
		private final String use;
		private final String corrected;
		private int state = -1;
		private int position = -1;
		private int start = -1;
		private int end = -1;

		private Mistake(int line, Field field, Problem problem, List<String> about, String use, String corrected) {
			this.line = line;
			this.field = field;
			this.problem = problem;
			this.about = about;
			this.use = use;
			this.corrected = corrected;
		}

		private Mistake(int line, Field field, Problem problem, String... about) {
			this(line, field, problem, Arrays.asList(about), null, null);
		}

		private Mistake of(int which) {
			this.state = which;
			return this;
		}

		/** @return the state whose chance is wrong, from 0; else -1 */
		public int getState() {
			return state;
		}

		private Mistake at(int from, int to) {
			this.position = from;
			this.start = from;
			this.end = to;
			return this;
		}

		/** The text can't be read from here on: the rest of the line is marked, or the last word if something is missing after it. */
		private Mistake from(int place, String text) {
			int newLine = text.indexOf('\n', place);
			int to = newLine < 0 ? text.length() : newLine;
			int from = place;
			if (from == text.length()) {
				while (from > 0 && !Character.isWhitespace(text.charAt(from - 1))) {
					from--;
				}
			}
			at(from, to).position = place;
			return this;
		}

		/** @return where in the text it is wrong, or -1 if that isn't known or it isn't in the text */
		public int getPosition() {
			return position;
		}

		/** @return where the wrong part of the text starts, or -1 if it isn't known or there is no text */
		public int getStart() {
			return start;
		}

		/** @return where it ends */
		public int getEnd() {
			return end;
		}

		/** @return the line, from 0; for a field of the scale, -1 */
		public int getLine() {
			return line;
		}

		public Field getField() {
			return field;
		}

		public Problem getProblem() {
			return problem;
		}

		/** @return the names that the message needs: the unknown name, or the node and its state; may be empty */
		public List<String> getAbout() {
			return about;
		}

		/** @return what the button that corrects it puts in, or null if nobody can tell */
		public String getUse() {
			return use;
		}

		/** @return the whole text of the field after the correction, or null */
		public String getCorrected() {
			return corrected;
		}

		@Override
		public String toString() {
			return (line < 0 ? "" : line + " ") + field + " " + problem + about + (use == null ? "" : " use " + use);
		}
	}

	/** How many cases a line is used for. A case is one combination of the states of the nodes above. */
	public static final class Use {
		private final long cases;
		private final boolean part;

		private Use(long cases, boolean part) {
			this.cases = cases;
			this.part = part;
		}

		/** @return in how many cases it is used, at least for some values of the numbers above; 0 if it is never used */
		public long getCases() {
			return cases;
		}

		/** @return whether another line is used in some of these cases too, depending on a number */
		public boolean isPart() {
			return part;
		}

		@Override
		public String toString() {
			return (part ? "part of " : "") + cases;
		}
	}

	/** A name that fits the word that is being typed. */
	public static final class Name {
		private final int start;
		private final String name;
		private final String longName;
		private final String written;

		private Name(int start, String name, String longName, String written) {
			this.start = start;
			this.name = name;
			this.longName = longName;
			this.written = written;
		}

		/** @return where the word starts in the text */
		public int getStart() {
			return start;
		}

		/** @return the short name of a node, or a state */
		public String getName() {
			return name;
		}

		/** @return the long name of a node, or null if it has no other one */
		public String getLongName() {
			return longName;
		}

		/** @return what replaces the word: the name, in back-quotes where it needs them */
		public String getWritten() {
			return written;
		}

		@Override
		public String toString() {
			return start + " " + written;
		}
	}

	static final class Line {
		final List<Condition> when;
		final Shape shape;
		final String first;
		final String second;
		/** the chance of each state in percent, for a node with states; empty for a number */
		final List<String> chances;
		/** the formulas as the engine wrote them: a number in them is one with a decimal point, also 1.125 in Portuguese */
		final String read;

		Line(List<Condition> when, Shape shape, String first, String second, String read) {
			this(when, shape, first, second, Collections.<String>emptyList(), read);
		}

		/** Of a node with states. */
		Line(List<Condition> when, List<String> chances) {
			this(when, null, "", "", chances, "");
		}

		private Line(List<Condition> when, Shape shape, String first, String second, List<String> chances, String read) {
			this.when = Collections.unmodifiableList(new ArrayList<Condition>(when));
			this.chances = Collections.unmodifiableList(new ArrayList<String>(chances));
			this.shape = shape;
			this.first = first;
			this.second = second;
			this.read = read;
		}

		String get(Field field) {
			return field == Field.FIRST ? first : second;
		}

		Line with(List<Condition> other) {
			return new Line(other, shape, first, second, chances, read);
		}

		Line with(Field field, String text) {
			return field == Field.FIRST ? new Line(when, shape, text, second, read) : new Line(when, shape, first, text, read);
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Line && when.equals(((Line) other).when) && shape == ((Line) other).shape
					&& first.equals(((Line) other).first) && second.equals(((Line) other).second) && chances.equals(((Line) other).chances);
		}

		@Override
		public int hashCode() {
			return Objects.hash(when, shape, first, second, chances);
		}
	}

	/** The distribution as a text. */
	private static final class Text {
		final String typed;
		/** the text as the engine wrote it last: a number in it is one with a decimal point, also 1.125 in Portuguese */
		final String read;
		/** the scale whose ends the text has */
		final NumericType scale;
		/** what the text says, or null if it can't be read */
		final NodeDistribution distribution;
		/** why it can't be read; else null */
		final NumericModelException wrong;

		Text(String typed, String read, NumericType scale, NodeDistribution distribution, NumericModelException wrong) {
			this.typed = typed;
			this.read = read;
			this.scale = scale;
			this.distribution = distribution;
			this.wrong = wrong;
		}
	}

	private static final Pattern NUMBER = Pattern.compile("[-+]?([0-9]+\\.?[0-9]*|\\.[0-9]+)([eE][-+]?[0-9]+)?");
	/** a number, which has no name in it; a name; a name in back-quotes */
	private static final Pattern WORDS = Pattern.compile("[0-9][0-9.]*(?:[eE][-+]?[0-9]+)?|(\\p{L}[\\p{L}\\p{Nd}_]*)|`([^`]+)`");
	/** the name at the end of a text */
	private static final Pattern WORD = Pattern.compile("(?<![\\p{L}\\p{Nd}_`])\\p{L}[\\p{L}\\p{Nd}_]*$");
	/** the node, with or without back-quotes, whose state comes next */
	private static final Pattern COMPARED = Pattern.compile("(?:(\\p{L}[\\p{L}\\p{Nd}_]*)|`([^`]+)`)\\s*!?=\\s*$");
	private static final Pattern NORMAL = Pattern.compile("(?<![\\p{L}\\p{Nd}_`])normal\\s*\\(");
	/** The distributions that a number can have, as they are written. */
	private static final List<String> DISTRIBUTIONS = Arrays.asList("normal", "uniform", "truncate", "bins", "case");
	/** The ones that a node with states can have. */
	private static final List<String> DISTRIBUTIONS_OF_STATES = Arrays.asList("bernoulli", "categorical", "case");
	private static final List<String> FUNCTIONS = Arrays.asList("min", "max", "abs", "exp", "log", "sqrt", "logistic", "probit", "softmax");
	/** With more combinations than this among the nodes that the lines name, nobody counts cases. */
	static final int MOST_COUNTED = 20000;

	private static final ParentValues NO_VALUES = new ParentValues() {
		@Override
		public double number(ParentReference parent) {
			throw new IllegalStateException("A number uses no parent");
		}

		@Override
		public String state(ParentReference parent) {
			throw new IllegalStateException("A number uses no parent");
		}
	};

	/** the states of the node; null for a number */
	private final List<String> own;
	/** empty texts for a node with states */
	private final Map<Field, String> scale;
	private final boolean whole;
	private final List<Line> lines;
	private final List<Parent> parents;
	private final Locale locale;
	/** null while there are lines to type in */
	private final Text text;

	private CaseLines(List<String> own, Map<Field, String> scale, boolean whole, List<Line> lines, List<Parent> parents, Locale locale) {
		this(own, scale, whole, lines, parents, locale, null);
	}

	private CaseLines(List<String> own, Map<Field, String> scale, boolean whole, List<Line> lines, List<Parent> parents, Locale locale, Text text) {
		this.own = own;
		this.text = text;
		this.scale = scale;
		this.whole = whole;
		this.lines = lines;
		this.parents = parents;
		this.locale = locale;
	}

	/** @return what a node starts with when it becomes a number: 0 to 100, normal, average 50, standard deviation 20 */
	public static CaseLines starting(Locale locale) {
		return new CaseLines(null, scale(NumericType.real(0, 100), locale), false,
				Collections.singletonList(new Line(Collections.<Condition>emptyList(), Shape.NORMAL, "50", "20", "")),
				Collections.<Parent>emptyList(), locale);
	}

	/** @return what the user sees of this number: its lines, or a text if lines can't show its distribution; null for a node with states */
	public static CaseLines from(NumericPart part, List<Parent> parents, Locale locale) {
		if (!part.isNumeric()) {
			throw new IllegalArgumentException("A node with states needs its states");
		}
		List<Line> lines = lines(part.getDistribution(), part.getType(), locale);
		Map<Field, String> scale = scale(part.getType(), locale);
		if (lines.isEmpty()) {
			String text = DistributionText.write(part.getDistribution());
			return ofText(null, scale, part.getType().isWhole(), text, text, part.getType(), copy(parents), locale);
		}
		return new CaseLines(null, scale, part.getType().isWhole(), asShown(lines, wholeOnes(parents), locale), copy(parents), locale);
	}

	/**
	 * @param states the states of a node that isn't a number
	 * @return what the user sees of its distribution: lines with the chances of the states, or a text if lines can't show it
	 */
	public static CaseLines from(NodeDistribution distribution, List<String> states, List<Parent> parents, Locale locale) {
		List<String> own = Collections.unmodifiableList(new ArrayList<String>(states));
		CaseLines empty = new CaseLines(own, scale(NumericType.REAL, locale), false, Collections.<Line>emptyList(), copy(parents), locale);
		List<Line> shown = empty.inSteps(linesOfStates(distribution, own, locale)); // also of a node that isn't above any more
		return shown.isEmpty() ? textFrom(distribution, states, parents, locale)
				: empty.withLines(asShown(shown, wholeOnes(empty.parents), locale));
	}

	/** As {@link #from(NodeDistribution, List, List, Locale)}, but always as a text, also if it names something that isn't above any more. */
	public static CaseLines textFrom(NodeDistribution distribution, List<String> states, List<Parent> parents, Locale locale) {
		String text = DistributionText.write(distribution);
		return ofText(Collections.unmodifiableList(new ArrayList<String>(states)), scale(NumericType.REAL, locale), false, text, text,
				NumericType.REAL, copy(parents), locale);
	}

	/**
	 * @param chances the probability of each state
	 * @return one line with these chances, for every value of the nodes above
	 */
	public static CaseLines ofStates(List<String> states, double[] chances, List<Parent> parents, Locale locale) {
		return new CaseLines(Collections.unmodifiableList(new ArrayList<String>(states)), scale(NumericType.REAL, locale), false,
				Collections.singletonList(new Line(Collections.<Condition>emptyList(), percents(chances, locale))), copy(parents), locale);
	}

	private static List<String> percents(double[] chances, Locale locale) {
		List<String> texts = new ArrayList<String>();
		for (double each : chances) {
			texts.add(write(BigDecimal.valueOf(each).movePointRight(2).doubleValue(), locale)); // 0.07 is 7, not 7.000000000000001
		}
		return texts;
	}

	/** @return the same as {@link #from}, but always as a text, also if it names something that isn't above the number any more */
	public static CaseLines textFrom(NumericPart part, List<Parent> parents, Locale locale) {
		String text = DistributionText.write(part.getDistribution());
		return ofText(null, scale(part.getType(), locale), part.getType().isWhole(), text, text, part.getType(), copy(parents), locale);
	}

	/** @return the lines of a distribution; empty if lines can't show it */
	private static List<Line> lines(NodeDistribution distribution, NumericType type, Locale locale) {
		List<DistributionLine> shown = DistributionLine.of(distribution, type);
		if (shown == null) {
			return Collections.emptyList();
		}
		List<Line> lines = new ArrayList<Line>();
		for (DistributionLine each : shown) {
			lines.add(new Line(conditions(each, locale), each.isUniform() ? Shape.UNIFORM : Shape.NORMAL, formula(each.getFirst(), locale),
					formula(each.getSecond(), locale), each.getFirst() + " " + each.getSecond()));
		}
		return lines;
	}

	private static List<Condition> conditions(DistributionLine line, Locale locale) {
		List<Condition> when = new ArrayList<Condition>();
		for (Part condition : line.getWhen()) {
			when.add(new Condition(condition.getParent(), condition.getRelation(), condition.getState() == null ? "" : condition.getState(),
					writeOrNothing(condition.getLow(), locale), writeOrNothing(condition.getHigh(), locale)));
		}
		return when;
	}

	/** As {@link #lines}, for a node with these states. */
	private static List<Line> linesOfStates(NodeDistribution distribution, List<String> states, Locale locale) {
		List<Line> lines = new ArrayList<Line>();
		List<DistributionLine> shown;
		try {
			shown = DistributionLine.of(distribution, states);
		} catch (NumericModelException e) { // chances that don't add up, for example; the text stays
			return lines;
		}
		for (DistributionLine each : shown == null ? Collections.<DistributionLine>emptyList() : shown) {
			double[] chances = each.getChances().stream().mapToDouble(Double::doubleValue).toArray();
			lines.add(new Line(conditions(each, locale), percents(chances, locale)));
		}
		return lines;
	}

	/**
	 * Reads a text. If it can be read and the scale is right, it is written again as the engine writes it, with the ends of the
	 * scale.
	 * @param read what the engine wrote last
	 * @param written the scale whose ends the text has
	 */
	private static CaseLines ofText(List<String> own, Map<Field, String> scale, boolean whole, String typed, String read, NumericType written,
			List<Parent> parents, Locale locale) {
		CaseLines empty = new CaseLines(own, scale, whole, Collections.<Line>emptyList(), parents, locale);
		NumericType now = empty.getMistakesOfScale().isEmpty() ? empty.type() : null;
		NodeDistribution distribution;
		try {
			distribution = own != null ? NumericParser.discrete(typed, own, empty.types())
					: NumericParser.numeric(typed, now == null ? written : now, empty.types());
		} catch (NumericModelException e) {
			return new CaseLines(own, scale, whole, empty.lines, parents, locale, new Text(typed, read, written, null, e));
		}
		if (now == null || empty.pointForThousands(typed, numbersIn(read)) != null) {
			return new CaseLines(own, scale, whole, empty.lines, parents, locale, new Text(typed, read, written, distribution, null));
		}
		distribution = DistributionText.withEnds(distribution, written, now);
		String again = DistributionText.write(distribution);
		List<Line> shown = own == null ? lines(distribution, now, locale) : empty.inSteps(linesOfStates(distribution, own, locale));
		return new CaseLines(own, scale, whole, asShown(shown, wholeOnes(parents), locale), parents, locale,
				new Text(again, again, now, distribution, null));
	}

	/** @return this text with another scale, or below other nodes */
	private CaseLines textWith(Map<Field, String> otherScale, boolean onlyWhole, List<Parent> now) {
		return ofText(own, otherScale, onlyWhole, text.typed, text.read, text.scale, now, locale);
	}

	/** @return whether the distribution is shown as a text and not as lines */
	public boolean isText() {
		return text != null;
	}

	/** @return the same distribution as a text; these lines if something is wrong in them */
	public CaseLines asText() {
		if (isText() || !getMistakes().isEmpty()) {
			return this;
		}
		NumericPart part = toPart(null);
		String written = DistributionText.write(part.getDistribution());
		return ofText(own, scale, whole, written, written, part.getType(), parents, locale);
	}

	/** @return the same distribution as lines, or null if lines can't show it or something is wrong in the text */
	public CaseLines asLines() {
		return !isText() ? this : lines.isEmpty() || !getMistakes().isEmpty() ? null : new CaseLines(own, scale, whole, lines, parents, locale);
	}

	/** @return why lines can't show the text, or null if they can, or if the text can't be read */
	public Obstacle getObstacle() {
		return !isText() || text.distribution == null || !getMistakesOfScale().isEmpty() ? null
				: own != null ? lines.isEmpty() ? DistributionText.obstacle(text.distribution, own) : null : DistributionText.obstacle(DistributionText.withEnds(text.distribution, text.scale, type()), type());
	}

	private static List<Parent> copy(List<Parent> parents) {
		return Collections.unmodifiableList(new ArrayList<Parent>(parents));
	}

	private static Map<Field, String> scale(NumericType type, Locale locale) {
		Map<Field, String> texts = new EnumMap<Field, String>(Field.class);
		texts.put(Field.LOWEST, write(type.getLow(), locale));
		texts.put(Field.HIGHEST, write(type.getHigh(), locale));
		texts.put(Field.UNIT, type.getUnit() == null ? "" : type.getUnit());
		return texts;
	}

	private static String writeOrNothing(double value, Locale locale) {
		return Double.isNaN(value) ? "" : write(value, locale);
	}

	/** A plain number is written as the language does; a formula stays as it is in the file. */
	private static String formula(String text, Locale locale) {
		return NUMBER.matcher(text).matches() ? write(Double.parseDouble(text), locale) : text;
	}

	/**
	 * @return the number with all its digits and a comma where the language has one, else a point: both can be typed; empty for an
	 *         end that isn't there
	 */
	public static String write(double value, Locale locale) {
		if (Double.isInfinite(value)) {
			return "";
		}
		double size = Math.abs(value);
		String text = size != 0 && (size < 1e-6 || size >= 1e15) ? Double.toString(value)
				: value == 0 ? "0" : new BigDecimal(Double.toString(value)).stripTrailingZeros().toPlainString();
		return DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? text.replace('.', ',') : text;
	}

	/** @return the lines, also those of a text that lines can show */
	List<Line> getLines() {
		return lines;
	}

	/** @return how many lines there are, with the last one, which is for everything else */
	public int getLineCount() {
		return lines.size();
	}

	/** @return the nodes above */
	public List<Parent> getParents() {
		return parents;
	}

	/** @return the text of the scale, or of the first line */
	public String getText(Field field) {
		return getText(0, field);
	}

	/** @param field a field of the scale, where the line doesn't matter, or {@link Field#FIRST} or {@link Field#SECOND} */
	public String getText(int line, Field field) {
		return field.isScale() ? scale.get(field) : field == Field.TEXT ? text.typed : lines.get(line).get(field);
	}

	public Shape getShape() {
		return getShape(0);
	}

	public Shape getShape(int line) {
		return lines.get(line).shape;
	}

	/** @return the conditions of the line, which must all hold; empty for the last one */
	public List<Condition> getWhen(int line) {
		return lines.get(line).when;
	}

	public boolean isWhole() {
		return whole;
	}

	/** @return whether there is a normal distribution, so that there can't be whole numbers only */
	public boolean hasNormal() {
		if (isText()) {
			return NORMAL.matcher(text.typed).find();
		}
		return lines.stream().anyMatch(line -> line.shape == Shape.NORMAL);
	}

	/** @return the same lines below these nodes: one was renamed, for example, or an arc was added */
	public CaseLines withParents(List<Parent> now) {
		if (isText()) {
			return textWith(scale, whole, copy(now));
		}
		// text of a node that has whole numbers only from now on, or no longer, goes on meaning the same
		Set<String> before = wholeOnes(parents);
		Set<String> after = wholeOnes(now);
		Set<String> both = new HashSet<String>(before);
		both.retainAll(after);
		before.removeIf(each -> both.contains(each) || now.stream().noneMatch(one -> one.name.equals(each) && one.isNumber()));
		after.removeIf(each -> both.contains(each) || parents.stream().noneMatch(one -> one.name.equals(each) && one.isNumber()));
		return new CaseLines(own, scale, whole, asShown(asWritten(lines, before, locale), after, locale), copy(now), locale);
	}

	/**
	 * The engine leaves the end of a range out: from 3 to below 6. For whole numbers the user sees the last value that counts:
	 * between 3 and 5.
	 */
	private static List<Line> asShown(List<Line> lines, Set<String> whole, Locale locale) {
		return withEnds(lines, whole, locale, (low, limit) ->
				limit != Math.rint(limit) ? limit : limit - 1 < low ? low / 2 + limit / 2 : limit - 1); // from 3.2 to below 4 has no value
	}

	/** The other way round, for the engine. */
	private static List<Line> asWritten(List<Line> lines, Set<String> whole, Locale locale) {
		return withEnds(lines, whole, locale, (low, last) -> last != Math.rint(last) ? last : last + 1);
	}

	/** @return the names of those that have whole numbers only */
	private static Set<String> wholeOnes(List<Parent> parents) {
		return parents.stream().filter(Parent::isWhole).map(Parent::getName).collect(Collectors.toCollection(HashSet::new));
	}

	/**
	 * @param whole the nodes whose ranges change
	 * @param end gives a range another end, from its two numbers
	 */
	private static List<Line> withEnds(List<Line> lines, Set<String> whole, Locale locale, DoubleBinaryOperator end) {
		if (whole.isEmpty()) {
			return lines;
		}
		List<Line> changed = new ArrayList<Line>();
		for (Line line : lines) {
			List<Condition> when = new ArrayList<Condition>();
			for (Condition each : line.when) {
				double high = each.relation == Relation.BETWEEN && whole.contains(each.parent) ? number(each.high, locale) : Double.NaN;
				double now = end.applyAsDouble(number(each.low, locale), high);
				// what can't be read stays as it is
				when.add(Double.isNaN(high) || now == high ? each
						: new Condition(each.parent, each.relation, each.state, each.low, write(now, locale)));
			}
			changed.add(line.with(when));
		}
		return changed;
	}

	/**
	 * What the network can calculate with, until these lines are right again: a node or a state that they name went away. A line
	 * that names it is left out. If the last line does, or the text, it gets the starting numbers of the scale.
	 * Call it on lines that the network has, with the nodes that are above them now.
	 * @return these lines if they name nothing that went away
	 */
	public CaseLines withoutWhatIsGone() {
		Set<Integer> wrong = new TreeSet<Integer>();
		getMistakes().stream().filter(each -> each.getProblem().isAboutNodesAbove()).forEach(each -> wrong.add(each.getLine()));
		if (wrong.isEmpty()) {
			return this;
		}
		List<Line> left = new ArrayList<Line>();
		for (int i = 0; i < lines.size() - 1; i++) {
			if (!isText() && !wrong.contains(i)) {
				left.add(lines.get(i));
			}
		}
		if (isText() && own != null) {
			double[] same = new double[own.size()]; // nobody can tell what the chances are now
			Arrays.fill(same, 1.0 / own.size());
			return ofStates(own, same, parents, locale);
		}
		left.add(isText() || wrong.contains(lines.size() - 1) ? startingLine() : lines.get(lines.size() - 1));
		return withLines(left);
	}

	/** @return whether the last line is the same in both, and not a text */
	public boolean endsLike(CaseLines other) {
		return !lines.isEmpty() && !other.lines.isEmpty() && lines.get(lines.size() - 1).equals(other.lines.get(other.lines.size() - 1));
	}

	/** For a scale without an end too, where a user would have to type the numbers. */
	private Line startingLine() {
		NumericType type = type();
		double low = type.getLow();
		double high = type.getHigh();
		low = !Double.isInfinite(low) ? low : Double.isInfinite(high) ? 0 : high - 1;
		high = !Double.isInfinite(high) ? high : low + 1;
		String first = write(whole ? low : tidy(low / 2 + high / 2), locale);
		String second = write(whole ? high : tidy(high / 5 - low / 5), locale);
		return new Line(Collections.<Condition>emptyList(), whole ? Shape.UNIFORM : Shape.NORMAL, first, second, "");
	}

	/**
	 * @param states the new name of each state of the node that gets one
	 * @return these lines with another name for a node above, also where a formula or a text can't be read
	 */
	public CaseLines renamed(String oldName, String newName, Map<String, String> states) {
		if (isText()) {
			String typed = renamed(text.typed, oldName, newName, states);
			return ofText(own, scale, whole, typed, renamed(text.read, oldName, newName, states), text.scale, parents, locale);
		}
		List<Line> changed = new ArrayList<Line>();
		for (Line line : lines) {
			List<Condition> when = new ArrayList<Condition>();
			for (Condition each : line.when) {
				when.add(!each.parent.equals(oldName) ? each
						: new Condition(newName, each.relation, states.getOrDefault(each.state, each.state), each.low, each.high));
			}
			changed.add(!line.chances.isEmpty() ? line.with(when) : new Line(when, line.shape, renamed(line.first, oldName, newName, states),
					renamed(line.second, oldName, newName, states), renamed(line.read, oldName, newName, states)));
		}
		return withLines(changed);
	}

	private static String renamed(String typed, String oldName, String newName, Map<String, String> states) {
		StringBuffer now = new StringBuffer();
		Matcher word = WORDS.matcher(typed);
		while (word.find()) {
			String name = word.group(1) != null ? word.group(1) : word.group(2);
			boolean call = word.group(1) != null && typed.substring(word.end()).trim().startsWith("(");
			Matcher comparison = COMPARED.matcher(typed.substring(0, word.start()));
			String compared = !comparison.find() ? null : comparison.group(1) != null ? comparison.group(1) : comparison.group(2);
			String other = name == null || call ? null
					: compared == null ? name.equals(oldName) && canBeNode(word, typed) ? written(newName) : null
					: compared.equals(oldName) && states.containsKey(name) ? written(states.get(name)) : null;
			word.appendReplacement(now, Matcher.quoteReplacement(other == null ? word.group() : other));
		}
		return word.appendTail(now).toString();
	}

	/**
	 * A node can have the name of a word of the language, and then it stands in back-quotes.
	 * @param word a match of {@link #WORDS} in the text
	 * @return false for the <i>mean</i> of <code>normal(mean: 5, sd: 2)</code>, and for <code>case</code>
	 */
	private static boolean canBeNode(Matcher word, String text) {
		return word.group(1) == null
				|| !DistributionText.isKeyword(word.group(1)) && !text.substring(word.end()).trim().startsWith(":");
	}

	CaseLines withLines(List<Line> changed) {
		return new CaseLines(own, scale, whole, Collections.unmodifiableList(changed), parents, locale);
	}

	private CaseLines withLine(int line, Line changed) {
		List<Line> copy = new ArrayList<Line>(lines);
		copy.set(line, changed);
		return withLines(copy);
	}

	/** @return these lines with another text in this field of the scale or of the first line */
	public CaseLines with(Field field, String text) {
		return with(0, field, text);
	}

	/** @return these lines with another text in this field */
	public CaseLines with(int line, Field field, String typed) {
		if (field == Field.TEXT) {
			return ofText(own, scale, whole, typed.trim(), text.read, text.scale, parents, locale);
		}
		if (!field.isScale()) {
			return withLine(line, lines.get(line).with(field, typed.trim()));
		}
		Map<Field, String> changed = new EnumMap<Field, String>(scale);
		changed.put(field, typed.trim());
		return isText() ? textWith(changed, whole, parents) : new CaseLines(own, changed, whole, lines, parents, locale);
	}

	/** @return these lines with other conditions in this one, which isn't the last; they can't be empty */
	public CaseLines withWhen(int line, List<Condition> when) {
		if (line == lines.size() - 1 || when.isEmpty()) {
			throw new IllegalArgumentException("Only the last line has no conditions");
		}
		return withLine(line, lines.get(line).with(when));
	}

	/**
	 * @return these lines and a new one before the last. It has the numbers of the last one, so no belief changes until one is
	 *         typed. Without a node above, there is no case to add
	 */
	public CaseLines withNewLine() {
		if (parents.isEmpty()) {
			return this;
		}
		Line last = lines.get(lines.size() - 1);
		List<Line> changed = new ArrayList<Line>(lines);
		changed.add(lines.size() - 1, new Line(Collections.singletonList(nextCondition()), last.shape, last.first, last.second,
				last.read));
		return withLines(changed);
	}

	/** The first state that no line has for itself; else half of the scale of a number; else the first state again. */
	private Condition nextCondition() {
		for (Parent parent : parents) {
			for (String state : parent.isNumber() ? Collections.<String>emptyList() : parent.states) {
				Condition condition = Condition.state(parent.name, Relation.IS, state);
				if (lines.stream().noneMatch(line -> line.when.equals(Collections.singletonList(condition)))) {
					return condition;
				}
			}
		}
		for (Parent parent : parents) {
			if (parent.isNumber()) {
				return firstCondition(parent);
			}
		}
		return firstCondition(parents.get(0));
	}

	/** @return a condition to start with, for this node */
	public Condition firstCondition(Parent parent) {
		if (!parent.isNumber()) {
			return Condition.state(parent.name, Relation.IS, parent.states.get(0));
		}
		double low = parent.type.getLow();
		double high = parent.type.getHigh();
		double middle = Double.isInfinite(low) ? Double.isInfinite(high) ? 0 : high : Double.isInfinite(high) ? low : low / 2 + high / 2;
		return Condition.number(parent.name, Relation.BELOW, "", write(parent.type.isWhole() ? Math.rint(middle) : tidy(middle), locale));
	}

	/** @return these lines without this one, which isn't the last */
	public CaseLines withoutLine(int line) {
		if (line == lines.size() - 1) {
			throw new IllegalArgumentException("The last line can't go away");
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.remove(line);
		return withLines(changed);
	}

	/** @return these lines with this one at another place; the last one stays the last */
	public CaseLines withLineMoved(int from, int to) {
		int last = lines.size() - 1;
		if (from == to || from >= last || to < 0 || to >= last) {
			return this;
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.add(to, changed.remove(from));
		return withLines(changed);
	}

	/** @return these lines for whole numbers only, or not; a normal distribution has none */
	public CaseLines withWhole(boolean only) {
		boolean now = only && !hasNormal();
		return isText() ? textWith(scale, now, parents) : new CaseLines(own, scale, now, lines, parents, locale);
	}

	public CaseLines withShape(Shape other) {
		return withShape(0, other);
	}

	/**
	 * @return these lines with another shape in this one, whose numbers stand for about the same values. A uniform goes from the
	 *         lowest to the highest, or, where there is no end, two standard deviations from the average. A formula can't be
	 *         turned into that, so its shape starts with the numbers for the scale
	 */
	public CaseLines withShape(int line, Shape other) {
		Line old = lines.get(line);
		if (other == old.shape || other == Shape.NORMAL && whole) {
			return this;
		}
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		double first = number(old.first);
		double second = number(old.second);
		double[] numbers;
		if (other == Shape.UNIFORM) {
			// the ends as they are: rounded, they could lie outside themselves
			numbers = new double[] { Double.isInfinite(low) ? tidy(first - 2 * second) : low,
					Double.isInfinite(high) ? tidy(first + 2 * second) : high };
		} else {
			numbers = new double[] { tidy((first + second) / 2), tidy((second - first) / 5) };
			if (Double.isNaN(numbers[0]) && !Double.isInfinite(high - low) && low < high) {
				numbers = new double[] { tidy(low / 2 + high / 2), tidy(high / 5 - low / 5) };
			}
		}
		// what can't be read stays as it is
		return withLine(line, new Line(old.when, other, Double.isNaN(numbers[0]) ? old.first : write(numbers[0], locale),
				Double.isNaN(numbers[1]) ? old.second : write(numbers[1], locale), old.read));
	}

	/** Two are equal when the user sees the same; the nodes above don't count. */
	@Override
	public boolean equals(Object other) {
		return other instanceof CaseLines && scale.equals(((CaseLines) other).scale) && whole == ((CaseLines) other).whole
				&& lines.equals(((CaseLines) other).lines) && isText() == ((CaseLines) other).isText()
				&& (!isText() || text.typed.equals(((CaseLines) other).text.typed));
	}

	@Override
	public int hashCode() {
		return Objects.hash(scale, lines);
	}

	/** @return whether the average and the standard deviation are the ones that a scale starts with */
	public boolean hasStartingNumbers() {
		CaseLines starting = following();
		return starting != null && equals(starting);
	}

	/**
	 * @return these lines with the starting numbers for their scale, or null if there are none: an end is empty or wrong, or there
	 *         are several lines
	 */
	public CaseLines following() {
		if (isText()) {
			CaseLines following = asLines() == null ? null : asLines().following();
			return following == null ? null : following.asText();
		}
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		if (lines.size() > 1 || getShape() != Shape.NORMAL || !(low < high) || Double.isInfinite(low) || Double.isInfinite(high)) {
			return null;
		}
		return with(Field.FIRST, write(tidy(low / 2 + high / 2), locale)).with(Field.SECOND, write(tidy(high / 5 - low / 5), locale));
	}

	/** 0.1 + 0.2 is 0.3 for a user. */
	private static double tidy(double value) {
		return Double.isNaN(value) || Double.isInfinite(value) ? value
				: new BigDecimal(value).round(new java.math.MathContext(12, RoundingMode.HALF_EVEN)).doubleValue();
	}

	/** @return what is wrong: first in the scale, then line by line; empty if nothing is. A field has one mistake at most */
	public List<Mistake> getMistakes() {
		List<Mistake> mistakes = getMistakesOfScale();
		if (isText()) {
			Mistake inText = mistakeInText();
			if (inText != null) {
				mistakes.add(inText);
			}
			return mistakes;
		}
		for (int line = 0; line < lines.size(); line++) {
			for (Condition condition : lines.get(line).when) {
				Mistake mistake = condition == limitOf(line) ? mistakeInLimit(line) : mistakeIn(line, condition);
				if (mistake != null) {
					mistakes.add(mistake);
					break;
				}
			}
			addMistakes(line, mistakes);
		}
		return mistakes;
	}

	private List<Mistake> getMistakesOfScale() {
		List<Mistake> mistakes = new ArrayList<Mistake>();
		for (Field field : new Field[] { Field.LOWEST, Field.HIGHEST }) {
			Problem problem = scale.get(field).isEmpty() ? null : problemOfNumber(scale.get(field), whole);
			if (problem != null) {
				mistakes.add(new Mistake(-1, field, problem));
			}
		}
		if (mistakes.isEmpty() && end(Field.LOWEST) >= end(Field.HIGHEST)) {
			mistakes.add(new Mistake(-1, Field.HIGHEST, Problem.ENDS_ORDER));
		}
		return mistakes;
	}

	private Mistake mistakeInText() {
		String asked = pointForThousands(text.typed, numbersIn(text.read));
		if (asked != null) {
			Matcher number = WORDS.matcher(text.typed);
			while (number.find() && !number.group().equals(asked)) {
				continue;
			}
			return mistakeOfPoint(-1, Field.TEXT, asked).at(number.start(), number.end());
		}
		if (text.wrong == null) { // the lines know more than the parser: a standard deviation of 0, for example
			List<Mistake> inLines = lines.isEmpty() ? Collections.<Mistake>emptyList()
					: new CaseLines(own, scale, whole, lines, parents, locale).getMistakes();
			return inLines.isEmpty() ? null : new Mistake(-1, Field.TEXT, inLines.get(0).problem, inLines.get(0).about, null, null);
		}
		int at = text.wrong.getPosition() < 0 ? text.typed.length() : Math.min(text.wrong.getPosition(), text.typed.length());
		Mistake name = mistakeInName(DistributionText.place(text.typed, at), at);
		Mistake comma = name != null ? name : mistakeOfComma(-1, Field.TEXT, text.typed);
		if (name == null && comma != null) {
			Matcher number = Pattern.compile("[0-9]+(?:,[0-9]+)+").matcher(text.typed);
			return number.find() ? comma.at(number.start(), number.end()) : comma;
		}
		return comma != null ? comma : new Mistake(-1, Field.TEXT, Problem.NOT_A_FORMULA, text.typed.substring(at)).from(at, text.typed);
	}

	/** @return what is wrong with the name at which the text can't be read any more, or null if it isn't a name that is wrong */
	private Mistake mistakeInName(Place place, int at) {
		String name = place.getName();
		if (name == null) {
			return null;
		}
		if (place.isDistribution()) {
			return name.equals("normal") && whole ? new Mistake(-1, Field.TEXT, Problem.NORMAL_NOT_WHOLE).at(at, place.getEnd())
					: distributions().contains(name) ? null
							: wrongName(Problem.UNKNOWN_DISTRIBUTION, Arrays.asList(name), closestDistribution(name, distributions()), place, at);
		}
		Parent compared = place.getCompared() == null ? null : parent(place.getCompared());
		if (compared != null && !compared.isNumber()) {
			return compared.states.contains(name) ? null
					: wrongName(Problem.STATE_GONE, Arrays.asList(compared.name, name), closest(name, compared.states), place, at);
		}
		Parent parent = parent(name);
		if (parent != null) {
			return parent.isNumber() ? null : new Mistake(-1, Field.TEXT, Problem.HAS_STATES, name, parent.states.get(0)).at(at, place.getEnd());
		}
		if (FUNCTIONS.contains(name) || distributions().contains(name)) {
			return null; // something is wrong around it
		}
		for (Parent each : parents) { // the long name instead of the short one
			String longName = each.description;
			if (longName != null && !longName.trim().isEmpty() && !longName.equals(each.name) && text.typed.startsWith(longName, at)) {
				return new Mistake(-1, Field.TEXT, Problem.UNKNOWN_NAME, Collections.singletonList(longName), each.name,
						text.typed.substring(0, at) + written(each.name) + text.typed.substring(at + longName.length()))
								.at(at, at + longName.length());
			}
		}
		List<String> names = new ArrayList<String>();
		parents.forEach(each -> names.add(each.name));
		return wrongName(Problem.UNKNOWN_NAME, Arrays.asList(name), closest(name, names), place, at);
	}

	/**
	 * The names that a field can use and that begin like the word before the caret, or whose long name does. A formula can use the
	 * numbers above; the text all nodes above, and after <code>Type =</code> the states of Type.
	 * @param field {@link Field#FIRST}, {@link Field#SECOND} or {@link Field#TEXT}
	 * @return none if there is no word, if it is one of the language, such as <code>or</code>, or if it is already the only name
	 */
	public List<Name> getNames(Field field, String typed, int caret) {
		String before = typed.substring(0, caret);
		boolean quoted = before.chars().filter(each -> each == '`').count() % 2 == 1; // one that isn't closed yet
		Matcher word = WORD.matcher(before);
		boolean inside = caret < typed.length() && (Character.isLetterOrDigit(typed.charAt(caret)) || typed.charAt(caret) == '_');
		if (inside || !quoted && !word.find()) {
			return Collections.emptyList();
		}
		int start = quoted ? before.lastIndexOf('`') : word.start();
		String begin = before.substring(quoted ? start + 1 : start);
		Matcher comparison = field == Field.TEXT ? COMPARED.matcher(before.substring(0, start)) : null;
		Parent compared = comparison == null || !comparison.find() ? null
				: parent(comparison.group(1) != null ? comparison.group(1) : comparison.group(2));
		if (compared == null && !quoted && (DistributionText.isKeyword(begin) || distributions().contains(begin) || FUNCTIONS.contains(begin))) {
			return Collections.emptyList(); // Enter after it goes to the next line, and mustn't put in a name
		}
		List<Name> names = new ArrayList<Name>();
		if (compared != null && !compared.isNumber()) {
			compared.states.stream().filter(each -> begins(each, begin))
					.forEach(each -> names.add(new Name(start, each, null, Part.state(compared.name, Relation.IS, each).toString()
							.substring(written(compared.name).length() + " = ".length()))));
		} else {
			for (Parent each : parents) {
				String longName = each.description == null || each.description.trim().isEmpty() || each.description.equals(each.name) ? null
						: each.description;
				if ((field == Field.TEXT || each.isNumber()) && (begins(each.name, begin) || longName != null && begins(longName, begin))) {
					names.add(new Name(start, each.name, longName, written(each.name)));
				}
			}
		}
		names.sort((a, b) -> Boolean.compare(b.name.equals(begin), a.name.equals(begin))); // what is there already comes first
		return names.size() == 1 && names.get(0).written.equals(before.substring(start)) ? Collections.<Name>emptyList() : names;
	}

	private List<String> distributions() {
		return own == null ? DISTRIBUTIONS : DISTRIBUTIONS_OF_STATES;
	}

	private static boolean begins(String name, String begin) {
		return name.regionMatches(true, 0, begin, 0, begin.length());
	}

	/** A lognormal isn't a normal that was typed wrong. */
	private static String closestDistribution(String name, List<String> distributions) {
		String close = closest(name, distributions);
		return close == null || name.contains(close) ? null : close;
	}

	private Mistake wrongName(Problem problem, List<String> about, String close, Place place, int at) {
		return new Mistake(-1, Field.TEXT, problem, about, close, close == null ? null
				: text.typed.substring(0, at) + (problem == Problem.UNKNOWN_DISTRIBUTION ? close : written(close))
						+ text.typed.substring(place.getEnd())).at(at, place.getEnd());
	}

	private Problem problemOfNumber(String text, boolean mustBeWhole) {
		return problemOf(text, mustBeWhole, locale);
	}

	private void addMistakes(int line, List<Mistake> mistakes) {
		Line checked = lines.get(line);
		if (own != null) {
			addMistakesOfChances(line, mistakes);
			return;
		}
		Mistake inFirst = mistakeInFormula(line, Field.FIRST, checked.first);
		Mistake inSecond = mistakeInFormula(line, Field.SECOND, checked.second);
		double first = number(checked.first); // NaN for a formula, for which nothing below is true
		double second = number(checked.second);
		if (checked.shape == Shape.NORMAL) {
			if (inSecond == null && second <= 0) {
				inSecond = new Mistake(line, Field.SECOND, Problem.DEVIATION_NOT_POSITIVE);
			}
		} else {
			double low = end(Field.LOWEST);
			double high = end(Field.HIGHEST);
			if (inFirst == null && (first < low || first > high)) {
				inFirst = new Mistake(line, Field.FIRST, Problem.OUTSIDE_THE_ENDS);
			}
			if (inSecond == null && (whole ? first > second : first >= second)) {
				inSecond = new Mistake(line, Field.SECOND, Problem.UNIFORM_ORDER);
			} else if (inSecond == null && (second < low || second > high)) {
				inSecond = new Mistake(line, Field.SECOND, Problem.OUTSIDE_THE_ENDS);
			}
		}
		for (Mistake each : new Mistake[] { inFirst, inSecond }) {
			if (each != null) {
				mistakes.add(each);
			}
		}
	}

	private Parent parent(String name) {
		return parents.stream().filter(each -> each.name.equals(name)).findFirst().orElse(null);
	}

	private Mistake mistakeIn(int line, Condition condition) {
		Parent parent = parent(condition.parent);
		if (parent == null) {
			return new Mistake(line, Field.WHEN, Problem.PARENT_GONE, condition.parent);
		}
		if (parent.isNumber() == condition.isState()) {
			return new Mistake(line, Field.WHEN, Problem.OTHER_VALUES, condition.parent);
		}
		if (condition.isState()) {
			return parent.states.contains(condition.state) ? null
					: new Mistake(line, Field.WHEN, Problem.STATE_GONE, condition.parent, condition.state);
		}
		Problem low = condition.relation == Relation.BELOW ? null : problemOfNumber(condition.low, false); // below 2.5 has a meaning for whole numbers too
		Problem high = condition.relation == Relation.FROM ? null : problemOfNumber(condition.high, false);
		Problem problem = low != null ? low : high != null ? high
				: condition.relation == Relation.BETWEEN && (number(condition.low) > number(condition.high)
						|| number(condition.low) == number(condition.high)
								&& !(parent.isWhole() && number(condition.low) == Math.rint(number(condition.low)))) ? Problem.UNIFORM_ORDER : null;
		return problem == null ? null : new Mistake(line, Field.WHEN, problem);
	}

	private Mistake mistakeInFormula(int line, Field field, String text) {
		if (!Double.isNaN(number(text)) || text.isEmpty() || isTwoWays(text)) {
			Problem problem = problemOfNumber(text, whole && getShape(line) == Shape.UNIFORM);
			return problem == null ? null : new Mistake(line, field, problem);
		}
		String asked = pointForThousands(text, numbersIn(lines.get(line).read));
		if (asked != null) {
			return mistakeOfPoint(line, field, asked);
		}
		int wrongFrom;
		try {
			expression(text);
			return null;
		} catch (NumericModelException e) {
			wrongFrom = e.getPosition();
		}
		Mistake name = mistakeInNames(line, field, text);
		if (name != null) {
			return name;
		}
		Mistake comma = mistakeOfComma(line, field, text);
		if (comma != null) {
			return comma;
		}
		if (parents.stream().noneMatch(Parent::isNumber)) {
			return new Mistake(line, field, Problem.NOT_A_NUMBER);
		}
		return new Mistake(line, field, Problem.NOT_A_FORMULA, wrongFrom < 0 ? "" : text.substring(Math.min(wrongFrom, text.length())));
	}

	private Mistake mistakeOfPoint(int line, Field field, String asked) {
		String without = asked.replace(".", "");
		return asked.length() - without.length() > 1 ? new Mistake(line, field, Problem.TWO_WAYS) // 12.500.000 is only one number
				: new Mistake(line, field, Problem.POINT_TWO_WAYS, asked, without, withDecimals(asked));
	}

	/** @return that a comma is used where a formula has a point, if it can be read without; else null */
	private Mistake mistakeOfComma(int line, Field field, String text) {
		if (hasThousands(field, text)) { // no button here: 1.000 would be 1
			return new Mistake(line, field, Problem.TWO_WAYS);
		}
		Matcher comma = Pattern.compile("[0-9]+,[0-9]+").matcher(text);
		StringBuffer withPoints = new StringBuffer();
		String first = null;
		while (comma.find()) {
			String number = withDecimals(comma.group().replace(',', '.'));
			first = first == null ? number : first;
			comma.appendReplacement(withPoints, number);
		}
		if (first != null && canBeRead(field, comma.appendTail(withPoints).toString())) {
			return new Mistake(line, field, Problem.DECIMAL_COMMA, Collections.<String>emptyList(), first, withPoints.toString());
		}
		return null;
	}

	private static List<String> numbersIn(String formula) {
		List<String> numbers = new ArrayList<String>();
		Matcher words = WORDS.matcher(formula);
		while (words.find()) {
			if (words.group(1) == null && words.group(2) == null) {
				numbers.add(words.group());
			}
		}
		return numbers;
	}

	/**
	 * Finds a number such as 1.000 that was typed in a formula where a point separates thousands: it would be 1 without a word.
	 * A number that came like that from a file is right.
	 * @return the first one, or null if there is none
	 */
	private String pointForThousands(String formula, List<String> fromFile) {
		return numbersIn(formula).stream().filter(each -> isTwoWays(each) && !fromFile.contains(each)).findFirst().orElse(null);
	}

	/**
	 * Writes a number so that nobody takes its point for a sign for thousands: 1.000 as 1.0, and 14.125 as 14.1250.
	 * @param number with one decimal point
	 */
	private String withDecimals(String number) {
		String shortest = number.replaceAll("0+$", "");
		return shortest.endsWith(".") || isTwoWays(shortest) ? shortest + "0" : shortest;
	}

	/** Whether a formula only has to lose its signs for thousands (and get its decimal points) to be read. */
	private boolean hasThousands(Field field, String text) {
		Matcher number = Pattern.compile("[0-9]+(?:,[0-9]+)+").matcher(text);
		StringBuffer without = new StringBuffer();
		boolean found = false;
		while (number.find()) {
			boolean thousands = isTwoWays(number.group());
			found |= thousands;
			number.appendReplacement(without, number.group().replace(",", thousands ? "" : "."));
		}
		return found && canBeRead(field, number.appendTail(without).toString());
	}

	private boolean canBeRead(Field field, String formula) {
		try {
			if (field == Field.TEXT) {
				if (own != null) {
					NumericParser.discrete(formula, own, types());
				} else {
					NumericParser.numeric(formula, whole ? NumericType.INT : NumericType.REAL, types());
				}
			} else {
				expression(formula);
			}
			return true;
		} catch (NumericModelException e) {
			return false;
		}
	}

	/** @return the nodes above that no line, formula or text uses, in their order; empty while something is wrong */
	public List<String> getUnused() {
		if (!getMistakes().isEmpty()) {
			return Collections.emptyList();
		}
		Set<String> used = new HashSet<String>();
		toPart(null).getDistribution().getParents().forEach(each -> used.add(each.getName()));
		return parents.stream().map(Parent::getName).filter(each -> !used.contains(each)).collect(Collectors.toList());
	}

	/** @return whether the engine has read the line with this name, so that the node was above it then */
	private boolean hadName(int line, String name) {
		Matcher words = WORDS.matcher(lines.get(line).read);
		while (words.find()) {
			if ((name.equals(words.group(1)) || name.equals(words.group(2))) && canBeNode(words, lines.get(line).read)) {
				return true;
			}
		}
		return false;
	}

	/** @return the first name in the formula that it can't use, or null */
	private Mistake mistakeInNames(int line, Field field, String text) {
		for (Parent parent : parents) { // the long name instead of the short one
			if (parent.isNumber() && parent.description != null && !parent.description.trim().isEmpty()
					&& !parent.description.equals(parent.name)) {
				String corrected = text.replace(parent.description, written(parent.name));
				if (!corrected.equals(text) && canBeRead(field, corrected)) {
					return new Mistake(line, field, Problem.UNKNOWN_NAME, Collections.singletonList(parent.description), parent.name,
							corrected);
				}
			}
		}
		Matcher words = WORDS.matcher(text);
		while (words.find()) {
			String name = words.group(1) != null ? words.group(1) : words.group(2);
			if (name == null || words.group(1) != null && text.substring(words.end()).trim().startsWith("(") && FUNCTIONS.contains(name)) {
				continue;
			}
			Parent parent = parent(name);
			if (parent != null && !parent.isNumber()) {
				return new Mistake(line, field, Problem.HAS_STATES, name);
			}
			if (parent == null) {
				if (parents.stream().noneMatch(Parent::isNumber) && !hadName(line, name)) {
					return new Mistake(line, field, Problem.NOT_A_NUMBER); // no name would do
				}
				String close = closest(name);
				return new Mistake(line, field, Problem.UNKNOWN_NAME, Collections.singletonList(name), close,
						close == null ? null : text.substring(0, words.start()) + written(close) + text.substring(words.end()));
			}
		}
		return null;
	}

	private static String written(String name) {
		return new ParentReference(name, null).toString();
	}

	/** @return the one number above whose name is close to this one, or null if there is none, or more than one */
	private String closest(String name) {
		List<String> numbers = new ArrayList<String>();
		parents.stream().filter(Parent::isNumber).forEach(each -> numbers.add(each.name));
		return closest(name, numbers);
	}

	private static String closest(String name, List<String> names) {
		String found = null;
		int least = Math.max(1, name.length() / 3) + 1;
		boolean twice = false;
		for (String each : names) {
			int distance = distance(name.toLowerCase(Locale.ROOT), each.toLowerCase(Locale.ROOT));
			twice = distance == least ? found != null : distance > least && twice;
			if (distance < least) {
				least = distance;
				found = each;
			}
		}
		return twice ? null : found;
	}

	/** How many letters must be typed, taken away, changed, or swapped with the next one. */
	private static int distance(String a, String b) {
		int[][] steps = new int[a.length() + 1][b.length() + 1];
		for (int i = 0; i <= a.length(); i++) {
			for (int j = 0; j <= b.length(); j++) {
				if (i == 0 || j == 0) {
					steps[i][j] = i + j;
					continue;
				}
				int same = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				steps[i][j] = Math.min(Math.min(steps[i - 1][j], steps[i][j - 1]) + 1, steps[i - 1][j - 1] + same);
				if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
					steps[i][j] = Math.min(steps[i][j], steps[i - 2][j - 2] + 1);
				}
			}
		}
		return steps[a.length()][b.length()];
	}

	/** @return the end, infinite if the field is empty, NaN if it can't be read */
	private double end(Field field) {
		return !scale.get(field).isEmpty() ? number(scale.get(field))
				: field == Field.LOWEST ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
	}

	/** @return the number, typed with a point or a comma; NaN if it isn't one */
	private double number(String typed) {
		return number(typed, locale);
	}

	private static double number(String typed, Locale locale) {
		String text = typed.replace(',', '.');
		return isTwoWays(typed, locale) || !NUMBER.matcher(text).matches() || Double.isInfinite(Double.parseDouble(text)) ? Double.NaN
				: Double.parseDouble(text) + 0.0;
	}

	/** Whether it looks like thousands in the user's language, such as 1,000 in English and 1.000 in Portuguese. */
	private boolean isTwoWays(String text) {
		return isTwoWays(text, locale);
	}

	/** @return the number that was typed, with a comma or a point for the decimals; NaN if {@link #problemOf} says that it isn't one */
	public static double read(String typed, Locale locale) {
		return number(typed.trim(), locale);
	}

	/** @return what is wrong with a number that was typed by itself, or null */
	public static Problem problemOf(String typed, boolean mustBeWhole, Locale locale) {
		String text = typed.trim();
		if (text.isEmpty()) {
			return Problem.EMPTY;
		}
		double value = number(text, locale);
		return isTwoWays(text, locale) ? Problem.TWO_WAYS : Double.isNaN(value) ? Problem.NOT_A_NUMBER
				: mustBeWhole && value != Math.rint(value) ? Problem.NOT_WHOLE : null;
	}

	private static boolean isTwoWays(String text, Locale locale) {
		char thousands = DecimalFormatSymbols.getInstance(locale).getDecimalSeparator() == ',' ? '.' : ',';
		return text.matches("[-+]?[1-9][0-9]{0,2}(" + Pattern.quote(String.valueOf(thousands)) + "[0-9]{3})+");
	}

	/**
	 * How many cases each line is used for. A line with a condition on a number takes only a part of a case, so that the lines
	 * after it are used in that case too.
	 * @return one for each line, or null if something is wrong in a condition or there are too many combinations to count
	 */
	public List<Use> getUses() {
		Map<Parent, Integer> named = new LinkedHashMap<Parent, Integer>(); // with the present state of each
		for (int line = 0; line < lines.size(); line++) {
			for (Condition condition : lines.get(line).when) {
				if (mistakeIn(line, condition) != null) {
					return null;
				}
				if (condition.isState()) {
					named.put(parent(condition.parent), 0);
				}
			}
		}
		double combinations = 1;
		double others = 1; // each combination of the nodes that no line names has the same line
		for (Parent parent : parents) {
			if (named.containsKey(parent)) {
				combinations *= parent.states.size();
			} else if (!parent.isNumber()) {
				others *= parent.states.size();
			}
		}
		if (combinations > MOST_COUNTED || combinations * others > Long.MAX_VALUE / 2) {
			return null;
		}
		long[] cases = new long[lines.size()];
		boolean[] part = new boolean[lines.size()];
		for (int i = 0; i < combinations; i++) {
			count(named, (long) others, cases, part);
			for (Map.Entry<Parent, Integer> each : named.entrySet()) { // the next combination
				each.setValue((each.getValue() + 1) % each.getKey().states.size());
				if (each.getValue() > 0) {
					break;
				}
			}
		}
		List<Use> uses = new ArrayList<Use>();
		for (int line = 0; line < cases.length; line++) {
			uses.add(new Use(cases[line], part[line]));
		}
		return uses;
	}

	private void count(Map<Parent, Integer> combination, long size, long[] cases, boolean[] part) {
		boolean partTaken = false;
		for (int line = 0; line < cases.length; line++) {
			boolean onNumber = false;
			boolean matches = true;
			for (Condition condition : lines.get(line).when) {
				onNumber |= !condition.isState();
				if (condition.isState()) {
					Parent parent = parent(condition.parent);
					boolean same = parent.states.get(combination.get(parent)).equals(condition.state);
					matches &= same == (condition.relation == Relation.IS);
				}
			}
			if (matches) {
				partTaken |= onNumber;
				cases[line] += size;
				part[line] |= partTaken;
				if (!onNumber) {
					return;
				}
			}
		}
	}

	/** @return how many cases there are: combinations of the states above; at most {@link Long#MAX_VALUE} */
	public long getCaseCount() {
		double count = 1;
		for (Parent parent : parents) {
			count *= parent.isNumber() ? 1 : parent.states.size();
		}
		return (long) count;
	}

	/**
	 * @param before the number as it is now, whose steps stay as many and as fixed; null for a new one
	 * @return what the node's table is calculated from
	 * @throws NumericModelException if something is wrong, see {@link #getMistakes()}
	 */
	public NumericPart toPart(NumericPart before) {
		if (!getMistakes().isEmpty()) {
			throw new NumericModelException("The fields have mistakes: " + getMistakes());
		}
		NumericType type = type();
		List<Double> edges = before == null ? Collections.<Double>emptyList() : before.getUserEdges();
		int bins = before == null ? NumericPart.DEFAULT_BINS : before.getWantedBins();
		if (isText()) {
			return own != null ? NumericPart.discrete(text.distribution) : NumericPart.numeric(type, text.distribution, edges, bins);
		}
		StringBuilder written = new StringBuilder(lines.size() == 1 ? "" : "case { ");
		List<Line> all = asWritten(lines, wholeOnes(parents), locale);
		for (int i = 0; i < all.size(); i++) {
			Line line = all.get(i);
			if (i < all.size() - 1) {
				for (int j = 0; j < line.when.size(); j++) {
					written.append(j == 0 ? "" : " and ").append(part(line.when.get(j)));
				}
				written.append(" -> ").append(body(line, type)).append("; ");
			} else {
				written.append(i == 0 ? "" : "else -> ").append(body(line, type)).append(i == 0 ? "" : " }");
			}
		}
		return own != null ? NumericPart.discrete(NumericParser.discrete(written.toString(), own, types()))
				: NumericPart.numeric(type, NumericParser.numeric(written.toString(), type, types()), edges, bins);
	}

	private Part part(Condition condition) {
		return condition.isState() ? Part.state(condition.parent, condition.relation, condition.state)
				: Part.number(condition.parent, condition.relation, number(condition.low), number(condition.high));
	}

	private NumericType type() {
		double low = end(Field.LOWEST);
		double high = end(Field.HIGHEST);
		return (whole ? NumericType.whole(low, high) : NumericType.real(low, high)).withUnit(scale.get(Field.UNIT));
	}

	private ParentTypes types() {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (Parent parent : parents) {
			if (parent.isNumber()) {
				numbers.put(parent.name, parent.type);
			} else {
				states.put(parent.name, parent.states);
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private Expression expression(String text) {
		return NumericParser.expression(text, types());
	}

	/** The distribution of a line, in the language. A formula is written again from what was read, so nothing else comes in with it. */
	private String body(Line line, NumericType type) {
		if (own != null) {
			return line.chances.stream().map(each -> new BigDecimal(plain(each).replace(',', '.')).movePointLeft(2).toPlainString())
					.collect(Collectors.joining(", ", "categorical([", "])"));
		}
		String numbers = "(" + argument(line.first) + ", " + argument(line.second) + ")";
		return line.shape == Shape.UNIFORM ? "uniform" + numbers
				: Double.isInfinite(type.getLow()) && Double.isInfinite(type.getHigh()) ? "normal" + numbers
						: "truncate(normal" + numbers + ", " + limit(type.getLow()) + ", " + limit(type.getHigh()) + ")";
	}

	private String argument(String text) {
		double number = number(text);
		return Double.isNaN(number) ? expression(text).toString() : String.valueOf(number);
	}

	private static String limit(double value) {
		return Double.isInfinite(value) ? value < 0 ? "-inf" : "inf" : String.valueOf(value);
	}

	/** @return the values as they come out, with what the ends cut off; null for a formula, or if something is wrong or no value is left */
	private NumericDistribution kept(int line) {
		Line shown = lines.get(line);
		if (Double.isNaN(number(shown.first)) || Double.isNaN(number(shown.second)) || !getMistakes().isEmpty()) {
			return null;
		}
		try {
			NumericType type = type();
			NodeDistribution distribution = NumericParser.numeric(body(shown, type), type, types());
			return distribution.numeric(type, NO_VALUES);
		} catch (NumericModelException e) { // an average far outside the ends
			return null;
		}
	}

	/** @return the numbers above that the formulas of a line use; nothing may be wrong in the lines */
	Set<String> getNumbersIn(int line) {
		Set<String> names = new LinkedHashSet<String>();
		NumericType type = type();
		NumericParser.numeric(body(lines.get(line), type), type, types()).getParents().forEach(each -> names.add(each.getName()));
		return names;
	}

	/**
	 * @param values a value for each number that the line uses
	 * @return the values of a line as they come out, or null if there are none, as for a standard deviation below 0
	 */
	NumericDistribution at(int line, Map<String, Double> values) {
		try {
			NumericType type = type();
			return NumericParser.numeric(body(lines.get(line), type), type, types()).numeric(type, new ParentValues() {
				@Override
				public double number(ParentReference parent) {
					return values.get(parent.getName());
				}

				@Override
				public String state(ParentReference parent) {
					throw new IllegalStateException("A formula uses no states");
				}
			});
		} catch (NumericModelException e) {
			return null;
		}
	}

	/**
	 * Finds a value of a number above at which a line is used: its own conditions allow it, and no line before it takes it away. A
	 * line before it does so if its other conditions are always met where this line is used, which is certain when it has none.
	 * Else the value is still possible in other cases, and stays.
	 * @return this value, or the nearest such one; NaN if there is none
	 */
	double allowed(int line, String number, double value) {
		NumericType type = parent(number).type;
		boolean only = type.isWhole();
		double[] own = part(line, number, only);
		own[0] = Math.max(own[0], type.getLow());
		own[1] = Math.min(own[1], only ? type.getHigh() + 1 : Math.nextUp(type.getHigh()));
		List<double[]> left = Collections.singletonList(own);
		for (int before = 0; before < line; before++) {
			if (lines.get(before).when.stream().allMatch(each -> isAbout(each, number) || isMet(each, lines.get(line).when))) {
				double[] taken = part(before, number, only);
				List<double[]> rest = new ArrayList<double[]>();
				for (double[] each : left) {
					rest.add(new double[] { each[0], Math.min(each[1], taken[0]) });
					rest.add(new double[] { Math.max(each[0], taken[1]), each[1] });
				}
				rest.removeIf(each -> each[0] >= each[1]);
				left = rest;
			}
		}
		double nearest = Double.NaN;
		for (double[] each : left) {
			double here = Math.max(each[0], Math.min(value, only ? each[1] - 1 : each[1]));
			if (each[0] < each[1] && !(Math.abs(here - value) >= Math.abs(nearest - value))) { // also when there is none yet
				nearest = here;
			}
		}
		return nearest;
	}

	private static boolean isAbout(Condition condition, String number) {
		return !condition.isState() && condition.parent.equals(number);
	}

	/** Whether a condition is certainly met where these are. */
	private static boolean isMet(Condition condition, List<Condition> where) {
		return where.stream().anyMatch(each -> each.equals(condition) || each.parent.equals(condition.parent)
				&& each.relation == Relation.IS && condition.relation == Relation.IS_NOT && !each.state.equals(condition.state));
	}

	/** @return from where, and up to below where, the conditions of a line about a number let it be */
	private double[] part(int line, String number, boolean only) {
		double[] part = { Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY };
		for (Condition each : asWritten(Collections.singletonList(lines.get(line)), wholeOnes(parents), locale).get(0).when) {
			if (isAbout(each, number)) {
				double low = each.relation == Relation.BELOW ? Double.NEGATIVE_INFINITY : number(each.low);
				double high = each.relation == Relation.FROM ? Double.POSITIVE_INFINITY : number(each.high);
				part[0] = Math.max(part[0], only ? Math.ceil(low) : low);
				part[1] = Math.min(part[1], only ? Math.ceil(high) : high);
			}
		}
		return part;
	}

	/** @return the ends of the scale, infinite where there is none */
	double[] getEnds() {
		return new double[] { end(Field.LOWEST), end(Field.HIGHEST) };
	}

	/** @return the number as the user's language writes it */
	public String write(double value) {
		return write(value, locale);
	}

	/** @return whether both fields of the line have a plain number, so that something can be said about its values */
	public boolean hasPlainNumbers(int line) {
		return !Double.isNaN(number(lines.get(line).first)) && !Double.isNaN(number(lines.get(line).second));
	}

	public String getMovedAverage() {
		return getMovedAverage(0);
	}

	/**
	 * @return the average that comes out, if the ends move it by more than 1 % of the scale; else, and with an open end, a
	 *         formula or a mistake, null
	 */
	public String getMovedAverage(int line) {
		double length = end(Field.HIGHEST) - end(Field.LOWEST);
		NumericDistribution kept = getShape(line) == Shape.NORMAL && !Double.isInfinite(length) ? kept(line) : null;
		if (kept == null) {
			return null;
		}
		double average = kept.mean();
		return Math.abs(average - number(lines.get(line).first)) > length / 100 ? round(average, length / 1000) : null;
	}

	public String[] getTwoInThree() {
		return getTwoInThree(0);
	}

	/** @return the two values between which about 2 in 3 fall, or null if the line isn't normal, has a formula or something is wrong */
	public String[] getTwoInThree(int line) {
		NumericDistribution kept = getShape(line) == Shape.NORMAL ? kept(line) : null;
		if (kept == null) {
			return null;
		}
		double low = kept.quantile(0.158655);
		double high = kept.quantile(0.841345);
		if (Double.isInfinite(low) || Double.isInfinite(high)) {
			return null;
		}
		return new String[] { round(low, (high - low) / 20), round(high, (high - low) / 20) };
	}

	/** @return the value, rounded to the first decimal place that is smaller than this distance */
	private String round(double value, double distance) {
		int places = distance > 0 ? (int) Math.max(0, Math.ceil(-Math.log10(distance))) : 0; // 0 for 1e30 with 5
		return write(new BigDecimal(value).setScale(places, RoundingMode.HALF_EVEN).doubleValue(), locale);
	}

	// ---- a node with states: chances that change at limits of a number above

	/**
	 * @return the states of the node, or null if it is a number. Its lines have a chance for each state. Lines that differ only in
	 *         where a number above is, one after the other, are the steps of one case: below 80, below 90, and the rest. So each limit
	 *         stands in one line only
	 */
	public List<String> getOwnStates() {
		return own;
	}

	/** @return the chance of a state in a line, in percent, as it was typed */
	public String getChance(int line, int state) {
		return lines.get(line).chances.get(state);
	}

	/** @return these lines with another chance; of two states, the other one gets the rest */
	public CaseLines withChance(int line, int state, String typed) {
		List<String> chances = new ArrayList<String>(lines.get(line).chances);
		chances.set(state, plain(typed));
		if (own.size() == 2 && problemOfChance(plain(typed)) == null) {
			BigDecimal rest = BigDecimal.valueOf(100).subtract(new BigDecimal(plain(typed).replace(',', '.')));
			chances.set(1 - state, write(rest.doubleValue(), locale));
		}
		return withLine(line, new Line(lines.get(line).when, chances));
	}

	/** Without the sign, which the window writes behind each chance. */
	private static String plain(String chance) {
		String text = chance.trim();
		return text.endsWith("%") ? text.substring(0, text.length() - 1).trim() : text;
	}

	private Problem problemOfChance(String chance) {
		Problem problem = problemOfNumber(chance, false);
		return problem != null ? problem : number(chance) < 0 || number(chance) > 100 ? Problem.NOT_A_CHANCE : null;
	}

	private void addMistakesOfChances(int line, List<Mistake> mistakes) {
		BigDecimal sum = BigDecimal.ZERO;
		for (int state = 0; state < own.size(); state++) {
			String chance = getChance(line, state);
			Problem problem = problemOfChance(chance);
			if (problem != null) {
				mistakes.add(new Mistake(line, Field.CHANCE, problem).of(state));
				return;
			}
			sum = sum.add(new BigDecimal(chance.replace(',', '.')));
		}
		if (sum.subtract(BigDecimal.valueOf(100)).abs().doubleValue() > SUM_TOLERANCE) {
			mistakes.add(new Mistake(line, Field.CHANCE, Problem.CHANCES_SUM, write(tidy(sum.doubleValue()), locale)));
		}
	}

	/** In percent; the engine allows a little more. */
	private static final double SUM_TOLERANCE = 0.00009;

	/** @return the number above whose values the limits are: the first one that a line names, or else the first one; null without one */
	public Parent getLimited() {
		Set<String> named = new HashSet<String>();
		lines.forEach(line -> line.when.forEach(each -> named.add(each.parent)));
		return parents.stream().filter(each -> each.isNumber() && named.contains(each.name)).findFirst()
				.orElse(parents.stream().filter(Parent::isNumber).findFirst().orElse(null));
	}

	/** @return the conditions of a line, without the ones on this number */
	private static List<Condition> others(Line line, Parent number) {
		return line.when.stream().filter(each -> !each.parent.equals(number.name)).collect(Collectors.toList());
	}

	/** @return the condition with the limit up to which the line is used, if the next line goes on from there; else null */
	private Condition limitOf(int line) {
		Parent number = own == null || line >= lines.size() - 1 ? null : getLimited();
		if (number == null) {
			return null;
		}
		List<Condition> when = lines.get(line).when;
		List<Condition> others = others(lines.get(line), number);
		Condition last = when.isEmpty() ? null : when.get(when.size() - 1);
		if (when.size() != others.size() + 1 || last.relation != Relation.BELOW || !last.parent.equals(number.name)) {
			return null;
		}
		for (int next = line + 1; next < lines.size(); next++) { // up to the line for the rest
			Line after = lines.get(next);
			if (!others(after, number).equals(others)) {
				return null;
			}
			if (after.when.size() == others.size()) {
				return last;
			}
			if (after.when.size() > others.size() + 1 || after.when.get(others.size()).relation != Relation.BELOW) {
				return null;
			}
		}
		return null;
	}

	/** @return the first line of the case that this line is a step of: the line itself if it has no limit below it */
	public int getCaseStart(int line) {
		int first = line;
		while (first > 0 && limitOf(first - 1) != null) {
			first--;
		}
		return first;
	}

	/** @return the line for the values above all limits of the case that this line is a step of */
	public int getCaseEnd(int line) {
		int last = line;
		while (limitOf(last) != null) {
			last++;
		}
		return last;
	}

	/** @return where the step starts, as the user reads it, or null if it has no limit below it */
	public String getStepStart(int line) {
		return line == 0 || limitOf(line - 1) == null ? null : limitOf(line - 1).high;
	}

	/**
	 * @return where the step ends, or null if no limit is above it. With whole numbers only, a step between two limits ends with the
	 *         last value that counts: 3 to 5, and then from 6 up. The first one is always <i>below</i> its limit
	 */
	public String getStepEnd(int line) {
		Condition limit = limitOf(line);
		if (limit == null) {
			return null;
		}
		double value = number(limit.high);
		return isLastValue(line) && value == Math.rint(value) ? write(value - 1, locale) : limit.high;
	}

	/** @return the value where the next step starts, or NaN if there is none or it can't be read */
	public double getLimitValue(int line) {
		return limitOf(line) == null ? Double.NaN : number(limitOf(line).high);
	}

	/** @return the state with the highest chance in a line, from 0, or -1 if two have it or a chance can't be read */
	public int getMostLikely(int line) {
		int most = -1;
		double highest = -1;
		for (int state = 0; state < own.size(); state++) {
			double chance = number(getChance(line, state));
			if (Double.isNaN(chance)) {
				return -1;
			}
			most = chance > highest ? state : chance == highest ? -1 : most;
			highest = Math.max(chance, highest);
		}
		return most;
	}

	private boolean isLastValue(int line) {
		return getStepStart(line) != null && getLimited().isWhole();
	}

	/** @return these lines with another end of this step, which is where the next one starts */
	public CaseLines withStepEnd(int line, String typed) {
		double value = number(typed.trim());
		String limit = isLastValue(line) && value == Math.rint(value) ? write(value + 1, locale) : typed.trim();
		return withLine(line, lines.get(line).with(withLimit(lines.get(line).when.subList(0, lines.get(line).when.size() - 1), limit)));
	}

	private List<Condition> withLimit(List<Condition> others, String limit) {
		List<Condition> when = new ArrayList<Condition>(others);
		when.add(Condition.number(getLimited().name, Relation.BELOW, "", limit));
		return when;
	}

	private Mistake mistakeInLimit(int line) {
		String typed = limitOf(line).high;
		Problem problem = problemOfNumber(typed, false);
		if (problem != null) {
			return new Mistake(line, Field.LIMIT, problem);
		}
		Parent number = getLimited();
		double before = line == 0 || limitOf(line - 1) == null ? Double.NaN : number(limitOf(line - 1).high);
		if (number(typed) <= before) {
			return new Mistake(line, Field.LIMIT, Problem.LIMIT_ORDER);
		}
		return null;
	}

	/**
	 * The limits that no value of the number passes. They are right, and change nothing: a condition of a file can start at the
	 * lowest value, and the number above can get another scale.
	 */
	public List<Mistake> getLimitsOutside() {
		List<Mistake> outside = new ArrayList<Mistake>();
		Parent number = getLimited();
		for (int line = 0; line < lines.size() && number != null; line++) {
			double limit = getLimitValue(line);
			if (limit <= number.type.getLow() || isAboveAll(limit)) {
				String low = Double.isInfinite(number.type.getLow()) ? "\u2212\u221e" : write(number.type.getLow(), locale);
				String high = Double.isInfinite(number.type.getHigh()) ? "\u221e" : write(number.type.getHigh(), locale);
				outside.add(new Mistake(line, Field.LIMIT, Problem.LIMIT_OUTSIDE, number.name, low, high
						+ (number.getUnit().isEmpty() ? "" : " " + number.getUnit()), getStepEnd(line)));
			}
		}
		return outside;
	}

	/** @return whether the number above has a value in the step of this line; its scale can end before it */
	public boolean isStepPossible(int line) {
		return !(getStepStart(line) != null && isAboveAll(getLimitValue(line - 1))) && !(getLimitValue(line) <= getLimited().type.getLow());
	}

	/** @return whether all values of the number above are below this one */
	private boolean isAboveAll(double limit) {
		Parent number = getLimited();
		return limit >= number.type.getHigh() + (number.isWhole() ? 1 : 0);
	}

	/**
	 * @param line one with a limit
	 * @return these lines without it. The step after it goes on in its place, or this one if no value is after the limit
	 */
	public CaseLines withoutLimit(int line) {
		if (!isAboveAll(getLimitValue(line))) {
			return withoutLine(line);
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.set(line + 1, new Line(lines.get(line + 1).when, lines.get(line).chances));
		changed.remove(line);
		return withLines(changed);
	}

	/** @return the conditions that choose the case of this line, without its limits */
	public List<Condition> getWhenOfCase(int line) {
		int end = getCaseEnd(line);
		return lines.get(end).when;
	}

	/** @return these lines with other conditions for the case of this line, which isn't the last one */
	public CaseLines withWhenOfCase(int line, List<Condition> when) {
		int end = getCaseEnd(line);
		if (end == lines.size() - 1 || when.isEmpty()) {
			throw new IllegalArgumentException("Only the last case has no conditions");
		}
		List<Line> changed = new ArrayList<Line>(lines);
		for (int i = getCaseStart(line); i <= end; i++) {
			changed.set(i, lines.get(i).with(i == end ? when : withLimit(when, limitOf(i).high)));
		}
		return withLines(changed);
	}

	/**
	 * Splits the last step of the case of this line. Both halves have its chances, so no belief changes until one is typed.
	 * @return these lines if there is no number above, or if no value is left between the last limit and the highest value
	 */
	public CaseLines withNewLimit(int line) {
		Parent number = getLimited();
		if (number == null) {
			return this;
		}
		int end = getCaseEnd(line);
		double low = getStepStart(end) == null || Double.isNaN(number(getStepStart(end))) ? number.type.getLow() : number(getStepStart(end));
		double high = number.type.getHigh();
		double middle = Double.isInfinite(low) ? Double.isInfinite(high) ? 0 : high - 1
				: Double.isInfinite(high) ? low + 1 : low / 2 + high / 2;
		middle = number.isWhole() ? Math.ceil(middle) : tidy(middle);
		if (middle <= low || isAboveAll(middle)) {
			return this;
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.add(end, new Line(withLimit(lines.get(end).when, write(middle, locale)), lines.get(end).chances));
		return withLines(changed);
	}

	/**
	 * @return these lines and a new case before the last one, with its steps, so that no belief changes until a number is typed.
	 *         These lines if only the number of the limits is above
	 */
	public CaseLines withNewCase() {
		Parent number = getLimited();
		List<Parent> choose = parents.stream().filter(each -> each != number).collect(Collectors.toList());
		if (choose.isEmpty()) {
			return this;
		}
		Condition condition = null;
		for (Parent parent : choose) {
			for (String state : parent.isNumber() ? Collections.<String>emptyList() : parent.states) {
				Condition each = Condition.state(parent.name, Relation.IS, state);
				if (condition == null && lines.stream().noneMatch(line -> line.when.contains(each))) {
					condition = each;
				}
			}
		}
		List<Condition> when = Collections.singletonList(condition != null ? condition : firstCondition(choose.get(0)));
		int end = lines.size() - 1;
		List<Line> added = new ArrayList<Line>();
		for (int i = getCaseStart(end); i <= end; i++) {
			added.add(lines.get(i).with(i == end ? when : withLimit(when, limitOf(i).high)));
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.addAll(getCaseStart(end), added);
		return withLines(changed);
	}

	/** @return these lines without the case of this line, which isn't the last one */
	public CaseLines withoutCase(int line) {
		int end = getCaseEnd(line);
		if (end == lines.size() - 1) {
			throw new IllegalArgumentException("The last case can't go away");
		}
		List<Line> changed = new ArrayList<Line>(lines);
		changed.subList(getCaseStart(line), end + 1).clear();
		return withLines(changed);
	}

	/** @return these lines with the case of one line at the place of the case of another; the last case stays the last */
	public CaseLines withCaseMoved(int from, int to) {
		if (from < 0 || to < 0 || from >= lines.size() || to >= lines.size()) {
			return this;
		}
		int start = getCaseStart(from);
		int end = getCaseEnd(from);
		if (getCaseEnd(to) == lines.size() - 1 || end == lines.size() - 1 || getCaseStart(to) == start) {
			return this;
		}
		int at = to < from ? getCaseStart(to) : getCaseEnd(to) - (end - start);
		List<Line> changed = new ArrayList<Line>(lines);
		List<Line> moved = new ArrayList<Line>(changed.subList(start, end + 1));
		changed.subList(start, end + 1).clear();
		changed.addAll(at, moved);
		return withLines(changed);
	}

	/** @return how many cases each line is used for, as if its case had no limits; null as with {@link #getUses()} */
	public List<Use> getUsesOfCases() {
		List<Line> each = new ArrayList<Line>();
		int[] caseOf = new int[lines.size()];
		for (int i = 0; i < lines.size(); i++) {
			caseOf[i] = each.size();
			if (limitOf(i) == null) {
				each.add(lines.get(i));
			}
		}
		List<Use> uses = withLines(each).getUses();
		return uses == null ? null : Arrays.stream(caseOf).mapToObj(uses::get).collect(Collectors.toList());
	}

	/**
	 * Lines from a file can have their limits in another way: from 90 up, else. If the lines of a case together say something for
	 * every value, they are put in order from the lowest value up, with the same meaning.
	 */
	private List<Line> inSteps(List<Line> read) {
		CaseLines all = withLines(read);
		Parent number = all.getLimited();
		if (number == null) {
			return read;
		}
		List<Line> steps = new ArrayList<Line>();
		int from = 0;
		while (from < read.size()) {
			List<Condition> others = others(read.get(from), number);
			int to = from;
			while (to < read.size() - 1 && read.get(to).when.size() > others.size() && others(read.get(to + 1), number).equals(others)) {
				to++;
			}
			List<Line> run = read.subList(from, to + 1);
			boolean condition = !others.isEmpty() || to == read.size() - 1; // only the last line can do without
			steps.addAll(run.size() == 1 || !condition ? run : all.inSteps(from, to, others, number));
			from = to + 1;
		}
		return steps;
	}

	private List<Line> inSteps(int from, int to, List<Condition> others, Parent number) {
		List<Line> run = lines.subList(from, to + 1);
		TreeSet<Double> starts = new TreeSet<Double>();
		starts.add(Double.NEGATIVE_INFINITY);
		List<double[]> parts = new ArrayList<double[]>();
		for (Line line : run) {
			double[] part = { Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }; // as the engine reads it
			for (Condition each : line.when) {
				if (isAbout(each, number.name)) {
					part[0] = each.relation == Relation.BELOW ? part[0] : Math.max(part[0], number(each.low));
					part[1] = each.relation == Relation.FROM ? part[1] : Math.min(part[1], number(each.high));
				}
			}
			parts.add(part);
			starts.addAll(Arrays.asList(part[0], part[1]));
		}
		starts.remove(Double.POSITIVE_INFINITY);
		List<Line> steps = new ArrayList<Line>();
		Set<Integer> used = new HashSet<Integer>();
		int before = -1;
		for (double start : starts) {
			int line = 0;
			while (line < run.size() && !(parts.get(line)[0] <= start && start < parts.get(line)[1])) {
				line++;
			}
			if (line == run.size()) {
				return run; // the lines below have to say something here
			}
			if (line != before && before >= 0) {
				steps.add(run.get(before).with(withLimitOf(others, number, start)));
			}
			used.add(line);
			before = line;
		}
		steps.add(run.get(before).with(others));
		return used.size() < run.size() ? run : steps; // one that is never used is shown as such
	}

	private List<Condition> withLimitOf(List<Condition> others, Parent number, double limit) {
		List<Condition> when = new ArrayList<Condition>(others);
		when.add(Condition.number(number.name, Relation.BELOW, "", write(limit, locale)));
		return when;
	}

	/** A line for {@link #ofStates(List, List, List, Locale)}. */
	static final class StateLine {
		final List<Condition> when;
		final double[] chances;

		StateLine(List<Condition> when, double[] chances) {
			this.when = when;
			this.chances = chances;
		}
	}

	/** @param lines the lines with their probabilities; only the last one has no condition */
	static CaseLines ofStates(List<String> states, List<StateLine> lines, List<Parent> parents, Locale locale) {
		List<Line> all = new ArrayList<Line>();
		lines.forEach(each -> all.add(new Line(each.when, percents(each.chances, locale))));
		return new CaseLines(Collections.unmodifiableList(new ArrayList<String>(states)), scale(NumericType.REAL, locale), false, all,
				copy(parents), locale);
	}

	/**
	 * The node has other states: new ones at the end have no chance yet, and the chances of the last ones go away with them.
	 * @param full whether what went away is added to the last state that is left, so that each line still adds up to 100 %
	 * @return these lines with other states; a text is read again
	 */
	public CaseLines withOwnStates(List<String> states, boolean full) {
		if (own == null) {
			return this; // a number
		}
		List<String> now = Collections.unmodifiableList(new ArrayList<String>(states));
		if (isText()) {
			return ofText(now, scale, whole, text.typed, text.read, text.scale, parents, locale);
		}
		List<Line> changed = new ArrayList<Line>();
		for (Line line : lines) {
			List<String> chances = new ArrayList<String>();
			for (int i = 0; i < now.size(); i++) {
				chances.add(i < line.chances.size() ? line.chances.get(i) : write(0, locale));
			}
			BigDecimal gone = BigDecimal.ZERO;
			for (int i = now.size(); i < line.chances.size(); i++) {
				gone = problemOfChance(line.chances.get(i)) == null ? gone.add(new BigDecimal(line.chances.get(i).replace(',', '.'))) : gone;
			}
			String last = chances.get(now.size() - 1);
			if (full && gone.signum() > 0 && problemOfChance(last) == null) {
				chances.set(now.size() - 1, write(new BigDecimal(last.replace(',', '.')).add(gone).doubleValue(), locale));
			}
			changed.add(new Line(line.when, chances));
		}
		return new CaseLines(now, scale, whole, changed, parents, locale);
	}
}
