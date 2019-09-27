package unbbayes.prs.bn;

import java.util.Arrays;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.Debug;
import unbbayes.util.FloatCollection;

/**
 * Implementation of {@link ProbabilisticTable} which attempts to lazily
 * initialize its collection/array/table. This object virtually represents a
 * uniform or constant Conditional Probability Table (CPT), and the table will
 * be actually instantiated only if it is set to a non-uniform CPT.
 * 
 * @author cardialfly
 */
public class ProbabilisticTableProxy extends ProbabilisticTable {

	private static final long serialVersionUID = 203892214367566246L;

	/**
	 * Probability error margin with precision = 1% (error is half of precision)
	 */
	public static final float PROB_ERROR_MARGIN = 0.00005f;

	private int dataPTStubSize = FloatCollection.DEFAULT_SIZE;

	private float probErrorMargin = PROB_ERROR_MARGIN;

	private PotentialTable proxySubject = null;

	private float[] valuesCache = null;

//	private Integer constantState = null;

	/**
	 * Default constructor is not public for encapsulation, but it is not
	 * private in order to enable easy extension.
	 * 
	 * @deprecated use {@link #getInstance(PotentialTable)} instead.
	 */
	protected ProbabilisticTableProxy() {
		super();
		dataPT = null;
	}

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param proxySubject
	 *            : the subject in which this object is a proxy of.
	 * @see #getProxySubject()
	 * @see #getInstance(PotentialTable)
	 */
	protected ProbabilisticTableProxy(PotentialTable proxySubject) {
		this();
		this.proxySubject = proxySubject;
	}

	/**
	 * @return simply delegates to {@link #getInstance(PotentialTable)} with
	 *         null as its argument.
	 */
	public static ProbabilisticTableProxy getInstance() {
		return getInstance(null);
	}

	/**
	 * Default construction method initializing the main field
	 * 
	 * @param proxySubject
	 *            : the subject of this proxy. This object will be lazily
	 *            initialized
	 * @return new instance of the proxy
	 */
	public static ProbabilisticTableProxy getInstance(
			PotentialTable proxySubject) {

		// make sure new proxy will have a non-null subject
		if (proxySubject == null) {
			proxySubject = new ProbabilisticTable();
		}
		// make sure proxy subject is not initialized
		if (proxySubject.variableCount() > 0 || proxySubject.tableSize() > 0) {
			throw new IllegalArgumentException(
					"Garbage data found in the provided proxy subject. This subject must be an empty potential table.");
		}

		// instantiate/return the proxy
		ProbabilisticTableProxy ret = new ProbabilisticTableProxy(proxySubject);
		return ret;
	}

	/**
	 * Creates a new instance of lazy instantiated probabilistic table with
	 * variables and cells copied from provided table. This table represents a
	 * uniform Conditional Probability Table (CPT), and the
	 * table/array/collection will be actually instantiated only if it is set to
	 * a non-uniform CPT.
	 * 
	 * @param table
	 */
	public static ProbabilisticTableProxy copyTable(PotentialTable table) {
		ProbabilisticTableProxy ret = ProbabilisticTableProxy.getInstance();
		ret.copyTableContent(table);
		return ret;
	}

	/**
	 * Simply copies the content of the provided table to this empty table.
	 * 
	 * @param table
	 */
	protected void copyTableContent(PotentialTable table) {
		
		clearTable(this);
		
		// copy variables
		for (int varIndex = 0; varIndex < table
				.getVariablesSize(); varIndex++) {
			INode var = table.getVariableAt(varIndex);
			this.addVariable(var);
		}

		int numCells = table.tableSize();
		this.setDataStubSize(numCells);

		// copy content of cells
		// this is similar to "this.setValues(table.getValues())",
		// but getValues is deprecated.
		for (int cell = 0; cell < numCells; cell++) {
			this.setValue(cell, table.getValue(cell));
		}
	}
	
