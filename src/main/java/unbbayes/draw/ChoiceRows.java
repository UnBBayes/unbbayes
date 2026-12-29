/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package unbbayes.draw;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.BestPlan;

/**
 * The rows of a decision's card in <i>Beliefs</i>, from its entry of the {@link BestPlan} (#2993): one for each option with its
 * expected value, or one for each result of what is known when it is made, with the best choice then.
 * <p>
 * Not part of the plug-in API.
 */
public final class ChoiceRows {

	/** One row: what it is about, what stands in the middle, and the number at the right. */
	public static final class Row {
		private final String label, choice;
		private final double value;
		private final boolean best;

		private Row(String label, String choice, double value, boolean best) {
			this.label = label;
			this.choice = choice;
			this.value = value;
			this.best = best;
		}

		/** @return the option, or the states of what is known */
		public String getLabel() {
			return label;
		}

		/** @return the best choice for a result, or the words <i>best choice</i> at the best option; null for any other option */
		public String getChoice() {
			return choice;
		}

		/** @return the expected value of the option, or of the best choice for the result */
		public double getValue() {
			return value;
		}

		/** @return whether this option is a best one; false in a row for a result */
		public boolean isBest() {
			return best;
		}
	}

	private ChoiceRows() {
	}

	/**
	 * @param entry what the plan says about a decision
	 * @param bestChoice the words <i>best choice</i> in the user's language
	 * @return the rows; empty if the entry has no numbers. Where options are equally good, each has the words
	 */
	public static List<Row> of(BestPlan.Entry entry, String bestChoice) {
		List<Row> rows = new ArrayList<Row>();
		if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
			double[] values = entry.getValues();
			TreeVariable decision = (TreeVariable) entry.getNode();
			for (int i = 0; i < values.length; i++) {
				String option = decision.getStateAt(i);
				boolean best = entry.getBest().contains(option);
				rows.add(new Row(option, best ? bestChoice : null, values[i], best));
			}
		} else if (entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
			for (BestPlan.Result result : entry.getResults()) {
				double value = Double.NEGATIVE_INFINITY;
				for (double each : result.getExpectedUtilities()) {
					value = Math.max(value, each);
				}
				rows.add(new Row(String.join(", ", result.getGiven().values()), String.join(", ", result.getBest()), value, false));
			}
		}
		return Collections.unmodifiableList(rows);
	}
}
