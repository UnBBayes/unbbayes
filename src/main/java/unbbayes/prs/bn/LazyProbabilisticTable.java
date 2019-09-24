package unbbayes.prs.bn;

import java.util.Arrays;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.FloatCollection;

/**
 * Implementation of {@link ProbabilisticTable} which
 * attempts to lazily initialize {@link FloatCollection}.
 * This table represents a uniform Conditional Probability
 * Table (CPT), and the table will be actuall instantiated only
 * if it is set to a non-uniform CPT.
 * @author cardialfly
 */
public class LazyProbabilisticTable extends ProbabilisticTable {

	private static final long serialVersionUID = -9193540361058661152L;

	/** Probability error margin with precision = 1% (error is half of precision) */
	public  static final float PROB_ERROR_MARGIN = 0.00005f;
	
	private int dataPTStubSize = FloatCollection.DEFAULT_SIZE;
	
//	private float defaultValue = Float.NaN;
	
	/**
	 * Implementation of {@link ProbabilisticTable} which
	 * attempts to lazily initialize {@link FloatCollection}.
	 * This table represents a uniform Conditional Probability
	 * Table (CPT), and the table will be actuall instantiated only
	 * if it is set to a non-uniform CPT.
	 */
	public LazyProbabilisticTable() {
		super();
		dataPT = null;
	}
	

	/**
	 * Creates a new instance of lazy instantiated probabilistic table
	 * with variables and cells copied from provided table.
	 * This table represents a uniform Conditional Probability
	 * Table (CPT), and the table will be actuall instantiated only
	 * if it is set to a non-uniform CPT.
	 * @param table
	 */
	public LazyProbabilisticTable(PotentialTable table) {
		this();
		this.copyTableContent(table);
	}
	
	/**
	 * Simply copies the content of the provided
	 * table to this empty table.
	 * @param table
	 */
	protected void copyTableContent(PotentialTable table) {
		// clean variable
		while (this.getVariablesSize() > 0) {
			this.purgeVariable(getVariableAt(0), false);
		}
		// copy variables
		for (int varIndex = 0; varIndex < table.getVariablesSize(); varIndex++) {
			INode var = table.getVariableAt(varIndex);
			this.addVariable(var);
		}
		
		this.setDataStubSize(table.tableSize());
		
		// copy cells
		this.setValues(table.getValues());
	}

	@Override
	public void addValueAt(int index, float value) {
		if (dataPT != null) {
			super.addValueAt(index, value);
			return;
		}
		if (isUniformProb(value)) {
			// keep using empty stub
			dataPTStubSize++;
		} else {
			this.initializeDataPT();
			super.addValueAt(index, value);
		}
	}
	
	/**
	 * Actually instantiates the {@link PotentialTable#dataPT}
	 * if it is null.
	 */
	protected void initializeDataPT() {
		if (this.dataPT == null) {
			this.dataPT = new FloatCollection(getDataStubSize());
			this.dataPT.size = getDataStubSize();
			Arrays.fill(this.dataPT.data, getUniformProb());
		}
	}


	/**
	 * Indicates whether specified value
	 * is equal to uniform distributions' probability
	 * with some error margin.
	 * @param value
	 * @return true if value represents a cell in uniform distribution
	 * in this table. False otherwise.
	 */
	public boolean isUniformProb(float value) {
		float uniform = getUniformProb();
		// value should be equal to 1/<number of states>
		return (uniform - PROB_ERROR_MARGIN) <= value && value <= (uniform + PROB_ERROR_MARGIN);
	}

	/**
	 * @return 1 / "number of states of main node".
	 * The main node is {@link #getVariableAt(int)} at index 0.
	 * If {@link #getVariablesSize()} <= 0, then this method will return 1.
	 */
	public float getUniformProb() {
		float uniform = Float.NaN;
		if (getVariablesSize() <= 0) {
			// value shall be 1 (plus/minus error) to be uniform
			uniform = 1f;
//		} else if (!Float.isNaN(getDefaultValue())) {
//			// use default value
//			uniform = getDefaultValue();
		} else {
			INode myVar = getVariableAt(0);
			uniform = 1f / myVar.getStatesSize();
		}
		return uniform;
	}