	/**
	 * Forces all variables of specified table to be removed.
	 * {@link PotentialTable#purgeVariable(INode, boolean)}
	 * is used for the purpose of also cleaning the
	 * content of the table.
	 * @param table
	 * @see PotentialTable#purgeVariable(INode, boolean)
	 */
	protected void clearTable(PotentialTable table) {
		// clean variable
		for (int i = 0; i < Integer.MAX_VALUE; i++) {
			if (table.getVariablesSize() <= 0) {
				break;
			}
			table.purgeVariable(table.getVariableAt(0), false);
		}
	}

	/**
	 * Actually initializes/fills the content of {@link #getProxySubject()} if
	 * not initialized/instantiated yet
	 * 
	 * @see #isInitialized()
	 */
	public void initializeProxy() {

		if (!isInitialized()) {
			Debug.println(getClass(),
					"Initializing subject of proxy: " + toString());
			
			// reset constant
//			setConstantState(null);
			
			// extract the subject to initialize
			PotentialTable subject = getProxySubject();
			if (subject == null) {
				subject = new ProbabilisticTable();
				setProxySubject(subject);
			}

			subject.setSumOperation(getSumOperation());

			// Make sure subject is clean (not initialized).
			clearTable(subject);

			// fill variables of subject with variables of proxy
			int numVarsInProxy = getVariablesSize();
			for (int varIndex = 0; varIndex < numVarsInProxy; varIndex++) {
				subject.addVariable(getVariableAt(varIndex));
			}

			// fill table of subject with values registered in proxy
			float uniformProb = getUniformProb();
			subject.fillTable(uniformProb);

			// make sure resulting table has at least the expected size
			int expectedTableSize = getDataStubSize();
			// using a for-loop to avoid infinite loop in buggy tables
			for (int i = 0; i < expectedTableSize; i++) {
				// this is similar to "while (subject.tableSize() <
				// tableSize())",
				// but number of loops is limited
				if (subject.tableSize() < expectedTableSize) {
					// fill value until table size is the same
					subject.addValueAt(0, uniformProb);
				} else {
					break;
				}
			}

			// update references, so that they point to same collection
			this.dataPT = subject.dataPT;
			this.variableList = subject.variableList;
			this.factorsPT = subject.factorsPT;

		} // end of if (!isInitialized())

	}

	/**
	 * Indicates whether specified value is equal to uniform distributions'
	 * probability with some error margin.
	 * 
	 * @param value
	 * @return true if value represents a cell in uniform distribution in this
	 *         table. False otherwise.
	 * @see #getUniformProb()
	 */
	public boolean isUniformProb(float value) {
		// value should be equal to 1/<number of states>
		return probEquals(value, getUniformProb());
	}

//	/**
//	 * Indicates whether specified value is equal to constant 
//	 * with some error margin.
//	 * 
//	 * @return true if value and index matches with {@link #getConstantState()}
//	 * @see #getConstantState()
//	 */
//	public boolean isConstantProb(int cell, float value) {
//		if (getVariablesSize() <= 0) {
//			return false;
//		}
//		Integer constant = getConstantState();
//		if (constant == null) {
//			return false;
//		}
//		
//		
//		// extract the cell related to cell
//		int numStates = getVariableAt(0).getStatesSize();
//		int state = cell % numStates;
//		
//		// check that state matches with constant
//		if (probEquals(value, 0f)) {
//			return state != constant.intValue();
//		}
//		if (probEquals(value, 1f)) {
//			return state == constant.intValue();
//		}
//		
//		return false;
//	}
	
	/**
	 * Compares if two probability values are equal,
	 * with error margin {@link #getProbErrorMargin()}
	 * @param prob1
	 * @param prob2
	 * @return
	 */
	public boolean probEquals(float prob1, float prob2) {
		return (prob1 - PROB_ERROR_MARGIN) <= prob2
				&& prob2 <= (prob1 + getProbErrorMargin());
	}

