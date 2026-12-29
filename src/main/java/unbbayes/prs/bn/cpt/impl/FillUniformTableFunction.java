package unbbayes.prs.bn.cpt.impl;

import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * Shares what a column lacks to add up to 1 equally among its cells that are zero.
 * A column that already adds up to 1 or more is left as it is.
 */
public class FillUniformTableFunction implements ITableFunction {

	/** A column that lacks no more than this to add up to 1 has nothing left to share. */
	private static final double TOLERANCE = 1e-6;

	private ResourceBundle resource;
	
	public FillUniformTableFunction() {
		try {
			this.resource = ResourceController.newInstance().getBundle(
					unbbayes.prs.bn.cpt.impl.resources.Resources.class.getName(),
					Locale.getDefault(),
					this.getClass().getClassLoader());
		} catch (Throwable t) {
			Debug.println(getClass(), "Could not uniformally fill table", t);
		}
	}

	public void applyFunction(PotentialTable table) {
		double[] totalSum = new double[table.tableSize()];
		int[] nEmptyStates = new int[table.tableSize()];
		float value;
		int[] coord = new int[table.variableCount()];
		for (int i = 0; i < table.tableSize(); i++) {
			value = table.getValue(i);
			coord = table.getMultidimensionalCoord(i);
			coord[0] = 0;
			totalSum[table.getLinearCoord(coord)] += value;
			if (value == 0f) {
				nEmptyStates[table.getLinearCoord(coord)] ++;
			}
		}
		
		for (int i = 0; i < table.tableSize(); i++) {
			coord = table.getMultidimensionalCoord(i);
			coord[0] = 0;
			double left = 1 - totalSum[table.getLinearCoord(coord)];
			if (table.getValue(i) == 0f && left > TOLERANCE) {
				value = (float) (left / nEmptyStates[table.getLinearCoord(coord)]);
				table.setValue(i, value);
			}
		}
	}

	public String getFunctionName() {
		return resource.getString("fillUniformFunction");
	}
	
	public String toString() {
		return getFunctionName();
	}
	
	public int compareTo(ITableFunction o) {
		return this.toString().compareTo(o.toString());
	}

}