	@Override
	public  void removeValueAt(int index) {
		if (dataPT != null) {
			super.removeValueAt(index);
		}
	}

	@Override
	public int tableSize() {
		if (dataPT != null) {
			return super.tableSize();
		}
		return getDataStubSize();
	}
	
	@Override
	public void updateEvidences(float[] marginalList, int index) {
		this.initializeDataPT();
		super.updateEvidences(marginalList, index);
	}
	

	@Override
	protected void updateRecursive(float[] marginalList, int c, int linear, int index, int state) {
		this.initializeDataPT();
		super.updateEvidences(marginalList, index);
	}
	
	@Override
	public void verifyConsistency() throws Exception {
		if (this.dataPT != null) {
			super.verifyConsistency();
			return;
		}
	}
	
	
	@Override
	public void removeVariable(unbbayes.prs.INode variable, boolean normalize){
		if (this.dataPT != null) {
			// if table is already present, perform same operation of superclass
			super.removeVariable(variable, normalize);
			return;
		}
		
		// This table is a stub. Just remove variable and update table size.
		
		// extract the variable
		int index = variableList.indexOf(variable);
		if (index < 0) {
			// variable not found. Ignore it.
			return;
		}
		
		// size of table is product of states of nodes.
		// reduce size proportionally, since we are removing a node
		int originalSize = this.getDataStubSize();
		this.setDataStubSize(originalSize / variable.getStatesSize());
		
		notifyModification();
		
		variableList.remove(index);
	}
	
	@Override
	public void removeVariable(unbbayes.prs.INode variable) {
		this.removeVariable(variable, true);
	}
	
	@Override
	public void restoreData() {
		if (dataPT != null) {
			super.restoreData();
			return;
		}
		// do nothing if this table is a stub
	}
	
	@Deprecated
	public void setTableSize(int size) {
		if (dataPT != null) {
			super.setTableSize(size);
		} else {
			this.setDataStubSize(size);
		}
	}
	
	@Override
	public  void setValue(int index, float value) {
		if (dataPT != null) {
			super.setValue(index, value);
			return;
		}
		
		// table is a stub. Check if we should instantiate
		if (!isUniformProb(value)) {
			initializeDataPT();
			super.setValue(index, value);
			return;
		}
		
		// no need to instantiate table, because it is still uniform distro
		
	}
	
	@Override
	public void setValue(int[] coord, float value) {
		
		if (dataPT != null) {
			super.setValue(coord, value);
			return;
		}

		// table is a stub. Check if we should instantiate
		if (!isUniformProb(value)) {
			initializeDataPT();
			super.setValue(coord, value);
			return;
		}
		
	}
	

	@Override
	public  void setValues(float values[]) {
		if (dataPT != null) {
			super.setValues(values);
			return;
		}

		// table is a stub. Check if we should instantiate
		boolean isUniform = true;
		for (float val : values) {
			if (!isUniformProb(val)) {
				isUniform = false;
				break;
			}
		}
		if (!isUniform) {
			initializeDataPT();
			super.setValues(values);
			return;
		}
	}
	

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.IProbabilityFunction#addVariable(unbbayes.prs.Node)
	 */
	public void addVariable(INode newVariable) {
		
		if (dataPT != null) {
			super.addVariable(newVariable);
			return;
		}
		
		// just update stub table
		
		notifyModification();
		
		int numStatesOfNewVar = newVariable.getStatesSize();
		
		if (variableList.size() == 0) {
			// this is the first time we add a variable to this CPT. 
			setDataStubSize(numStatesOfNewVar);
		} else {
			// the table will be expanded to this size
			int newTableSize = numStatesOfNewVar * getDataStubSize();
			setDataStubSize(newTableSize);
		}
		
		variableList.add((Node)newVariable);
	}
	
	@Override
	public Object clone() {
		return new LazyProbabilisticTable(this);
	}
	
