package unbbayes.prs.bn.cpt.impl;

import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

public class NormalizeTableFunction implements ITableFunction {
	
	private ResourceBundle resource;
	
	public NormalizeTableFunction() {
		try {
			this.resource = ResourceController.newInstance().getBundle(
					unbbayes.prs.bn.cpt.impl.resources.Resources.class.getName(),
					Locale.getDefault(),
					this.getClass().getClassLoader());
		} catch (Throwable t) {
			Debug.println(getClass(), "Could not normalize table", t);
		}
	}

	public void applyFunction(PotentialTable table) {
		// just for optimization
		if ((table instanceof ProbabilisticTableProxy)
				&& !((ProbabilisticTableProxy) table).isInitialized()) {
			// There's no need to normalize a temporary proxy
			return;
		}

		// size of this table
		int tableSize = table.tableSize();

		// variables included in this table
		if (table.getVariablesSize() <= 0) {
			// nothing to normalize
			return;
		}

		// number of states of owner (node at index 0) of this table
		int numStates = table.getVariableAt(0).getStatesSize();
		if (numStates == 0) {
			// nothing to normalize...
			return;
		}

		// iterate on the columns of this table
		for (int columnBaseIndex = 0; columnBaseIndex < tableSize; columnBaseIndex += numStates) {

			// calculate sum of current column
			float sum = 0f;
			for (int columnOffset = 0; columnOffset < numStates; columnOffset++) {
				sum += table.getValue(columnBaseIndex + columnOffset);
			}

			// normalize current column
			for (int offset = 0; offset < numStates; offset++) {
				float valueToSet = 0f;
				if (sum == 0f) {
					// All values in the column were zero.
					// Use uniform distribution in this case.
					valueToSet = 1f / numStates;
				} else {
					valueToSet = table.getValue(columnBaseIndex + offset) / sum;
				}
				table.setValue(columnBaseIndex + offset, valueToSet);
			}
		}
	}

	public String getFunctionName() {
		return resource.getString("normalizeFunction");
	}
	
	public String toString() {
		return getFunctionName();
	}

	public int compareTo(ITableFunction o) {
		return this.toString().compareTo(o.toString());
	}

}
