package unbbayes.gui.sbn.table.extension;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;
import javax.swing.border.TitledBorder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.controller.IconController;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.gui.table.extension.CountTablePanelBuilder;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.sbn.IOpinionTableBuilder;
import unbbayes.util.Debug;

/**
 * <p>
 * Builder of a panel for probabilistic nodes so that we can edit the table of
 * Subjective Logic's opinions instead of relative frequency (probabilities) to
 * model second-order uncertainty.
 * </p>
 * 
 * <p>
 * An opinion is a tuple of (state1, state2, ..., stateN, uncertainty,
 * baseRate), in which:
 * <ul>
 * <li>state1,...,stateN : these are beliefs on each possible values/states of
 * the random variable.</li>
 * <li>uncertainty : amount of uncommitted belief, also interpreted as epistemic
 * uncertainty. The sum of all beliefs (including this uncommitted belief)
 * should be 1.</li>
 * <li>baseRate : prior probability in the absence of beliefs in
 * state1,...,stateN. This can be uniform by default.</li>
 * </ul>
 * </p>
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class OpinionTablePanelBuilder extends CountTablePanelBuilder {

	private static Logger logger = LoggerFactory.getLogger(OpinionTablePanelBuilder.class);

	/** This will be used to normalize a count table to values between 0 and 1 */
	public static final ITableFunction TABLE_NORMALIZER = new NormalizeTableFunction();

	private IOpinionTableBuilder opinionTableBuilder;

	private PotentialTable opinionTable;

	/**
	 * Default constructor must be kept public so that the plug-in library can
	 * instantiate it.
	 */
	public OpinionTablePanelBuilder() {
		// Auto-generated constructor stub
	}

	@Override
	public JPanel buildProbabilityFunctionEditionPanel() {
		logger.debug("Building opinion table panel...");

		IGUIPotentialTableFactory factory = getGuiTableFactory();

		// translate count table to opinion table
		getOpinionTableBuilder().loadProbabilityFunction(getCountTable());
		opinionTable = (PotentialTable) getOpinionTableBuilder().getOpinionTable();

		factory.setPotentialTable(opinionTable);

		IGUIPotentialTable table = factory.makeTable();

		JTable jTable = table.getTable();

		// Do not allow column 0 (state names) to be edited
		jTable.getColumnModel().getColumn(0).setCellEditor(null);

		if (opinionTable.getVariablesSize() == 1) {
			/**
			 * The owner of this table does not have any parents. The table will look like:
			 * 
			 * <pre>
			 * ==============================
			 * |	States	|	Probability	|
			 * ==============================
			 * |	false	|	.1			|
			 * |	true	|	.9			|
			 * ==============================
			 * </pre>
			 * 
			 * We shall change the header "Probability" to "Opinion".
			 */
			jTable.getColumnModel().getColumn(1).setHeaderValue("Opinion");
			jTable.getTableHeader().repaint();
		}

		// wrap to a JPanel and return it
		JPanel ret = new JPanel(new BorderLayout(0, 0));
		ret.add(table.getTopComponent(), BorderLayout.CENTER);
		ret.setSize(table.getTable().getWidth(), table.getTable().getHeight());
		ret.setPreferredSize(new Dimension(table.getTable().getWidth(), table.getTable().getHeight()));
		ret.setBorder(new TitledBorder("Opinion"));
		ret.setToolTipText("Edit the opinion (beliefs and uncertainty).");

		// add a tool bar and button to copy the counts to CPT and count table
		JToolBar bar = new JToolBar(SwingConstants.VERTICAL);
		JButton updateOriginalButton = new JButton("Update original table",
				IconController.getInstance().getTableIcon());
		updateOriginalButton.setToolTipText("Overwrite the original potential table with the specified opinions");
		bar.add(updateOriginalButton);

		// update the original CPT and count table
		updateOriginalButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				logger.debug("Updating original table...");

				// normalize opinion table
				PotentialTable opinionTable = getOpinionTable();
				TABLE_NORMALIZER.applyFunction(opinionTable);

				// apply changes to the original count table
				getOpinionTableBuilder().applyFunction(opinionTable);

				// extract the count table
				PotentialTable countTable = getCountTable();
				if (countTable == null) {
					// no change can be extracted from a null table
					Debug.println(getClass(), "No count table was found");
					return;
				}
				// normalize the count table
				// use a clone so that original is not changed
				countTable = (PotentialTable) countTable.clone();
				TABLE_NORMALIZER.applyFunction(countTable);

				// extract the CPT
				PotentialTable probTable = getProbTable();
				if (probTable == null) {
					Debug.println(getClass(), "No CPT was found");
					return;
				}

				// fill the CPT with the normalized count table
				for (int cellIndex = 0; cellIndex < countTable.tableSize(); cellIndex++) {
					// translate the index of the cells,
					// because the 2 tables may have cells in different order
					int translatedIndex = probTable.translateTableIndex(countTable, cellIndex);
					// set the current cell
					probTable.setValue(translatedIndex, countTable.getValue(cellIndex));
				}
			}
		});
		ret.add(bar, BorderLayout.WEST);

		return ret;
	}

	/**
	 * @return the object that will translate count tables to/from opinion tables.
	 * 
	 * @see #getOpinionTable()
	 */
	public synchronized IOpinionTableBuilder getOpinionTableBuilder() {
		if (opinionTableBuilder == null) {
			opinionTableBuilder = IOpinionTableBuilder.newInstance();
		}
		return opinionTableBuilder;
	}

	/**
	 * @param opinionTableBuilder : the object that will translate count tables
	 *                            to/from opinion tables.
	 * 
	 * @see #getOpinionTable()
	 */
	public synchronized void setOpinionTableBuilder(IOpinionTableBuilder opinionTableBuilder) {
		this.opinionTableBuilder = opinionTableBuilder;
	}

	/**
	 * @return the last opinion table built at
	 *         {@link #buildProbabilityFunctionEditionPanel()}
	 */
	public PotentialTable getOpinionTable() {
		return opinionTable;
	}

	/**
	 * @param opinionTable : the last opinion table built at
	 *                     {@link #buildProbabilityFunctionEditionPanel()}
	 */
	public void setOpinionTable(PotentialTable opinionTable) {
		this.opinionTable = opinionTable;
	}

	@Override
	public PotentialTable getCountTable() {
		IProbabilityFunction countTable = getOpinionTableBuilder().getProbabilityFunction();
		if (countTable == null) {
			logger.debug(
					"No count table was specified to the opinion table builder. Extracting from the owner node/network");
			getOpinionTableBuilder().loadProbabilityFunction(super.getCountTable());
			countTable = getOpinionTableBuilder().getProbabilityFunction();
		}
		logger.debug("Retrieved count table: {}", countTable);
		return (PotentialTable) countTable;
	}

}