	@Override
	public Object clone(ProbabilisticNode newNode) {
		PotentialTable auxTab = newInstance();
		auxTab.addVariable(newNode);
		for (Node node : newNode.getParents()) {
			auxTab.addVariable(node);
		}
		int tabSize = tableSize();
		for (int c = 0; c < tabSize; c++) {
			if (auxTab.tableSize() < tabSize) {
				auxTab.addValueAt(c, getValue(c));
			} else {
				auxTab.setValue(c, getValue(c));
			}
		}
		return auxTab;
	}
	
	@Override
	public void copyData() {
		if (dataPT != null) {
			super.copyData();
			return;
		}
		// do nothing if using stub
	}
	
	@Override
	public float getCopiedValue(int index) {
		if (dataPT != null) {
			return super.getCopiedValue(index);
		}
		
		// it's using a stub, so return same value of stub
		return getValue(index);
	}

	@Override
	public float getCopiedValue(int[] coordinate) {
		if (dataPT != null) {
			return super.getCopiedValue(coordinate);
		}
		
		// it's using a stub, so return same value of stub
		return getValue(coordinate);
	};
	
	@Override
	public  void directOpTab(PotentialTable tab, int operator) {
		if (dataPT == null) {
			this.initializeDataPT();
		}
		super.directOpTab(tab, operator);
	}
	

	@Override
	public  void opTab(PotentialTable tab, int operator) {		
		if (dataPT == null) {
			this.initializeDataPT();
		}
		super.opTab(tab, operator);
	}
	
	@Override
	public void fillTable(float value) {
		if (dataPT != null) {
			super.fillTable(value);
			return;
		}
		
		// if filling with non-uniform, instantiate table and fill
		if (!isUniformProb(value)) {
			this.initializeDataPT();
			super.fillTable(value);
			return;
		}
		
		// this is stub, no need to fill with uniform value, because it already represents a uniform value.
	}
	
	@Override
	protected void finding(int control, int index, int coord[], int state) {
		this.initializeDataPT();
		super.finding(control, index, coord, state);
	}
	
	@Override
	public PotentialTable getTemporaryClone() {
		
		if (dataPT != null) {
			return super.getTemporaryClone();
		}
		
		// TODO return from some kind of object pool
		return (PotentialTable) this.clone();
	}
	
	@Override
	public float getValue(int index) {
		
		if (dataPT != null) {
			// table is initialized. Return from table
			return super.getValue(index);
		}
		
		// this is a stub which returns uniform distribution by default
		return getUniformProb();
		
	}
	
	@Override
	public  float getValue(int[] coordinate) {
		
		if (dataPT != null) {
			// table is initialized. Return from table
			return super.getValue(coordinate);
		}
		
		// this is a stub which returns uniform distribution by default
		return getUniformProb();
		
	}
	

	@Deprecated
	@Override
	public float[] getValues() {
		
		if (dataPT != null) {
			// table is initialized. Return from table
			return super.getValues();
		}
		
		// return a new array of uniform values
		float[] ret = new float[tableSize()];
		Arrays.fill(ret, getUniformProb());
		return ret;
	}

	@Override
	public void purgeVariable(INode variable, boolean normalize) {
		if (dataPT != null) {
			super.purgeVariable(variable, normalize);
			return;
		}
		
		// just remove the variable (no need to reallocate floatcollection if this is a stub)
		this.removeVariable(variable, normalize);
	}

	/**
	 * Returns a new instance of a ProbabilisticTable. Implements the abstract method from PotentialTable.
	 * @return a new instance of a ProbabilisticTable.
	 */
	public PotentialTable newInstance() {
		return new LazyProbabilisticTable();
	}


	/**
	 * @return the dataPTSize
	 */
	public int getDataStubSize() {
		return dataPTStubSize;
	}


	/**
	 * @param dataPTSize the dataPTSize to set
	 */
	public void setDataStubSize(int dataPTSize) {
		this.dataPTStubSize = dataPTSize;
	}


//	/**
//	 * @return the defaultValue
//	 */
//	public float getDefaultValue() {
//		return defaultValue;
//	}
//
//
//	/**
//	 * @param defaultValue the defaultValue to set
//	 */
//	public void setDefaultValue(float defaultValue) {
//		this.defaultValue = defaultValue;
//	}


}