	/**
	 * Indicates whether current CPT is uniform distribution.
	 * 
	 * @return true if table is uniform distribution. False otherwise.
	 * @see #getUniformProb()
	 * @see #isUniformProb(float)
	 * @see #getProxySubject()
	 * @see #isInitialized()
	 */
	public boolean isUniform() {
//		if (getConstantState() != null) {
//			// if constant, then it is not uniform
//			return false;
//		}
		PotentialTable subject = getProxySubject();
		if (subject != null && subject.tableSize() > 0) {
			// check if instantiated proxy subject has uniform distribution now
			int tableSize = subject.tableSize();
			for (int cell = 0; cell < tableSize; cell++) {
				if (!isUniformProb(subject.getValue(cell))) {
					return false;
				}
			}
		}
		
		// this is not a constant,
		// and the subject is not instantiated or it is uniform distribution.
		// therefore, this proxy represents a uniform distribution
		
		return true;
	}
	
//	/**
//	 * Indicates whether current CPT is a constant with 100% probability on some state.
//	 * 
//	 * @return index of constant state if table is constant with 100% probability on some state. False otherwise.
//	 * @see #getConstantState()
//	 * @see #isUniform()
//	 * @see #getProxySubject()
//	 * @see #isInitialized()
//	 */
//	public Integer extractConstantState() {
//		if (getConstantState() != null) {
//			return getConstantState();
//		}
//		PotentialTable subject = getProxySubject();
//		// find constant state in subject
//		Integer state = null;
//		if (subject != null && subject.variableCount() > 0) {
//			// check if instantiated proxy subject has constant distribution now
//			int tableSize = subject.tableSize();
//			int stateSize = subject.getVariableAt(0).getStatesSize();
//			for (int cell = 0; cell < tableSize; cell++) {
//				float cellValue = subject.getValue(cell);
//				if (probEquals(1f, cellValue)) {
//					if (state == null) {
//						// keep track of which state is 100%
//						state = cell % stateSize;
//					} else {
//						// make sure state with 100% is the same for all columns
//						if (state.intValue() != (cell % stateSize)) {
//							return null;
//						}
//					}
//				} else if (probEquals(0f, cellValue)) {
//					continue;
//				} else {
//					// there is a value different from 1 or 0, so it cannot be constant
//					return null;
//				}
//			}
//			
//			// all cells were either 0 or 1, and cells with 1 are in same state
//		}
//		
//		// at this point, table is constant
//		return (state != null)?state:0;
//		
//	
//	}

	/**
	 * @return 1 / "number of states of main node". The main node is
	 *         {@link #getVariableAt(int)} at index 0. If
	 *         {@link #getVariablesSize()} <= 0, then this method will return 1.
	 * @see #isUniformProb(float)
	 */
	public float getUniformProb() {
		float uniform = Float.NaN;
		if (getVariablesSize() <= 0) {
			// value shall be 1 (plus/minus error) to be uniform
			uniform = 1f;
		} else {
			INode myVar = getVariableAt(0);
			uniform = 1f / myVar.getStatesSize();
		}
		return uniform;
	}

	/**
	 * @return the size of the table to be created when this proxy is
	 *         initialized.
	 * @see #initializeProxy()
	 */
	public int getDataStubSize() {
		return dataPTStubSize;
	}

	/**
	 * @param dataPTSize
	 *            : the size of the table to be created when this proxy is
	 *            initialized.
	 * @see #initializeProxy()
	 */
	public void setDataStubSize(int dataPTSize) {
		this.dataPTStubSize = dataPTSize;
	}

	/**
	 * @return Probability error margin to be used in
	 *         {@link #isUniformProb(float)} to compare some probability value
	 *         with the uniform probability.
	 * @see #PROB_ERROR_MARGIN
	 */
	public float getProbErrorMargin() {
		return probErrorMargin;
	}

