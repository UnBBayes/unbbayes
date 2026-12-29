package unbbayes.prs.bn;

import java.util.Arrays;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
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

	private long dataPTStubSize = FloatCollection.DEFAULT_SIZE;

	private float probErrorMargin = PROB_ERROR_MARGIN;

	private PotentialTable proxySubject = null;

	private float[] valuesCache = null;

	private boolean isDataCopied = false;

	private boolean uniformMode = false; // consider constant if table is not
											// initialized

	private boolean isAllZeroConstant = true;

	private int sumOutMultiplier = 1;

	private Float uniformProbCache = null;

	/**
	 * Default constructor is not public for encapsulation, but it is not
	 * private in order to enable easy extension.
	 * Use {@link #getInstance(PotentialTable)} instead.
	 */
	protected ProbabilisticTableProxy() {
		super();
		dataPT = null;
		dataCopy = null;
		factorsMarginal = null;
		// keeping factorsPT non-null is useful, because we can reuse
		// computeFactors without overwriting
//		factorsPT = null;
	}

	/**
	 * Default constructor initializing fields.
	 * For public access, use {@link #getInstance(PotentialTable)} instead.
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
	 *            initialized. If null, a new {@link ProbabilisticTable} will be
	 *            used.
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

		if ( (table instanceof ProbabilisticTableProxy)
				&& !((ProbabilisticTableProxy) table).isInitialized()) {
			// Values of non-initialized proxies don't need to be copied.
			// Just copy the proxy settings.
			this.setAllZeroConstant(((ProbabilisticTableProxy) table).isAllZeroConstant());
			this.setUniformMode(((ProbabilisticTableProxy) table).isUniformMode());
//			this.setDataCopied(((ProbabilisticTableProxy) table).isDataCopied());
		} else {
			// literally copy the content of cells
			this.setValues(table.getValues());
		}
	}

	/**
	 * Forces all variables of specified table to be removed.
	 * {@link PotentialTable#purgeVariable(INode, boolean)} is used for the
	 * purpose of also cleaning the content of the table.
	 * 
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
//			Debug.println(getClass(),
//					"Initializing subject of proxy: " + toString());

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
			float probToFill = 0f;
			if (isUniformMode()) {
				probToFill = getUniformProb();
				subject.fillTable(probToFill);
			}

			// make sure resulting table has at least the expected size
			long expectedTableSize = getDataStubSize();
			if (Long.compareUnsigned(expectedTableSize, Integer.MAX_VALUE) > 0) {
				throw new ArrayIndexOutOfBoundsException("Cannot instantiate potential table of size " + Long.toUnsignedString(expectedTableSize));
			}
			// using a for-loop to avoid infinite loop in buggy tables
			for (int i = 0; i < expectedTableSize; i++) {
				// this is similar to "while (subject.tableSize() <
				// tableSize())",
				// but number of loops is limited
				if (subject.tableSize() < expectedTableSize) {
					// fill value until table size is the same
					subject.addValueAt(0, probToFill);
				} else {
					break;
				}
			}

			// if constant mode, all states were filled with zeros.
			// fill 1st state with 1 in such case.
			if (!isUniformMode()) {
				// 1st state should be set to 100%, others should be set to 0%
				for (int cell = 0; cell < expectedTableSize; cell++) {
					subject.setValue(cell, getConstantProb(cell));
				}
			}

			// also initialize backup of CPT if #copyData was ever called.
			if (isDataCopied()) {
				subject.copyData();
			}

			// update references, so that they point to same collection
//			this.dataPT = subject.dataPT;
//			this.dataCopy = subject.dataCopy;
			this.variableList = subject.variableList;
//			subject.computeFactors();
			this.factorsPT = subject.factorsPT;

			// initialization is a modification
			setModified(true);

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
		if (getVariablesSize() > 0) {
			// do not consider uniform if main node does not have 2 or more
			// states
			int numStates = getVariableAt(0).getStatesSize();
			if (numStates <= 1) {
				return false;
			}
		}
		// value should be equal to 1/<number of states>
		return probEquals(value, getUniformProb());
	}

	/**
	 * Indicates whether specified value is equal to constant with some error
	 * margin.
	 * 
	 * @return true if value and index matches with {@link #getConstantState()}
	 * @see #isUniformProb(float)
	 * @see #isConstant(PotentialTable)
	 * @see #isAllZeroConstant()
	 * @see #probEquals(float, float)
	 */
	public boolean isConstantProb(int cell, float value) {

		if (isAllZeroConstant() // flag for zero prob is on
				&& getVariablesSize() == 1 // no parent is present
				&& cell >= getVariableAt(0).getStatesSize() // appending to end
															// of table
				&& probEquals(value, 0f)) {
			// configuration indicates that zeros shall be considered as
			// constant
			// if no parent is provided and value is being appended to the end
			// of table
			return true;
		}

		// check that cell & value satisfies condition for CPT to be "constant"
		return probEquals(value, getConstantProb(cell));

	}

	/**
	 * Compares if two probability values are equal, with error margin
	 * {@link #getProbErrorMargin()}
	 * 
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
	 * @see #isUniformMode()
	 */
	public boolean isUniform(PotentialTable table) {
//		PotentialTable table = getProxySubject();

		// if table is a non-initialized proxy,
		// then it is uniform iff it's operating in uniform mode
//		if (table instanceof ProbabilisticTableProxy) {
//			if (!((ProbabilisticTableProxy) table).isInitialized()) {
//				return ((ProbabilisticTableProxy) table).isUniformMode();
//			}
//		}

		// check content of table
		if (table != null && table.tableSize() > 0) {
			// check if table has uniform distribution now
			int tableSize = table.tableSize();
			for (int cell = 0; cell < tableSize; cell++) {
				if (!isUniformProb(table.getValue(cell))) {
					return false;
				}
			}
		}

		// table represents a uniform distribution

		return true;
	}

	/**
	 * Indicates whether current CPT is a constant with 100% probability on 1st
	 * state.
	 * 
	 * @return true is constant with 100% probability on 1st state. False
	 *         otherwise.
	 * @see #getConstantState()
	 * @see #isUniform(PotentialTable)
	 * @see #getProxySubject()
	 * @see #isInitialized() {@link #isUniformMode()}
	 */
	public boolean isConstant(PotentialTable table) {
//		PotentialTable table = getProxySubject();

		// if table is a non-initialized proxy,
		// then it is constant iff it's not operating in uniform mode
//		if (table instanceof ProbabilisticTableProxy) {
//			if (!((ProbabilisticTableProxy) table).isInitialized()) {
//				return !((ProbabilisticTableProxy) table).isUniformMode();
//			}
//		}

		// check content of table
		if (table != null && table.tableSize() > 0) {
			// check if table has constant distribution now
			int tableSize = table.tableSize();
			for (int cell = 0; cell < tableSize; cell++) {
				if (!isConstantProb(cell, table.getValue(cell))) {
					return false;
				}
			}
		}

		// table passed tests for checking constant prob

		return true;
	}

	/**
	 * @return 1 / "number of states of main node". The main node is
	 *         {@link #getVariableAt(int)} at index 0. If
	 *         {@link #getVariablesSize()} <= 0, then this method will return 1.
	 * @see #isUniformProb(float)
	 */
	public float getUniformProb() {
		
		Float cache =  getUniformProbCache();
		if (cache != null) {
			return cache;
		}
		
		
		int statesSize = getTableOwnerStatesSize();
		float uniform;
		if (statesSize <= 0) {
			// value shall be 1 (plus/minus error) to be uniform
			uniform = 1f;
		} else {
			uniform = 1f / statesSize;
		}
		cache = uniform * sumOutMultiplier;
		setUniformProbCache(cache);
		return cache;
	}

	/**
	 * @return the number of states of the owner of this table. The owner is
	 *         usually the {@link #getVariableAt(int)} at index 0.
	 * 
	 * @see INode#getStatesSize()
	 */
	public int getTableOwnerStatesSize() {
		if (getVariablesSize() <= 0) {
			return 0;
		}
		INode myVar = getVariableAt(0);
		return myVar.getStatesSize();
	}

	/**
	 * This is similar to {@link #getUniformProb()}, but it returns 100% for 1st
	 * state of main node, and 0% for all other nod
	 * 
	 * @param cell
	 * @return
	 */
	public float getConstantProb(int cell) {

		// if no variable is set, consider this as not constant
		if (getVariablesSize() <= 0) {
			// indicate invalid value
			return Float.NaN;
		}

		// extract the state related to cell
		int numStates = getVariableAt(0).getStatesSize();
		int state = cell % numStates;

		if (getVariablesSize() == 1 && cell >= numStates) {
			// node does not have parents, and attempting to append value after
			// last state.
			// this usually happens when appending a new state to a new node,
			// so treat this case in a special manner
			// by indicating that the state we are considering is actually the
			// provided cell
			state = cell;
		}

		// 1st state is 100%
		if (state == 0) {
			return 1f * sumOutMultiplier;
		}

		// other states are 0%
		return 0f;

	}

	/**
	 * @return the size of the table to be created when this proxy is
	 *         initialized.
	 * @see #initializeProxy()
	 */
	public long getDataStubSize() {
		return dataPTStubSize;
	}

	/**
	 * @param dataPTSize
	 *            : the size of the table to be created when this proxy is
	 *            initialized.
	 * @see #initializeProxy()
	 */
	public void setDataStubSize(long dataPTSize) {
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
		if (proxySubject == null) {
			// this is probably reseting the proxy...
			// make sure the table size is in sync after reset
			long backup = this.getDataStubSize();
			try {
				this.setDataStubSize(this.tableSize());
			} catch (ProbabilisticTableProxySizeOverflowException e) {
				Debug.println(getClass(),
						"Ignoring attempt to synchronize table size.", e);
				this.setDataStubSize(backup);
			}
		}
		this.proxySubject = proxySubject;
	}

	/**
	 * @return whether the proxy is initialized/loaded already or not.
	 * @see #getProxySubject()
	 * @see #isUniform(PotentialTable)
	 * @see #isConstant(PotentialTable)
	 * @see #isUniformMode()
	 */
	public boolean isInitialized() {
		PotentialTable subject = getProxySubject();
		return subject != null && subject
				.getVariablesSize() > 0 /* && subject.tableSize() > 0 */;
	}

	/**
	 * Disposes and resets {@link #getProxySubject()}.
	 * 
	 * @param checkInitialized
	 *            : if true, then this method will check whether the table is
	 *            initialized and fulfills conditions for disposing the proxy
	 *            subject (e.g., subject became uniform or constant accordingly
	 *            to {@link #isUniform(PotentialTable)} or
	 *            {@link #isConstant(PotentialTable)}. If false, proxy subject
	 *            will be disposed regardless of its content.
	 * @return true if proxy was disposed. False if proxy is unchanged.
	 */
	public boolean disposeProxySubject(boolean checkInitialized) {

		PotentialTable subject = getProxySubject();
//		Debug.println(getClass(), "Attempting to dispose proxy subject " + subject);

		if (checkInitialized) {
			boolean initialized = isInitialized();
			// following code disposes the table if it becomes compatible with
			// what a proxy should be.
			if (initialized) {
				if (isUniform(subject)) {
//					Debug.println(getClass(), "Disposing initialized proxy subject, because it became uniform.");
					// indicate that this proxy now represents a uniform
					// distribution
					this.setUniformMode(true);
				} else if (isConstant(subject)) {
//					Debug.println(getClass(), "Disposing initialized proxy subject, because it became constant.");
					// indicate that this proxy now represents a table with 1st
					// state = 100%
					this.setUniformMode(false);
				} else {
					// table was not uniform nor constant.
//					Debug.println(getClass(), "Will not dispose proxy subject, because it does not satisfy conditions for disposal: " + subject);
					// do not dispose
					return false;
				}
			} else {
				// we're supposed to check for initialization...
//				Debug.println(getClass(), "Will not dispose proxy subject, because it is not initialized: " + subject);
				// do not dispose
				return false;
			}
		}

		// at this point, proxy subject is meant to be disposed
		// following code will actually disposes the table

		if (subject == null) {
			subject = new ProbabilisticTable();
			setProxySubject(subject);
		}
		if (subject.dataCopy != null && subject.dataCopy.size > 0) {
			// indicate that copyData was invoked previously
			setDataCopied(true);
		}
		int tableSize = subject.tableSize();
		variableList = subject.cloneVariables();
		clearTable(subject);
		setDataStubSize(tableSize);
		super.setModified(true); // force notification
		// no need to resync variablelist, because they are referencing same
		// list instance

		return true;
	}

	/**
	 * @return true if this CPT should be considered as uniform distribution
	 *         when not initialized. False if this CPT should be considered as
	 *         if the 1st state of the main node in the table is always 100% and
	 *         all other states are 0%. This is usually the default behavior
	 *         when we create a node from the GUI (i.e., the CPT will be 100%
	 *         for 1st node by default), and adding new states will insert cells
	 *         with value = 0%.
	 */
	public boolean isUniformMode() {
		return uniformMode;
	}

	/**
	 * @param uniformMode
	 *            : true if this CPT should be considered as uniform
	 *            distribution when not initialized. False if this CPT should be
	 *            considered as if the 1st state of the main node in the table
	 *            is always 100% and all other states are 0%. This is usually
	 *            the default behavior when we create a node from the GUI (i.e.,
	 *            the CPT will be 100% for 1st node by default), and adding new
	 *            states will insert cells with value = 0%.
	 */
	public void setUniformMode(boolean uniformMode) {
		this.uniformMode = uniformMode;
	}

	/**
	 * @return true if {@link #copyData()} was called before proxy is
	 *         initialized. False otherwise. This is used in
	 *         {@link #initializeProxy()} in order to decide whether to also
	 *         invoke {@link #copyData()} to proxy subject or not.
	 */
	public boolean isDataCopied() {
		return isDataCopied;
	}

	/**
	 * @param isDataCopied
	 *            : true if {@link #copyData()} was called before proxy is
	 *            initialized. False otherwise. This is used in
	 *            {@link #initializeProxy()} in order to decide whether to also
	 *            invoke {@link #copyData()} to proxy subject or not.
	 */
	protected void setDataCopied(boolean isDataCopied) {
		this.isDataCopied = isDataCopied;
	}

	/**
	 * @return if true, a CPT with all cells with 0% will also be considered as
	 *         {@link #isConstantProb(int, float)} == true.
	 */
	public boolean isAllZeroConstant() {
		return isAllZeroConstant;
	}

	/**
	 * @param isAllZeroConstant
	 *            : if true, a CPT with all cells with 0% will also be
	 *            considered as {@link #isConstantProb(int, float)} == true.
	 */
	public void setAllZeroConstant(boolean isAllZeroConstant) {
		this.isAllZeroConstant = isAllZeroConstant;
	}

	/**
	 * @return this multiplier (initialized with 1) is incremented each time a
	 *         sum-out operation is called, so that we can keep track of how
	 *         many times a sum-out operation was called and return proper
	 *         values at {@link #getUniformProb()} or
	 *         {@link #getConstantProb(int)} as if a sum-out operation was
	 *         performed in the stub table.
	 */
	public int getSumOutMultiplier() {
		return sumOutMultiplier;
	}

	/**
	 * @param sumOutMultiplier
	 *            : this multiplier (initialized with 1) is incremented each
	 *            time a sum-out operation is called, so that we can keep track
	 *            of how many times a sum-out operation was called and return
	 *            proper values at {@link #getUniformProb()} or
	 *            {@link #getConstantProb(int)} as if a sum-out operation was
	 *            performed in the stub table.
	 */
	public void setSumOutMultiplier(int sumOutMultiplier) {
		this.sumOutMultiplier = sumOutMultiplier;
	}

	@Override
	public void addValueAt(int index, float value) {
		// reset counter
		sumOutMultiplier = 1;

		if (isInitialized()) {
			getProxySubject().addValueAt(index, value);
			// dispose proxy if this new value caused subject to be
			// uniform/constant
			disposeProxySubject(true);
			return;
		}
		if (getVariablesSize() <= 0) {
			// do not initialize table with no variable
			return;
		}

		// check different conditions to decide whether to keep using stub or
		// not
		if (isUniformMode() // stub represents uniform distribution
				&& getVariablesSize() == 1 // there are no parents (CPT
											// represents the marginal of main
											// node only)
				&& index >= getVariableAt(0).getStatesSize() // appending value
																// to end of
																// table
				&& probEquals(value, 0f)) { // appending zero to end of table
			// proxy is uniform distribution and we are adding zero to end of
			// table
			// keep using uniform empty stub as if we were adding a uniform prob
			// instead
			dataPTStubSize++;
			// do not switch to non-uniform mode
		} else if (isUniformProb(value)) {
			// Proxy not initialized and adding uniform value.
			// keep using empty stub
			dataPTStubSize++;
			// switch to uniform probability mode
			setUniformMode(true);
		} else if (isConstantProb(index, value)) {
			// Proxy not initialized and adding constant value.
			// keep using empty stub
			dataPTStubSize++;
			// switch to constant probability mode
			setUniformMode(false);
		} else {
			// CPT has changed drastically.
			// instantiate proxy subject
			this.initializeProxy();
			// delegate to subject
			getProxySubject().addValueAt(index, value);
			return;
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
		long size = getDataStubSize();
		if (Long.compareUnsigned(size, Integer.MAX_VALUE) > 0) {
			Debug.println(getClass(),
					"Potential integer overflow. Actual table size of "
							+ getVariableAt(0) + " is "
							+ Long.toUnsignedString(size));
			throw new ProbabilisticTableProxySizeOverflowException(
					"Potential integer overflow. Actual table size of "
							+ getVariableAt(0) + " is "
							+ Long.toUnsignedString(size));
		}
		return (int) size;
	}

	/**
	 * An {@link ArithmeticException} that is thrown when the
	 * {@link ProbabilisticTableProxy} has a size that cannot be handled by an
	 * actual instance (i.e., when the table size may exceed the maximum integer
	 * size).
	 * 
	 * @author Shou Matsumoto
	 */
	public class ProbabilisticTableProxySizeOverflowException
			extends ArrayIndexOutOfBoundsException {
		private static final long serialVersionUID = 3057164957988813763L;

		public ProbabilisticTableProxySizeOverflowException() {
			this("Potential integer overflow in "
					+ ProbabilisticTableProxy.class);
		}

		public ProbabilisticTableProxySizeOverflowException(String s) {
			super(s);
		}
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
			// if this operation has removed all variables, then dispose proxy
			// subject
			if (getProxySubject().getVariablesSize() <= 0) {
				disposeProxySubject(false); // false = dispose regardless of
											// content of subject
			}
			return;
		}

		// This table is a stub. Just remove variable and update table size.

		if (!normalize) {
			// shall update content of table accordingly to how many times a
			// sum-out operation was called.
			// this operation is a sum-out operation, so increase counter.
			sumOutMultiplier *= variable.getStatesSize();
		}

		// extract the variable
		int index = SameName.indexOf(variableList, variable);
		if (index < 0) {
			// variable not found. Ignore it.
			return;
		}

		// size of table is product of states of nodes.
		// reduce size proportionally, since we are removing a node
		long originalSize = this.getDataStubSize();
		if (variable.getStatesSize() != 0) {
			this.setDataStubSize(Long.divideUnsigned(originalSize, variable.getStatesSize()));
		}

		if (this.getDataStubSize() == 0 && getVariablesSize() > 0) {
			// table has variables, but its size became 0...
			// re-adjust based on product space
			long product = 1;
			for (int i = 0; i < getVariablesSize(); i++) {
				if (i != index) {
					product *= getVariableAt(index).getStatesSize();
				}
			}
			Debug.println(getClass(), "Size of CPT of " + getVariableAt(0)
					+ " became 0 after removing " + variable
					+ " (i.e., potential under/over flow). Re-adjusting to " + Long.toUnsignedString(product));
			this.setDataStubSize(product);
		}

		notifyModification();

		variableList.remove(index);

		if (variableList.size() == 1 && tableSize() <= 0) {
			// force table size to be equal to num states of owner
			setDataStubSize(variableList.get(0).getStatesSize());
		}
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

		// reset counter
		sumOutMultiplier = 1;

		if (isInitialized()) {
			getProxySubject().setValue(index, value);
			// dispose proxy if this new value caused subject to be
			// uniform/constant
			if ((Math.abs(value - getUniformProb()) < PROB_ERROR_MARGIN) // uniform
					// 0 or 1 suggests constant
					|| (Math.abs(value - 1f) < PROB_ERROR_MARGIN)
					|| (Math.abs(value) < PROB_ERROR_MARGIN)) {
				disposeProxySubject(true);
			}
			return;
		}

		// else table is a stub. Check if we should instantiate
		if (isUniformProb(value)) {
			// indicate that this proxy is uniform distribution
			setUniformMode(true);
		} else if (isConstantProb(index, value)) {
			// indicate that this proxy is constant table
			setUniformMode(false);
		} else {
			// instantiate table and return
			initializeProxy();
			getProxySubject().setValue(index, value);
			return;
		}

		// no need to instantiate table, because it is still uniform or constant

	}

	@Override
	public void setValue(int[] coord, float value) {

		// reset counter
		sumOutMultiplier = 1;

		if (isInitialized()) {
			getProxySubject().setValue(coord, value);
			// dispose proxy if this new value caused subject to be
			// uniform/constant
			disposeProxySubject(true);
			return;
		}

		// table is a stub. Check if we should instantiate
		if (isUniformProb(value)) {
			// setting to uniform mode shall set all cells to uniform dist
			setUniformMode(true);
		} else if (isConstantProb(getLinearCoord(coord), value)) {
			// setting to non-uniform mode shall set cells to "constant" (all
			// cells to 0 and 1st cell to 1)
			setUniformMode(false);
		} else {
			// not uniform nor constant. Initialize proxy subject
			initializeProxy();
			getProxySubject().setValue(coord, value);
			return;
		}

	}

	@Override
	public void setValues(float values[]) {

		// reset counter
		sumOutMultiplier = 1;

		if (isInitialized()) {
			getProxySubject().setValues(values);
			// dispose proxy if this new value caused subject to be
			// uniform/constant
			disposeProxySubject(true);
			return;
		}

		// table is a stub. Check if we should instantiate
		boolean initialize = false;
		boolean isUniform = true;
		for (int cell = 0; cell < values.length; cell++) {
			float val = values[cell];
			isUniform = isUniformProb(val);
			if (!isUniform && !isConstantProb(cell, val)) {
				initialize = true;
				break;
			}
		}
		if (initialize) {
			initializeProxy();
			getProxySubject().setValues(values);
			return;
		}

		// at this point, values is either uniform or constant,
		// so no need to initialize proxy subject.
		// just track whether it was uniform or constant
		setUniformMode(isUniform);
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

		if (variableList.isEmpty()) {
			// this is the first time we add a variable to this CPT.
			setDataStubSize(numStatesOfNewVar);
		} else {
			// the table will be expanded to this size
			long newTableSize = numStatesOfNewVar * getDataStubSize();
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
		setDataCopied(true);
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
	public void opTab(PotentialTable tab, int operator, INode leftOut) {
		if (!isInitialized()) {
			this.initializeProxy();
		}
		getProxySubject().opTab(tab, operator, leftOut);
	}

	@Override
	public void fillTable(float value) {
		this.fillTable(value, 0, tableSize());
	}

	@Override
	public void fillTable(float value, int fromIndex, int toIndex) {
		if (isInitialized()) {
			getProxySubject().fillTable(value, fromIndex, toIndex);
			// dispose proxy if this new value caused subject to be
			// uniform/constant
			disposeProxySubject(true);
			return;
		}

		if (fromIndex == 0
				&& toIndex == tableSize()
				&& isUniformProb(value)) {
			// This is an uninitialized proxy.
			// There's no need to actually fill with uniform values.
			// Just change a flag to indicate that this proxy now represents
			// a uniform distribution.
			setUniformMode(true);
		} else {
			// instantiate table and fill
			this.initializeProxy();
			getProxySubject().fillTable(value, fromIndex, toIndex);
		}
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
		if (!isUniformMode()) {
			// return constant CPT (1st state is 100% and everything else is 0%)
			return getConstantProb(index);
		}

		return getUniformProb();

	}

	@Override
	public float getValue(int[] coordinate) {

		if (isInitialized()) {
			// table is initialized. Return from table
			return getProxySubject().getValue(coordinate);
		}

		// this is a stub which returns uniform distribution by default
		return getValue(getLinearCoord(coordinate));

	}

	@Override
	public float[] getValues() {

		if (isInitialized()) {
			// table is initialized. Return from table
			return getProxySubject().getValues();
		}

		// prepare the size of array to return and its content
		int retSize = tableSize();

		// return a new array of desired values
		float[] cache = getValuesCache();
		if (cache != null
				&& cache.length == retSize) {
			// use cache if available
			return cache;
		}

		cache = new float[retSize];

		if (!isUniformMode()) {
			// fill 1st states with 1 and everything else with 0
			for (int cell = 0; cell < cache.length; cell++) {
				cache[cell] = getConstantProb(cell);
			}
		} else {
			// just fill with uniform
			float uniform = getUniformProb();
			Arrays.fill(cache, uniform);
		}

		setValuesCache(cache);
		return cache;
	}

	@Override
	public void purgeVariable(INode variable, boolean normalize) {
		if (isInitialized()) {
			getProxySubject().purgeVariable(variable, normalize);
			return;
		}

		// just remove the variable
		// (no need to reallocate floatcollection if this is a stub)
		this.removeVariable(variable, normalize);
	}

	@Override
	void purgeVariableAndCopy(INode variable) {
		if (isInitialized()) {
			getProxySubject().purgeVariableAndCopy(variable);
			return;
		}
		// a stub has no numbers yet, and so no copy of them
		this.purgeVariable(variable, false);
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
		// reset cache
		setUniformProbCache(null);
		setValuesCache(null);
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
	public int[] getMultidimensionalCoord(int linearCoord) {
		if (isInitialized()) {
			return getProxySubject().getMultidimensionalCoord(linearCoord);
		}
		return super.getMultidimensionalCoord(linearCoord);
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

	@Override
	public String toString() {
		return super.toString() + " -> " + getProxySubject();
	}

	/**
	 * @return the cache of {@link #getUniformProb()}
	 * 
	 * @see #notifyModification()
	 */
	protected Float getUniformProbCache() {
		return uniformProbCache;
	}

	/**
	 * @param uniformProbCache
	 *            : the cache of {@link #getUniformProb()}
	 * 
	 * @see #notifyModification()
	 */
	protected void setUniformProbCache(Float uniformProbCache) {
		this.uniformProbCache = uniformProbCache;
	}

	/**
	 * @return cache of {@link #getValues()}
	 * 
	 * @see #notifyModification()
	 */
	protected float[] getValuesCache() {
		return valuesCache;
	}

	/**
	 * @param valuesCache
	 *            : cache of {@link #getValues()}
	 * 
	 * @see #notifyModification()
	 */
	protected void setValuesCache(float[] valuesCache) {
		this.valuesCache = valuesCache;
	}

}
