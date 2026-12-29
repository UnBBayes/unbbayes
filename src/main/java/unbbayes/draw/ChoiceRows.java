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

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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

		public Row(String label, String choice, double value, boolean best) {
			this.label = label;
			this.choice = choice;
			this.value = value;
			this.best = best;
		}

		/** @return the option, or the states of what is known */
		public String getLabel() {
			return label;
		}

		/** @return the best choice for a result, or what there is to say of an option, such as <i>best choice</i>; null for nothing */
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

	/** A decision with more results than these shows the most likely ones and one row for the others. */
	public static final int MOST_RESULTS = 5;

	/** The words that rows can have. */
	public static final class Words {
		private final String best, equallyGood, onlyChoice, impossible, more;

		/** @param more a pattern such as <i>{0} more</i> */
		public Words(String best, String equallyGood, String onlyChoice, String impossible, String more) {
			this.best = best;
			this.equallyGood = equallyGood;
			this.onlyChoice = onlyChoice;
			this.impossible = impossible;
			this.more = more;
		}
	}

	/**
	 * @param entry what the plan says about a decision
	 * @return the rows; empty if the entry has no numbers. A row whose value is NaN has no number to show
	 */
	public static List<Row> of(BestPlan.Entry entry, Words words) {
		List<Row> rows = new ArrayList<Row>();
		if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
			double[] values = entry.getValues();
			TreeVariable decision = (TreeVariable) entry.getNode();
			int possible = 0;
			for (double value : values) {
				possible += Double.isNaN(value) ? 0 : 1;
			}
			for (int i = 0; i < values.length; i++) {
				String option = decision.getStateAt(i);
				boolean best = entry.getBest().contains(option);
				String choice = Double.isNaN(values[i]) ? words.impossible : !best ? null
						: possible == 1 ? words.onlyChoice : entry.getBest().size() > 1 ? words.equallyGood : words.best;
				rows.add(new Row(option, choice, values[i], best));
			}
		} else if (entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
			List<BestPlan.Result> results = new ArrayList<BestPlan.Result>(entry.getResults());
			int others = results.size() - MOST_RESULTS;
			if (others > 0) {
				results.sort(Comparator.comparingDouble((BestPlan.Result result) -> -result.getProbability()));
				results = results.subList(0, MOST_RESULTS);
			}
			for (BestPlan.Result result : results) {
				double value = Double.NEGATIVE_INFINITY;
				for (double each : result.getExpectedUtilities()) {
					value = Math.max(value, each);
				}
				rows.add(new Row(String.join(", ", result.getGiven().values()), String.join(", ", result.getBest()), value, false));
			}
			if (others > 0) {
				rows.add(new Row(MessageFormat.format(words.more, others), null, Double.NaN, false));
			}
		}
		return Collections.unmodifiableList(rows);
	}
}