	/**
	 * @param probErrorMargin
	 *            : Probability error margin to be used in
	 *            {@link #isUniformProb(float)} to compare some probability
	 *            value with the uniform probability.
	 * @see #PROB_ERROR_MARGIN
	 */
	public void setProbErrorMargin(float probErrorMargin) {
		this.probErrorMargin = probErrorMargin;
	}

	/**
	 * @return the subject in which this object is a proxy of.
	 */
	public PotentialTable getProxySubject() {
		return proxySubject;
	}

	/**
	 * @param proxySubject
	 *            : the subject in which this object is a proxy of.
	 */
	public void setProxySubject(PotentialTable proxySubject) {
		this.proxySubject = proxySubject;
	}

	/**
	 * @return whether the proxy is initialized/loaded already or not.
	 * @see #getProxySubject()
	 */
	public boolean isInitialized() {
		PotentialTable subject = getProxySubject();
		boolean initialized = subject != null && subject.getVariablesSize() > 0;
		
		if (initialized) {
			if (isUniform()) {
				Debug.println(getClass(), "Disposing initialized proxy subject, because it became uniform.");
				disposeProxySubject(null);
				return false;	// indicate that subject was reverted to not-initialized-state
//			} else {
//				Integer state = extractConstantState();
//				if (state != null) {
//					Debug.println(getClass(), "Disposing initialized proxy subject, because it became constant.");
//					disposeProxySubject(state);
//					return false;	// indicate that subject was reverted to not-initialized-state
//				}
			}
		}
		
		return initialized;
	}

	/**
	 * Disposes and resets {@link #getProxySubject()}.
	 * @param constant : if not null, then {@link #setConstantState(Integer)}
	 * will be set.
	 */
	public void disposeProxySubject(Integer constant) {
		PotentialTable subject = getProxySubject();
		Debug.println(getClass(), "Disposing proxy subject " + subject + " as state = " + ((constant != null)?constant:"uniform"));
		if (subject == null) {
			subject = new ProbabilisticTable();
			setProxySubject(subject);
		}
		int tableSize = subject.tableSize();
		variableList = subject.cloneVariables();
		clearTable(subject);
		setDataStubSize(tableSize);
//		setConstantState(constant);
		// no need to resync variablelist, because they are referencing same list instance
	}

//	/**
//	 * @return a non null integer if this table represents some constant CPT
//	 *         (i.e., CPT whose probability is 100% some particular state). Null
//	 *         if this is an uniform distribution.
//	 */
//	public Integer getConstantState() {
//		return constantState;
//	}
//
//	/**
//	 * @param constantState
//	 *            : a non null integer if this table represents some constant
//	 *            CPT (i.e., CPT whose probability is 100% some particular
//	 *            state). Null if this is an uniform distribution.
//	 */
//	public void setConstantState(Integer constantState) {
//		this.constantState = constantState;
//	}

	@Override
	public void addValueAt(int index, float value) {
		if (isInitialized()) {
			getProxySubject().addValueAt(index, value);
			return;
		}
		if (getVariablesSize() <= 0) {
			// do not initialize table with no variable
			return;
		}
		if (isUniformProb(value)
//				|| isConstantProb(index, value)
						) {
			// keep using empty stub
			dataPTStubSize++;
		} else {
			this.initializeProxy();
			getProxySubject().addValueAt(index, value);
		}
	}


	@Override
	public void removeValueAt(int index) {
		if (isInitialized()) {
			getProxySubject().removeValueAt(index);
		}
		// there is nothing to remove if proxy subject is not initialized yet
		dataPTStubSize--;
	}

	@Override
	public int tableSize() {
		if (isInitialized()) {
			return getProxySubject().tableSize();
		}
		return getDataStubSize();
	}

	@Override
	public void updateEvidences(float[] marginalList, int index) {
		this.initializeProxy();
		getProxySubject().updateEvidences(marginalList, index);
	}

