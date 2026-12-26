package unbbayes.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericEdit;

/**
 * Steps that were added to a number in a compiled window, where nearly all of an answer was in one wide step (#4031). It is one
 * step of the window's evidence and one of the network's edits. If the evidence's <i>Undo</i> took it back, the network's
 * <i>Undo</i> passes over it, because there is nothing left to take back.
 */
public final class AddedSteps extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** A step is cut into so many parts. */
	private static final int PARTS = 8;

	private final transient List<NumericEdit> rounds;
	private final String name;
	private final transient Runnable refresh;
	private boolean isTakenBack;

	private final boolean canceled;

	/**
	 * @param rounds what was done, in this order
	 * @param refresh run after the network's <i>Undo</i> and <i>Redo</i>
	 * @param canceled see {@link #isCanceled()}
	 */
	AddedSteps(List<NumericEdit> rounds, String name, Runnable refresh, boolean canceled) {
		this.rounds = new ArrayList<NumericEdit>(rounds);
		this.name = name;
		this.refresh = refresh;
		this.canceled = canceled;
	}

	/** @return whether the user canceled a later round, so that these are only the steps of the rounds before */
	public boolean isCanceled() {
		return canceled;
	}

	/**
	 * @param steps the present steps of the number
	 * @param wide where the fullest step begins and ends
	 * @return the ends that cut it and the two beside it; empty if they can't be cut
	 */
	static List<Double> newEnds(BinEdges steps, double[] wide) {
		TreeSet<Double> all = new TreeSet<Double>();
		for (int i = 0; i < steps.getBinCount(); i++) {
			boolean isNear = steps.getEdge(i) <= wide[1] && steps.getEdge(i + 1) >= wide[0];
			for (int part = 1; part < PARTS && isNear; part++) {
				double end = end(steps, i, part);
				if (end > steps.getEdge(i) && end < steps.getEdge(i + 1)) {
					all.add(end);
				}
			}
		}
		return new ArrayList<Double>(all);
	}

	/** @return an end inside a step: in equal parts or, if the step has no end, each twice as far from the one before; or NaN */
	private static double end(BinEdges steps, int step, int part) {
		double low = steps.getEdge(step);
		double high = steps.getEdge(step + 1);
		int last = steps.getBinCount() - 1;
		if (!Double.isInfinite(low) && !Double.isInfinite(high)) {
			return rounded(low + (high - low) * part / PARTS, (high - low) / PARTS, steps);
		}
		int beside = step == 0 ? 1 : step - 1;
		double width = last == 0 ? Double.NaN : steps.getEdge(beside + 1) - steps.getEdge(beside);
		if (Double.isNaN(width) || Double.isInfinite(width)) {
			return Double.NaN; // nothing says how far away the next end should be
		}
		double away = width * (Math.pow(2, part) - 1);
		return rounded(Double.isInfinite(high) ? low + away : high - away, width, steps);
	}

	/** The ends stand in <i>Accuracy</i> as the person's own, so they have no more digits than they need. */
	private static double rounded(double end, double size, BinEdges steps) {
		if (steps.getType().isWhole()) {
			return Math.rint(end);
		}
		int digits = 1 - (int) Math.floor(Math.log10(size));
		return new java.math.BigDecimal(end).setScale(digits, java.math.RoundingMode.HALF_EVEN).doubleValue();
	}

	/** The evidence's <i>Undo</i>. */
	void takeBack() {
		isTakenBack = true;
		undoRounds();
	}

	/** The evidence's <i>Redo</i>. */
	void putBack() {
		isTakenBack = false;
		rounds.forEach(NumericEdit::redo);
	}

	private void undoRounds() {
		for (int i = rounds.size() - 1; i >= 0; i--) {
			rounds.get(i).undo();
		}
	}

	@Override
	public void undo() throws CannotUndoException {
		super.undo();
		if (!isTakenBack) {
			undoRounds();
			refresh.run();
		}
	}

	@Override
	public void redo() throws CannotRedoException {
		super.redo();
		if (!isTakenBack) {
			rounds.forEach(NumericEdit::redo);
			refresh.run();
		}
	}

	@Override
	public boolean isSignificant() {
		return !isTakenBack;
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
