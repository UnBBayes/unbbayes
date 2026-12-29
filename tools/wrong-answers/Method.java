import java.util.Random;

/** One way to calculate, as the search uses it (#4275). The calls are those of UnBBayes's own window, where there is one. */
interface Method {

	/** What can be known about a node. */
	enum Kind {
		STATE, NOT, UNCERTAIN, NEW_PROBABILITIES
	}

	/** UnBBayes gave a message in place of an answer. */
	final class Refused extends Exception {
		private static final long serialVersionUID = 1L;

		Refused(Throwable cause) {
			super(cause.getClass().getSimpleName() + ": " + cause.getMessage(), cause);
		}
	}

	/** The method gave numbers, and said itself that they aren't reliable. */
	final class Unsure extends Exception {
		private static final long serialVersionUID = 1L;

		Unsure(String message) {
			super(message);
		}
	}

	/**
	 * Stands for a number that the method has, but whose right value isn't defined, or isn't known here: it isn't compared. A
	 * method can also show it, if it only knows after the calculation what would be right. No calculation
	 * gives this number or {@link #LEFT_OUT}, also not a wrong one: UnBBayes shows floats, and both are too large for a float.
	 */
	double NOT_JUDGED = -Double.MAX_VALUE;

	/**
	 * Stands for a number that UnBBayes rightly does not show here: it gives a message, or an answer for each result. The method has to know
	 * from the case that this is right. A number that is missing without such a reason is {@link Double#NaN}, which counts as wrong.
	 */
	double LEFT_OUT = -Double.MAX_VALUE / 2;

	/** What the method shows. */
	final class Shown {
		final double[][] probabilities;
		/** null for a method that calculates exactly, and for one whose error follows from its weights and {@link #samples} */
		final double[][] standardErrors;
		/** How many samples were drawn; 0 for a method that calculates exactly or gives its {@link #standardErrors} */
		final long samples;

		Shown(double[][] probabilities, double[][] standardErrors, long samples) {
			this.probabilities = probabilities;
			this.standardErrors = standardErrors;
			this.samples = samples;
		}
	}

	String name();

	/** @return false if the method doesn't have this kind of finding */
	boolean takes(Kind kind);

	/** @return false if the method can't do this at all: then the result is "doesn't exist here" */
	boolean has(Situation situation);

	/** @return false if the method can't be asked with these findings, whatever the numbers are */
	default boolean allows(RandomCase now, RandomCase.Evidence[] evidence) {
		return true;
	}

	/** @return the network whose answers are right for this method; most methods return the case itself */
	default RandomCase expected(RandomCase of) {
		return of;
	}

	/** @return the network to try in place of this random one, for a method that can't take just any network */
	default RandomCase suited(RandomCase of, Random random) throws Exception {
		return of;
	}

	/** @return the network with another table or another arc, before {@link #change(RandomCase)} makes UnBBayes's network the same; null if none fits */
	default RandomCase another(Situation situation, RandomCase now, Random random) throws Exception {
		return situation == Situation.TABLE ? now.withAnotherTable(random) : now.withAnotherArc(random);
	}

	/** Builds the network and compiles it. */
	void open(RandomCase of, Random random) throws Exception;

	/** Enters a finding, without calculating. @param numbers for {@link Kind#STATE} and {@link Kind#NOT}, the state's number is in it */
	void enter(int node, Kind kind, int state, float[] numbers) throws Exception;

	void takeBack(int node) throws Exception;

	/** <i>Clear evidence</i>. */
	void clear() throws Exception;

	/** Changes the tables and arcs that differ, in the same network, and compiles it again. */
	void change(RandomCase to) throws Exception;

	/** Saves the network in a file, opens it and compiles it. */
	void saveAndOpen() throws Exception;

	/** The next calculations end early, after this many samples. */
	default void stopAfter(long samples) {
		throw new UnsupportedOperationException();
	}

	/** @param samples how many samples the method should draw; an exact method ignores it */
	Shown calculate(long samples) throws Refused, Unsure, Exception;

	/** @return what is shown right after compiling or after <i>Clear evidence</i>, without another calculation; null if the program can't judge it */
	default Shown shown() throws Exception {
		return null;
	}

	/** @return for the example of a network that needs a look: what its tables don't say, such as its sections. Lines that end in \n */
	default String describe() {
		return "";
	}

	/** @return the findings may be so rare that this many samples are worth one without weights. No limit for exact methods */
	default int rarest() {
		return Integer.MAX_VALUE;
	}

	/** @return after how many samples a run ends in {@link Situation#EARLY}; fewer than it would draw otherwise */
	default long earlyEnd(double samplesForOne, Random random) {
		return (long) (5000 * samplesForOne) + random.nextInt(20000);
	}

	/** @return what has to be shown: a list of numbers for each node. Here the probabilities of its states */
	default RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		return expected(now).answer(evidence);
	}
}