	@Override
	protected void updateRecursive(float[] marginalList, int c, int linear,
			int index, int state) {
		this.initializeProxy();
		getProxySubject().updateEvidences(marginalList, index);
	}

	@Override
	public void verifyConsistency() throws Exception {
		if (isInitialized()) {
			PotentialTable subject = getProxySubject();
			if (subject instanceof ProbabilisticTable) {
				((ProbabilisticTable) subject).verifyConsistency();
			}
			return;
		}
		// if not initialized, consider that table is consistent by default
	}

	@Override
	public void removeVariable(unbbayes.prs.INode variable, boolean normalize) {
		if (isInitialized()) {
			// if table is already present, perform same operation of superclass
			getProxySubject().removeVariable(variable, normalize);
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
		if (isInitialized()) {
			getProxySubject().restoreData();
			return;
		}
		// do nothing if this table is a stub
	}

	@Deprecated
	public void setTableSize(int size) {
		if (isInitialized()) {
			getProxySubject().setTableSize(size);
		} else {
			this.setDataStubSize(size);
		}
	}

	@Override
	public void setValue(int index, float value) {
		if (isInitialized()) {
			getProxySubject().setValue(index, value);
			return;
		}

		// table is a stub. Check if we should instantiate
		if (!isUniformProb(value)) {
			initializeProxy();
			getProxySubject().setValue(index, value);
			return;
		}

		// no need to instantiate table, because it is still uniform distro

	}

	@Override
	public void setValue(int[] coord, float value) {

		if (isInitialized()) {
			getProxySubject().setValue(coord, value);
			return;
		}

		// table is a stub. Check if we should instantiate
		if (!isUniformProb(value)) {
			initializeProxy();
			getProxySubject().setValue(coord, value);
			return;
		}

	}

	@Override
	public void setValues(float values[]) {
		if (isInitialized()) {
			getProxySubject().setValues(values);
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
			initializeProxy();
			getProxySubject().setValues(values);
			return;
		}
	}

	@Override
	public void addVariable(INode newVariable) {

		if (isInitialized()) {
			getProxySubject().addVariable(newVariable);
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

		variableList.add((Node) newVariable);
	}

	@Override
	public Object clone() {
//		return new ProbabilisticTableProxy(this);
		return copyTable(this);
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
		if (isInitialized()) {
			getProxySubject().copyData();
			return;
		}
		// do nothing if using stub
	}

	@Override
	public float getCopiedValue(int index) {
		if (isInitialized()) {
			return getProxySubject().getCopiedValue(index);
		}

		// it's using a stub, so return same value of stub
		return getValue(index);
	}

	@Override
	public float getCopiedValue(int[] coordinate) {
		if (isInitialized()) {
			return getProxySubject().getCopiedValue(coordinate);
		}

		// it's using a stub, so return same value of stub
		return getValue(coordinate);
	};

	@Override
	public void directOpTab(PotentialTable tab, int operator) {
		if (!isInitialized()) {
			this.initializeProxy();
		}
		getProxySubject().directOpTab(tab, operator);
	}

	@Override
	public void opTab(PotentialTable tab, int operator) {
		if (!isInitialized()) {
			this.initializeProxy();
		}
//		if (tab instanceof ProbabilisticTableProxy) {
//			((ProbabilisticTableProxy) tab).initializeProxy();
//		}
		getProxySubject().opTab(tab, operator);
	}

	@Override
	public void fillTable(float value) {
		if (isInitialized()) {
			getProxySubject().fillTable(value);
			return;
		}

		// if filling with non-uniform, instantiate table and fill
		if (!isUniformProb(value)) {
			this.initializeProxy();
			getProxySubject().fillTable(value);
			return;
		}

		// this is stub, no need to fill with uniform value, because it already
		// represents a uniform value.
	}

	@Override
	protected void finding(int control, int index, int coord[], int state) {
		this.initializeProxy();
		getProxySubject().finding(control, index, coord, state);
	}

	@Override
	public PotentialTable getTemporaryClone() {

		if (isInitialized()) {
			return getProxySubject().getTemporaryClone();
		}

		// TODO return from some kind of object pool
		return (PotentialTable) this.clone();
	}

	@Override
	public float getValue(int index) {

		if (isInitialized()) {
			// table is initialized. Return from table
			return getProxySubject().getValue(index);
		}

		// this is a stub which returns uniform distribution by default
		return getUniformProb();

	}

	@Override
	public float getValue(int[] coordinate) {

		if (isInitialized()) {
			// table is initialized. Return from table
			return getProxySubject().getValue(coordinate);
		}

		// this is a stub which returns uniform distribution by default
		return getUniformProb();

	}

	@Deprecated
	@Override
	public float[] getValues() {

		if (isInitialized()) {
			// table is initialized. Return from table
			return getProxySubject().getValues();
		}

		// prepare the size of array to return and its content
		int retSize = tableSize();
		float content = getUniformProb();

		// return a new array of uniform values
		if (valuesCache != null) {
			if (valuesCache.length == retSize) {
				// use cache if available
				return valuesCache;
			}
		}
		valuesCache = new float[retSize];
		Arrays.fill(valuesCache, content);
		return valuesCache;
	}

	@Override
	public void purgeVariable(INode variable, boolean normalize) {
		if (isInitialized()) {
			getProxySubject().purgeVariable(variable, normalize);
			return;
		}

		// just remove the variable (no need to reallocate floatcollection if
		// this is a stub)
		this.removeVariable(variable, normalize);
	}

	@Override
	public PotentialTable newInstance() {
		return ProbabilisticTableProxy.getInstance();
	}

	@Override
	protected void computeFactors() {
		if (isInitialized()) {
			PotentialTable subject = getProxySubject();
			subject.computeFactors();
			this.factorsPT = subject.factorsPT;
		} else {
			super.computeFactors();
		}
	}

	@Override
	public void notifyModification() {
		super.notifyModification();
		if (isInitialized()) {
			getProxySubject().notifyModification();
		}
	}

	@Override
	public int getLinearCoordMarginal(int[] multidimensionalCoord) {
		throw new UnsupportedOperationException(
				"Disabled deprecated method. Use getLinearCoord instead");
	}

	@Override
	protected void computeFactorsMarginal() {
		throw new UnsupportedOperationException(
				"Disabled deprecated method. Use computeFactors instead");
	}

	@Override
	public int[] getMultidimensionalCoordMarginal(int linearCoord) {
		throw new UnsupportedOperationException(
				"Disabled deprecated method. Use getMultidimensionalCoord instead");
	}

	@Override
	public void setSumOperation(ISumOperation sumOperation) {
		super.setSumOperation(sumOperation);
		if (isInitialized()) {
			getProxySubject().setSumOperation(sumOperation);
		}
	}

	@Override
	public ISumOperation getSumOperation() {
		if (isInitialized()) {
			return getProxySubject().getSumOperation();
		}
		return super.getSumOperation();
	}

	@Override
	protected boolean isModified() {
		if (isInitialized()) {
			return getProxySubject().isModified();
		}
		return super.isModified();
	}

	@Override
	protected void setModified(boolean modified) {
		super.setModified(modified);
		if (isInitialized()) {
			getProxySubject().setModified(modified);
		}
	}

	@Override
	protected boolean[] isRemovedCellInDataPT() {
		if (isInitialized()) {
			return getProxySubject().isRemovedCellInDataPT();
		}
		return super.isRemovedCellInDataPT();
	}

	@Override
	protected void setRemovedCellInDataPT(boolean[] isRemovedCellInDataPT) {
		super.setRemovedCellInDataPT(isRemovedCellInDataPT);
		if (isInitialized()) {
			getProxySubject().setRemovedCellInDataPT(isRemovedCellInDataPT);
		}
	}

}
