package unbbayes.prs.mln;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;

import org.kohsuke.args4j.Option;

import tuffy.learn.DNLearner;
import tuffy.main.NonPartInfer;
import tuffy.parse.CommandOptions;
import tuffy.util.Config;
import tuffy.util.TuffyThrownError;
import unbbayes.util.ResourceController;

public class Janela extends JPanel implements KeyListener{

	/**
	 * Says why Infer stopped: the database no longer answers, or what Tuffy found (#654).
	 * @param error what Tuffy threw
	 * @param settings the database that Infer used
	 * @param locale the language
	 */
	private void showInferError(Throwable error, DatabaseConfiguration settings, Locale locale) {
		try (Connection connection = DriverManager.getConnection(Config.db_url, Config.db_username, Config.db_password)) {
			showError(DatabaseErrors.inferError(error, locale), DatabaseErrors.inferErrorTitle(locale));
		} catch (SQLException ex) {
			showError(DatabaseErrors.connectionError(settings, ex, locale), DatabaseErrors.connectionErrorTitle(locale));
		}
	}

	/** Shows an error message; tests replace it. */
	void showError(String message, String title) {
		JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
	}

	
	private static final long serialVersionUID = 1L;

	private CommandOptions options = new CommandOptions();
	
	private Option option;
	
	private static int NONE = 0;
	private static int PRED_ROW = 1;
	private static int FORM_ROW = 2;
	private static int EVID_ROW = 3;
	
	private JSplitPane splitPaneH = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
	private JSplitPane splitPaneV1 = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
	private JSplitPane splitPaneV2 = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
	private JPanel inferPanel = new JPanel();
	private JPanel loadPanel = new JPanel();
	private JPanel parametersPanel = new JPanel();
	private JPanel tabbedPane = new JPanel();
	private JTabbedPane tabbedPane1 = new JTabbedPane();
	private JTabbedPane tabbedPane2= new JTabbedPane();
	private JPanel buttonsPanel = new JPanel();
	
	private JTextField arqMLN = null;
	private JTextField arqEvd = null;
	private JTextField arqQry = null;
	private JTextField query = null;
	private JTextField search = null;
	private JTextField arqOut = null;
	private JTextField cwaPreds = null;
	private JTextField textField = null;
	
	private String MLNFile = "";
	private String EvdFile = "";
	private String QryFile = "";
	
	private static String parameterFileName; 
	
	private JComboBox jCB = null;
	
	private JCheckBox checkBox = null;
	
	private JScrollPane jSP = null;
	private JScrollPane jSPinfer = null;
	private JScrollPane jSPMLNLoad = null;
	private JScrollPane jSPMLNTree = null;
	private JScrollPane jSPMLNTree2 = null;
	private JScrollPane jSPParameters = null;
	
	private JTextArea jTA_MLN = null;
	private JTextArea jTAInfer = null;
	private JTextArea jTA_Tree = null;
	private JTextArea jTA_Parameters = null;
	
	private JButton jB = null;
	private JButton inferButton = null;
	private JButton mLNLoadButton = null;
	private JButton evdLoadButton = null;
	private JButton qryLoadButton = null;
	private JButton mlnSaveButton = null;
	private JButton EvdSaveButton = null;
	private JButton QrySaveButton = null;
	private JButton sendQryButton = null;
	private JButton paramApplyButton = null;
	private JButton paramSaveButton = null;
	private JButton addPredButton = null;
	private JButton rmvPredButton = null;
	private JButton addFormButton = null;
	private JButton rmvFormButton = null;
	private JButton addEvidButton = null;
	private JButton rmvEvidButton = null;
	
	ArrayList<Parameter> parameters = new ArrayList<Parameter>();
	Map <String, Parameter> parameterMap = new HashMap<String, Parameter>();
	Map <String, JComponent> parameterGuiMap = new HashMap<String, JComponent>();
	
	private File loadedFile = null;
	
	
	private String searchString = "";
	private String result = "";
	private ArrayList predicates = new ArrayList<String>();
	private ArrayList formulas = new ArrayList<String>();
	private ArrayList evidences = new ArrayList<String>();
	
	GridBagConstraints c = new GridBagConstraints();
	GridBagConstraints c2 = new GridBagConstraints();
	
	JPanel jpanel; 
	
	public Janela() {
		super();
		initialize();
		jpanel = this;
	}

	private void initialize() {
		createPanels();
		createLabels();
		createFields();
		readParameterConfigurationFile();
		parametersTable();
		createScrollPane();
		createInferTypeComboBoxes();
		createButtons();
		createTabbedPane();
		createListeners();
		
		registerJDBCDriver();
	}
	
	
	private String getPluginDirectory() throws IOException {
		String directory = ""; 
		
		File pluginDirectory = new File ("plugins"); 
		
		boolean directoryOK = false; 
		
		if (pluginDirectory.isDirectory()){
			directory+= pluginDirectory + "/"; 
			for (String names: pluginDirectory.list()){
				if (names.contains("unbbayes.prs.mln")){
					directory+=names + "/";
					directoryOK = true; 
				}
			}
		}
		
		if (!directoryOK){
			throw new IOException("MLN Plugin Directory not found! Can't find parameters.txt file.");
		}
		
		return directory;
	}
	
	private void createPanels(){
		
		this.setLayout(new BorderLayout());
//		this.setPreferredSize(new Dimension(300,200));
		loadPanel.setLayout(new GridBagLayout());
		inferPanel.setLayout(new GridLayout(2,1));
		parametersPanel.setLayout(new GridBagLayout());
		tabbedPane.setLayout(new BorderLayout());
		buttonsPanel.setLayout(new FlowLayout());
		
		c.fill = GridBagConstraints.HORIZONTAL;
		c.insets = new Insets(10, 10, 10, 10);
		c2.fill = GridBagConstraints.HORIZONTAL;
		c2.insets = new Insets(10, 10, 10, 10);
		
//		splitPaneH.setMinimumSize(new Dimension(600,500));
		
		tabbedPane.add(tabbedPane1, BorderLayout.CENTER);
		tabbedPane.add(buttonsPanel, BorderLayout.NORTH);
		
		c.gridx = 0; c.gridy = 0;
		add(splitPaneH, BorderLayout.CENTER);
		
		
		splitPaneH.setLeftComponent(splitPaneV1);
		splitPaneH.setRightComponent(splitPaneV2);
		
		splitPaneV1.setLeftComponent(loadPanel);
		splitPaneV1.setRightComponent(tabbedPane);
		splitPaneV2.setLeftComponent(inferPanel);
		splitPaneV2.setRightComponent(tabbedPane2);
		
	}

	private void createLabels() {
		
//		c.gridx = 0; c.gridy = 5;
//		inferPanel.add(new JLabel("Infer Results"), c);
		
		c.gridx = 0; c.gridy = 0;
		loadPanel.add(new JLabel(Texts.get("mlnFile")), c);
		
		c.gridx = 0; c.gridy = 1;
		loadPanel.add(new JLabel(Texts.get("evidenceFile")), c);
		
		c.gridx = 0; c.gridy = 2;
		loadPanel.add(new JLabel(Texts.get("queryFile")), c);

		c.gridx = 0; c.gridy = 3;
		loadPanel.add(new JLabel(Texts.get("query")), c);
		
		c.gridx = 0; c.gridy = 4;
		loadPanel.add(new JLabel(Texts.get("search")), c);
		
	}
	
	private void createFields() {
		c.gridwidth = 4;
		c.gridx = 1; c.gridy = 0;
		arqMLN = getJTextField(arqMLN, "");
		loadPanel.add(arqMLN, c);

		c.gridx = 1; c.gridy = 1;
		arqEvd = getJTextField(arqEvd, "");
		loadPanel.add(arqEvd, c);
		
		c.gridx = 1; c.gridy = 2;
		arqQry = getJTextField(arqQry, "");
		loadPanel.add(arqQry, c);
		
		c.gridx = 1; c.gridy = 3;
		query = getJTextField(query, "");
		loadPanel.add(query, c);
		
		c.gridx = 1; c.gridy = 4;
		search = getJTextField(search, "");
		search.setText("");
		search.setEnabled(false);
		loadPanel.add(search, c);
		c.gridwidth = 1;

	}
	
	private void readParameterConfigurationFile(){

		try {
			parameterFileName = getPluginDirectory() + "parameters.txt" ; 
	    	BufferedReader in = new BufferedReader(new FileReader(parameterFileName));
	    	System.out.println("Reading parameter file - " + parameterFileName);
	    	String[] lineParam;
	    	String line = "";
	    	int index = -1;
	    	
	    	while (in.ready()) {
	    		line = in.readLine();
	    		if(!line.isEmpty()){
		    		if(line.substring(0, 2).equals("//"));
		    		else{
		    			Parameter parameter = new Parameter();
			    		lineParam = line.split(";", 5);
		
			    		parameter.setLabel(lineParam[0]);
			    		parameter.setAttribute(lineParam[1]);
						parameter.setDescription(lineParam[2]);
						if (lineParam[3].equals("String")) parameter.setVariableType(Parameter.VariableType.String);
						else if (lineParam[3].equals("Integer")) parameter.setVariableType(Parameter.VariableType.Integer);
						else if (lineParam[3].equals("Float")) parameter.setVariableType(Parameter.VariableType.Float);
						else if (lineParam[3].equals("Boolean")) parameter.setVariableType(Parameter.VariableType.Boolean);
						parameter.setDefaultValue(lineParam[4]);
						
						parameters.add(parameter);
		    		}
	    		}
	    	}
	    	
	    	in.close();
	    
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
					Texts.get("operationError"),
					JOptionPane.ERROR_MESSAGE);
	    }
	}
	
	private void parametersTable(){
		
		for (Parameter param : parameters) {
			System.out.print(param.getAttribute() + " - ");
			System.out.print(param.getDescription());
			
			if(param.getVariableType().equals(Parameter.VariableType.String)){
				System.out.print(" [STRING] ");
			}
			
			if(param.getVariableType().equals(Parameter.VariableType.Integer)){
				System.out.print(" [NUMERIC] ");
			}
			
			if(param.getVariableType().equals(Parameter.VariableType.Float)){
				System.out.print(" [NUMERIC] ");
			}
			
			if(param.getVariableType().equals(Parameter.VariableType.Boolean)){
				System.out.print(" [BOOLEAN] ");
			}
			
			System.out.println("Value: " + param.getDefaultValue());
		}
		
		int x = 0, y = 0;
		c.gridx = x; c.gridy = y;
//		parametersPanel.setBorder(BorderFactory.createBevelBorder(1)); 
		parametersPanel.add(new JLabel(Texts.get("parameter")), c);
		c.gridx = ++x;
//		parametersPanel.add(new JLabel("Description"), c);
//		c.gridx = ++x;
		parametersPanel.add(new JLabel(Texts.get("value")), c);
		x = 0; y++;
		
		for (Parameter param : parameters) {
			parameterMap.put(param.getLabel(), param);
			
			c.gridx = x; c.gridy = y;
			JLabel labelParameter = new JLabel(param.getLabel()); 
			parametersPanel.add(labelParameter, c);
			labelParameter.setToolTipText(Texts.parameterDescription(param.getLabel(), param.getDescription()));
//			c.gridx = ++x; 
//			parametersPanel.add(new JLabel(param.getDescription()), c);
			c.gridx = ++x; 
			if((param.getVariableType().equals(Parameter.VariableType.String))
					|| (param.getVariableType().equals(Parameter.VariableType.Integer))
					|| (param.getVariableType().equals(Parameter.VariableType.Float))){
				
				textField = null;
				textField = getJTextField(textField, param.getDefaultValue());
				parameterGuiMap.put(param.getLabel(), textField);
				parametersPanel.add(textField, c);
			}
			else if(param.getVariableType().equals(Parameter.VariableType.Boolean)){
				checkBox = null;
				if(param.getDefaultValue().equals("true")){
					checkBox = getJCheckBox(checkBox, true);
				}
				else checkBox = getJCheckBox(checkBox, false);
				parameterGuiMap.put(param.getLabel(), checkBox);
				parametersPanel.add(checkBox, c);
			}
			x = 0; y++;
		}
		
		c.gridx = 0; c.gridy = y;
		paramApplyButton = getJButton(Texts.get("apply"));
		paramApplyButton.setEnabled(true);
		parametersPanel.add(paramApplyButton, c);
		
		c.gridx = 1; c.gridy = y;
		paramSaveButton = getJButton(Texts.get("save"));
		paramSaveButton.setEnabled(true);
		parametersPanel.add(paramSaveButton, c);
		
//		String[] columns = new String[]{"Parameter", "Attribute", "Description", "Value"};
//		System.out.println(columns);
//		columns = {"a","b","c","d"};
	}		
	
	private void createInferTypeComboBoxes() {
		
		JPanel panelComboBox = new JPanel(); 
		panelComboBox.add(new JLabel(Texts.get("inferenceType"))); 
		panelComboBox.add(getInferenceTypeComboBox()); 
		inferPanel.add(panelComboBox);
		
	}
		
	private void createScrollPane() {
		jTAInfer = getJTextArea(jTAInfer);
		c.gridx = 0; c.gridy = 5;
		c.gridheight = 7;
		c.gridwidth = 4;
		jSPinfer = getJScrollPaneTA(jTAInfer);
		inferPanel.add(jSPinfer, c);
		c.gridheight = 1;
		c.gridwidth = 1;

		c.gridx = 0; c.gridy = 5;
		c.gridheight = 7;
		c.gridwidth = 4;
		jSPParameters = getJScrollPanePanel(parametersPanel);
		inferPanel.add(jSPParameters, c);
		c.gridheight = 1;
		c.gridwidth = 1;
		
		jTA_MLN = getJTextArea(jTA_MLN);
		c.gridx = 0; c.gridy = 2;
		c.gridheight = 7;
		c.gridwidth = 5;
		jSPMLNLoad = getJScrollPaneTA(jTA_MLN);
		loadPanel.add(jSPMLNLoad, c);
		c.gridheight = 1;
		
		jTA_Tree = getJTextArea(jTA_Tree);
		c.gridx = 0; c.gridy = 9;
		c.gridheight = 7;
		c.gridwidth = 5;
		jSPMLNTree = getJScrollPaneTA(jTA_Tree);
		loadPanel.add(jSPMLNTree, c);
		c.gridheight = 1;
		c.gridwidth = 1;
	}
	
	private void createButtons() {
		
		inferButton = getJButton(Texts.get("infer"));
		inferButton.setEnabled(false);
		
		JPanel buttonPanel =  new JPanel();
		buttonPanel.add(new JLabel()); 
		buttonPanel.add(inferButton);
		
		inferPanel.add(buttonPanel);
		
		c.gridx = 5; c.gridy = 0;
		mLNLoadButton = getJButton(Texts.get("load"));
		loadPanel.add(mLNLoadButton, c);

		c.gridx = 5; c.gridy = 1;
		evdLoadButton = getJButton(Texts.get("load"));
		loadPanel.add(evdLoadButton, c);
		
		c.gridx = 5; c.gridy = 2;
		qryLoadButton = getJButton(Texts.get("load"));
		loadPanel.add(qryLoadButton, c);
		
		c.gridx = 5; c.gridy = 3;
		sendQryButton = getJButton(Texts.get("send"));
		loadPanel.add(sendQryButton, c);
		
		c.gridx = 6; c.gridy = 0;
		mlnSaveButton = getJButton(Texts.get("save"));
		loadPanel.add(mlnSaveButton, c);
		
		c.gridx = 6; c.gridy = 1;
		EvdSaveButton = getJButton(Texts.get("save"));
		loadPanel.add(EvdSaveButton, c);
		
		c.gridx = 6; c.gridy = 2;
		QrySaveButton = getJButton(Texts.get("save"));
		loadPanel.add(QrySaveButton, c);
		
		addPredButton = getJButton(Texts.get("addPredicate"));
		addPredButton.setEnabled(false);
		buttonsPanel.add(addPredButton);
		
		rmvPredButton = getJButton(Texts.get("removePredicate"));
		rmvPredButton.setEnabled(false);
		buttonsPanel.add(rmvPredButton);
		
		addFormButton = getJButton(Texts.get("addFormula"));
		addFormButton.setEnabled(false);
		buttonsPanel.add(addFormButton);
		
		rmvFormButton = getJButton(Texts.get("removeFormula"));
		rmvFormButton.setEnabled(false);
		buttonsPanel.add(rmvFormButton);
		
		addEvidButton = getJButton(Texts.get("addEvidence"));
		addEvidButton.setEnabled(false);
		buttonsPanel.add(addEvidButton);
		
		rmvEvidButton = getJButton(Texts.get("removeEvidence"));
		rmvEvidButton.setEnabled(false);
		buttonsPanel.add(rmvEvidButton);
		
	}
	
	private void createTabbedPane(){
		
		tabbedPane1.addTab(Texts.get("textTab"), null, jSPMLNTree,	Texts.get("textTabTip"));
		tabbedPane1.setMnemonicAt(0, KeyEvent.VK_2);
		
		tabbedPane1.addTab(Texts.get("modelTab"), null, jSPMLNTree2, Texts.get("modelTabTip"));
		tabbedPane1.setMnemonicAt(0, KeyEvent.VK_3);
		
		tabbedPane2.addTab(Texts.get("inferenceTab"), null, jSPinfer, Texts.get("inferenceTab"));
		tabbedPane2.setMnemonicAt(0, KeyEvent.VK_1);

		tabbedPane2.addTab("MLN", null, jSPMLNLoad, "MLN");
		tabbedPane2.setMnemonicAt(0, KeyEvent.VK_4);
		
		tabbedPane2.addTab(Texts.get("parametersTab"), null, jSPParameters, Texts.get("parametersTab"));
		tabbedPane2.setMnemonicAt(0, KeyEvent.VK_5);
		
	}
	
	public void simpleTree(int expandedRow) {
		try {
			this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

			DefaultMutableTreeNode parent = new DefaultMutableTreeNode("MLN", true); 
			DefaultMutableTreeNode pred = new DefaultMutableTreeNode(Texts.get("predicates"));
			DefaultMutableTreeNode form = new DefaultMutableTreeNode(Texts.get("formulas"));
			DefaultMutableTreeNode evid = new DefaultMutableTreeNode(Texts.get("evidence"));
			parent.add(pred);
			parent.add(form);
			parent.add(evid);
			
			try {
				BufferedReader in = new BufferedReader(new FileReader(MLNFile));
		    	predicates.clear();
		    	formulas.clear();
		    	evidences.clear();
		    	String line = "";
		    	int index = -1;
		    	int index2 = -1;
		    	int count = 0;
		    	while (in.ready()) {
		    		line = in.readLine();
		    		if(!line.isEmpty()){
			    		if(line.substring(0, 2).equals("//"));
			    		else if(line.substring(0, 2).equals("/*")){
			    			while(index == -1){
			    				line = in.readLine();
			    				index = line.indexOf("*/");
			    			}
			    			index = -1;
			    		}
			    		else{
			    			if(!searchString.equals("")){
			    				index2 = line.indexOf(searchString);
			    			}
			    			else{
			    				index2 = 1;
			    			}
			    			if(index2 != -1){
				    			if(!IsIntNumber(line.substring(0, 1)) && (!line.substring(0, 1).equals("-"))){
				    				DefaultMutableTreeNode p = new DefaultMutableTreeNode(line);
				    				pred.add(p);
				    				predicates.add(line);
				    			}
				    			else{
				    				DefaultMutableTreeNode f = new DefaultMutableTreeNode(line);
				    				form.add(f);
				    				formulas.add(line);
				    			}
			    			}
			    		}
		    		}
		    	}
		    	in.close();
		    	
		    } catch (IOException ex) {
//		    	ex.printStackTrace(); 
//				JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
//						Texts.get("operationError"),
//						JOptionPane.ERROR_MESSAGE);
//				return; 
		    }
			
			try {
				BufferedReader in = new BufferedReader(new FileReader(EvdFile));
		    	String line = "";
		    	int index2 = -1;
		    	while (in.ready()) {
		    		line = in.readLine();
		    		if(!line.isEmpty()){
		    			if(!searchString.equals("")){
		    				index2 = line.indexOf(searchString);
		    			}
		    			else{
		    				index2 = 1;
		    			}
		    			if(index2 != -1){
			    			DefaultMutableTreeNode e = new DefaultMutableTreeNode(line);
		    				evid.add(e);
		    				evidences.add(line);
		    			}
		    		}
		    	}
			} catch (IOException ex) {
//				ex.printStackTrace(); 
//				JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
//						Texts.get("operationError"),
//						JOptionPane.ERROR_MESSAGE);
//				return; 
		    }
				
			JTree tree = new JTree(parent);
			tree.expandRow(expandedRow);
			
			tabbedPane1.remove(jSPMLNTree2);
			jSPMLNTree2 = new JScrollPane(tree);
			tabbedPane1.add(Texts.get("modelTab"), jSPMLNTree2);
			
			int index = tabbedPane1.indexOfComponent(jSPMLNTree2);
	        tabbedPane1.setSelectedIndex(index);
		
		} finally {
			  this.setCursor(Cursor.getDefaultCursor());
		}
	}
	
	private void createListeners() {

//		inferButton.addActionListener(new ActionListener() {
		ActionListener infer = new ActionListener() {
			
			public void actionPerformed(ActionEvent e) {
				
				String args = "-marginal -i samples/smoke/prog.mln -e samples/smoke/evidence.db " +
						"-queryFile samples/smoke/query.db -r out.txt";
				
				String[] argsArray;
				argsArray = args.split(" ");
				
				options.marginal = false;
				options.dual = false;
				
				for (final String arg : argsArray){
					System.out.println(arg);
				}
				
				System.out.println("\nresultado da combobox: \n" + jCB.getSelectedItem());
				
				
				
				System.out.println("*** Welcome to mine " + Config.product_name + "!");
//				CommandOptions options = NewUI.parseCommand(argsArray);
				
				
				//Configurations da base de dados Postgresql: 
				
				// Tuffy needs a PostgreSQL server: say so, and where its settings are, if it can't be reached (#511)
				Locale locale = ResourceController.newInstance().getDefaultLocale();
				DatabaseConfiguration databaseConfiguration;
				try {
					databaseConfiguration = getDataBaseConfiguration();
				} catch (IOException e2) {
					e2.printStackTrace(); 
					JOptionPane.showMessageDialog(jpanel, DatabaseErrors.settingsError(e2, locale), 
							DatabaseErrors.settingsErrorTitle(locale),
							JOptionPane.ERROR_MESSAGE);
					return; 
				}
				
				try {
					Connection con = 
							DriverManager.getConnection(Config.db_url, Config.db_username, 
									Config.db_password );
					con.close();
				} catch (SQLException ex) {
					JOptionPane.showMessageDialog(jpanel, DatabaseErrors.connectionError(databaseConfiguration, ex, locale), 
							DatabaseErrors.connectionErrorTitle(locale),
							JOptionPane.ERROR_MESSAGE);
					return; 
				}
				
				// Tuffy's schema set-up must work on PostgreSQL 14 or later (#652); NonPartInfer doesn't load NewInfer
				TuffyCompatibility.startRun();
				
				
				if(jCB.getSelectedIndex() == MARGINAL){
					options.marginal = true;
				}
				if(jCB.getSelectedIndex() == DUAL){
					options.dual = true;
				}
				
				System.out.println("cwaPreds: " + options.cwaPreds);
				
				options.fprog = MLNFile;
				options.fevid = EvdFile;
				
				if(QryFile.equals("")){
					options.fquery = null;
				}
				else{
					options.fquery = QryFile;
				}
				
				// Tuffy also writes its answer to files (out.txt.map, out.txt.marginal): not in the working folder (#657)
				options.fout = new File(System.getProperty("java.io.tmpdir"), "unbbayes-mln-out.txt").getPath();
				
				// Tuffy's errors end this run, not UnBBayes (#654). No earlier answer stays, as it isn't this run's.
				result = "";
				jTAInfer.setText(result);
				try {
				if(!options.isDLearningMode){
					System.out.println("disablePartition" + options.disablePartition);
					// INFERENCE
					if(!options.disablePartition){
						System.out.println("Run non Par Infer 1");
						// only this run's answer (#657)
						result = (String) new NewPartInfer().run(options);
						System.out.println("Back to code");
					}else{
						System.out.println("Run Non Part Infer 2");
						new NonPartInfer().run(options);
					}
				}else{
					//LEARNING
					try {
						System.out.println("Run DN Learner");
						new DNLearner().run(options);
					} catch (SQLException e1) {
						e1.printStackTrace();
						JOptionPane.showMessageDialog(jpanel, e1.getMessage(), 
								Texts.get("operationError"),
								JOptionPane.ERROR_MESSAGE);
						return; 
					}
				}
				} catch (TuffyThrownError | RuntimeException | OutOfMemoryError ex) {
					ex.printStackTrace();
					showInferError(ex, databaseConfiguration, locale);
					return;
				}
//				janela.criarPopup(container);
				jTAInfer.setText(result);
			}

			private DatabaseConfiguration getDataBaseConfiguration() throws IOException {
								
				DatabaseConfiguration databaseConfiguration = new DatabaseConfiguration();
				
				Config.db_url = databaseConfiguration.getJdbc();
				Config.db_username = databaseConfiguration.getUser();
				Config.db_password = databaseConfiguration.getPassword();
				
				String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
				
				String user = System.getProperty("user.name").toLowerCase().replaceAll("\\W", "_");
				
				String machine = null;
				
				try {
					machine = 
							java.net.InetAddress.getLocalHost().getHostName().toLowerCase().replaceAll("\\W", "_");
				} catch (UnknownHostException e2) {
					e2.printStackTrace();
				}
				
				System.out.println(machine);
				
				String prod = Config.product_line;
				
				// the same name on every run, not one that grows (#657)
				Config.db_schema = prod + "_" + machine + "_" + user + "_" + pid;
				
				return databaseConfiguration; 
			}
		};
		
		
		ActionListener cursorInfer = CursorController.createListener(this, infer);
		inferButton.addActionListener(cursorInfer);
		
		mLNLoadButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				JFileChooser fc = new JFileChooser();
				 // restringe a amostra a diretorios apenas
				fc.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
			    fc.setCurrentDirectory (new File(FileWindows.startFolder()));

			    int res = fc.showOpenDialog(null);
			    //if(res!=null){
            	if(res == JFileChooser.APPROVE_OPTION){
            		loadedFile = fc.getSelectedFile();
            		FileWindows.remember(fc);
            		System.out.println(loadedFile);
            		MLNFile = loadedFile.toString();
            		MLNFile = loadedFile.getPath();
            		simpleTree(NONE);
            		System.out.println(MLNFile);
            		if(!MLNFile.equals("")){
            			arqMLN.setText(MLNFile);
            			addPredButton.setEnabled(true);
            			rmvPredButton.setEnabled(true);
            			addFormButton.setEnabled(true);
            			rmvFormButton.setEnabled(true);
            			search.setEnabled(true);
            		}
            		if((!MLNFile.equals("")) && (!EvdFile.equals("")) && ((!QryFile.equals("")) || (!query.getText().equals("")))){
            			inferButton.setEnabled(true);
            		}
            	}
			    try {
//			        BufferedReader in = new BufferedReader(new FileReader(arqMLN.getText()));
			    	BufferedReader in = new BufferedReader(new FileReader(MLNFile));
			    	String str = "";
			    	while (in.ready()) {
			    		str += in.readLine() + "\n";
//			                process(str);
			    	}
			    	jTA_MLN.setText(str);
			    	in.close();
			    } catch (IOException ex) {
			    }
			    try {
//			        BufferedReader in = new BufferedReader(new FileReader(arqMLN.getText()));
//			        System.out.println("arqMLN: " + arqMLN.getText() + "MLNFile: " + MLNFile);
			    	BufferedReader in = new BufferedReader(new FileReader(MLNFile));
			    	String str = "";
			    	String line = "";
			    	String comment = "//";
			    	int index = -1;
			    	while (in.ready()) {
			    		line = in.readLine() + "\n";
			    		if (line.length() == 1);
			    		else if (line.substring(0, 2).equals(comment));
			    		else if(line.substring(0, 2).equals("/*")){
			    			while(index == -1){
			    				line = in.readLine();
			    				index = line.indexOf("*/");
			    			}
			    			index = -1;
			    		}
			    		else {
			    			str += line;
//			    			System.out.println("str: " + str);
//			                process(str);
			    		}
//			    		System.out.println("line: " + line);
			    	}
			    	jTA_Tree.setText(str);
			    	in.close();
			    } catch (IOException ex) {
			    }
			    int index = tabbedPane1.indexOfComponent(jSPMLNTree2);
		        tabbedPane1.setSelectedIndex(index);
			}
		});
		
		evdLoadButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				JFileChooser fc = new JFileChooser();
				// restringe a amostra a diretorios apenas
				fc.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
				fc.setCurrentDirectory (new File(FileWindows.startFolder()));
				
				int res = fc.showOpenDialog(null);
				//if(res!=null){
				if(res == JFileChooser.APPROVE_OPTION){
					loadedFile = fc.getSelectedFile();
					FileWindows.remember(fc);
					System.out.println(loadedFile);
					EvdFile = loadedFile.toString();
					EvdFile = loadedFile.getPath();
					simpleTree(NONE);
					System.out.println(EvdFile);
					if(!EvdFile.equals("")){
						arqEvd.setText(EvdFile);
						addEvidButton.setEnabled(true);
						rmvEvidButton.setEnabled(true);
						search.setEnabled(true);
					}
					if((!MLNFile.equals("")) && (!EvdFile.equals("")) && ((!QryFile.equals("")) || (!query.getText().equals("")))){
            			inferButton.setEnabled(true);
            		}
				}

				int index = tabbedPane1.indexOfComponent(jSPMLNTree2);
				tabbedPane1.setSelectedIndex(index);
			}
		});
		
		qryLoadButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				JFileChooser fc = new JFileChooser();
				// restringe a amostra a diretorios apenas
				fc.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
				fc.setCurrentDirectory (new File(FileWindows.startFolder()));
				
				int res = fc.showOpenDialog(null);
				//if(res!=null){
				if(res == JFileChooser.APPROVE_OPTION){
					loadedFile = fc.getSelectedFile();
					FileWindows.remember(fc);
					System.out.println(loadedFile);
					QryFile = loadedFile.toString();
					QryFile = loadedFile.getPath();
					simpleTree(NONE);
					System.out.println(QryFile);
					if(!QryFile.equals("")){
						arqQry.setText(QryFile);
					}
					if((!MLNFile.equals("")) && (!EvdFile.equals("")) && ((!QryFile.equals("")) || (!query.getText().equals("")))){
            			inferButton.setEnabled(true);
            		}
				}
				
				int index = tabbedPane1.indexOfComponent(jSPMLNTree2);
				tabbedPane1.setSelectedIndex(index);
			}
		});
		
		sendQryButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				options.queryAtoms = query.getText();
				if((!MLNFile.equals("")) && (!EvdFile.equals("")) && ((!QryFile.equals("")) || (!query.getText().equals("")))){
        			inferButton.setEnabled(true);
        		}
			}
		});
		
		
//		****** Buttons for lead with the tree mode ******
		
		addPredButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JTextArea inputTA = new javax.swing.JTextArea("");  
				JScrollPane scrollPane = new javax.swing.JScrollPane(inputTA);
				scrollPane.setPreferredSize(new Dimension(350, 150));
		        JOptionPane.showMessageDialog(null, scrollPane, Texts.get("inputPredicates"), 3);
		        input = inputTA.getText();
		        
		        if(!input.equals("")){
		        	String line = input + "\n";
			        try {
//				        BufferedReader in = new BufferedReader(new FileReader("samples/smoke/prog.mln"));
				    	BufferedReader in = new BufferedReader(new FileReader(MLNFile));
				    	while (in.ready()) {
				    		line = line + in.readLine() + "\n";
				    	}
				    	in.close();
				    } catch (IOException ex) {
				    }
			        
			        try {
//						BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln"));
						BufferedWriter add = new BufferedWriter(new FileWriter(MLNFile));
				    	add.write(line+"\n");
				    	add.close();
				    } catch (IOException ex) {
				    	System.out.println("File Not Found!");
				    }
			        
			        simpleTree(PRED_ROW);
			        JOptionPane.showMessageDialog(null, Texts.get("predicateAdded"));
		        }
		        index = tabbedPane1.indexOfComponent(jSPMLNTree2);
		        tabbedPane1.setSelectedIndex(index);
			}
		});

		rmvPredButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JComboBox inputCB = new JComboBox(predicates.toArray());
				JOptionPane.showMessageDialog(null, inputCB, Texts.get("choosePredicate"), 3);
				String lines = "";
				String line;
				int answer;
				
				answer = JOptionPane.showConfirmDialog(null, Texts.get("confirmRemovePredicate", inputCB.getSelectedItem()));
				if(answer == 0){
					try {
	//			        BufferedReader in = new BufferedReader(new FileReader("samples/smoke/prog.mln"));
				    	BufferedReader in = new BufferedReader(new FileReader(MLNFile));
				    	while (in.ready()) {
				    		line = in.readLine();
				    		if(!inputCB.getSelectedItem().equals(line)){
				    			lines = lines + line + "\n";
				    		}
				    	}
				    	in.close();
				    } catch (IOException ex) {
				    }
					
					try {
	//					BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln"));
						BufferedWriter rmv = new BufferedWriter(new FileWriter(MLNFile));
				    	rmv.write(lines);
				    	rmv.close();
				    	simpleTree(PRED_ROW);
						JOptionPane.showMessageDialog(null, Texts.get("predicateRemoved"));
				    } catch (IOException ex) {
				    	ex.printStackTrace();
						JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
								Texts.get("operationError"),
								JOptionPane.ERROR_MESSAGE);
						return; 
				    }
	
					index = tabbedPane1.indexOfComponent(jSPMLNTree2);
					tabbedPane1.setSelectedIndex(index);
				}
			}
		});
		
		addFormButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JTextArea inputTA = new JTextArea("");  
				JScrollPane scrollPane = new javax.swing.JScrollPane(inputTA);
				scrollPane.setPreferredSize(new Dimension(350, 150));
		        JOptionPane.showMessageDialog(null, scrollPane, Texts.get("inputFormulas"), 3);
		        input = inputTA.getText();
		        
		        if(!input.equals("")){
					try {
//						BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln", true));
						BufferedWriter add = new BufferedWriter(new FileWriter(MLNFile, true));
						add.write("\n" + input);
						add.close();
					} catch (IOException ex) {
						ex.printStackTrace(); 
						JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
								Texts.get("operationError"),
								JOptionPane.ERROR_MESSAGE);
						return; 
					}
					
					simpleTree(FORM_ROW);
					JOptionPane.showMessageDialog(null, Texts.get("formulaAdded"));
		        }
//		        tabbedPane1.setFocusable(true);
				index = tabbedPane1.indexOfComponent(jSPMLNTree2);
				tabbedPane1.setSelectedIndex(index);
			}
		});

		rmvFormButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JComboBox inputCB = new JComboBox(formulas.toArray());
				JOptionPane.showMessageDialog(null, inputCB, Texts.get("chooseFormula"), 3);
				String lines = "";
				String line;
				int answer;
				
				answer = JOptionPane.showConfirmDialog(null, Texts.get("confirmRemoveFormula", inputCB.getSelectedItem()));
				if(answer == 0){
					try {
	//			        BufferedReader in = new BufferedReader(new FileReader("samples/smoke/prog.mln"));
				    	BufferedReader in = new BufferedReader(new FileReader(MLNFile));
				    	while (in.ready()) {
				    		line = in.readLine();
				    		if(!inputCB.getSelectedItem().equals(line)){
				    			lines = lines + line + "\n";
				    		}
				    	}
				    	in.close();
				    } catch (IOException ex) {
				    }
					
					try {
	//					BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln"));
						BufferedWriter rmv = new BufferedWriter(new FileWriter(MLNFile));
				    	rmv.write(lines);
				    	rmv.close();
				    	simpleTree(FORM_ROW);
						JOptionPane.showMessageDialog(null, Texts.get("formulaRemoved"));
				    } catch (IOException ex) {
				    	System.out.println("File Not Found!");
				    }
	
					index = tabbedPane1.indexOfComponent(jSPMLNTree2);
					tabbedPane1.setSelectedIndex(index);
				}
				
			}
				
		});
		
		addEvidButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JTextArea inputTA = new javax.swing.JTextArea("");  
				JScrollPane scrollPane = new javax.swing.JScrollPane(inputTA);
				scrollPane.setPreferredSize(new Dimension(350, 150));
				JOptionPane.showMessageDialog(null, scrollPane, Texts.get("inputEvidence"), 3);
				input = inputTA.getText();
				
				if(!input.equals("")){
					String line = input + "\n";
					try {
//				        BufferedReader in = new BufferedReader(new FileReader("samples/smoke/prog.mln"));
						BufferedReader in = new BufferedReader(new FileReader(EvdFile));
						while (in.ready()) {
							line = line + in.readLine() + "\n";
						}
						in.close();
					} catch (IOException ex) {
					}
					
					try {
//						BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln"));
						BufferedWriter add = new BufferedWriter(new FileWriter(EvdFile));
						add.write(line+"\n");
						add.close();
					} catch (IOException ex) {
						ex.printStackTrace();
						JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
								Texts.get("operationError"),
								JOptionPane.ERROR_MESSAGE);
						return; 
					}
					
					simpleTree(EVID_ROW);
					JOptionPane.showMessageDialog(null, Texts.get("evidenceAdded"));
				}
				index = tabbedPane1.indexOfComponent(jSPMLNTree2);
				tabbedPane1.setSelectedIndex(index);
			}
		});
		
		rmvEvidButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				int index;
				String input = "";
				JComboBox inputCB = new JComboBox(evidences.toArray());
				JOptionPane.showMessageDialog(null, inputCB, Texts.get("chooseEvidence"), 3);
				String lines = "";
				String line;
				int answer;
				
				answer = JOptionPane.showConfirmDialog(null, Texts.get("confirmRemoveEvidence", inputCB.getSelectedItem()));
				if(answer == 0){
					try {
						BufferedReader in = new BufferedReader(new FileReader(EvdFile));
						while (in.ready()) {
							line = in.readLine();
							if(!inputCB.getSelectedItem().equals(line)){
								lines = lines + line + "\n";
							}
						}
						in.close();
					} catch (IOException ex) {
					}
					
					try {
						//					BufferedWriter add = new BufferedWriter(new FileWriter("samples/smoke/prog.mln"));
						BufferedWriter rmv = new BufferedWriter(new FileWriter(EvdFile));
						rmv.write(lines);
						rmv.close();
						simpleTree(EVID_ROW);
						JOptionPane.showMessageDialog(null, Texts.get("evidenceRemoved"));
					} catch (IOException ex) {
						System.out.println("File Not Found!");
					}
					
					index = tabbedPane1.indexOfComponent(jSPMLNTree2);
					tabbedPane1.setSelectedIndex(index);
				}
			}
		});

//		******   ******
		
		
		
		mlnSaveButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
			        BufferedWriter out = new BufferedWriter(new FileWriter(MLNFile));
			        out.write(jTA_MLN.getText());
			        out.close();
			    } catch (IOException ex) {
			    	ex.printStackTrace();
					JOptionPane.showMessageDialog(jpanel, ex.getMessage(), 
							Texts.get("operationError"),
							JOptionPane.ERROR_MESSAGE);
					return; 
			    }
			}
		});
		
		
		paramApplyButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					BufferedWriter out = new BufferedWriter(new FileWriter(parameterFileName));
//					out.write("Escreveu");
					Set<Map.Entry<String,Parameter>> sParam = parameterMap.entrySet();
					Iterator itParam = sParam.iterator();
					System.out.println(sParam.getClass());
					
					Set<Map.Entry<String,JComponent>> sGui = parameterGuiMap.entrySet();
					Iterator itGui = sGui.iterator();
					System.out.println(sGui.getClass());
					
					while(itParam.hasNext()){
						Map.Entry mParam = (Map.Entry)itParam.next();
						System.out.println("mParam -> "+mParam.getKey());
						while(itGui.hasNext()){
							Map.Entry mGui = (Map.Entry)itGui.next();
							System.out.println("paramKey "+mParam.getKey()+", GuiKey "+mGui.getKey());
							if(mParam.getKey().equals(mGui.getKey())){
								System.out.println("entrou");
								Parameter param =  ((Entry<String,Parameter>) mParam).getValue();
								if(mGui.getValue().getClass().equals(textField.getClass())){
									JTextField value = ((Entry<String,JTextField>) mGui).getValue();
									out.write(param.getAttribute()+" = "+value.getText()+"\n");
								}
								else if(mGui.getValue().getClass().equals(checkBox.getClass())){
									JCheckBox value = ((Entry<String,JCheckBox>) mGui).getValue();
									out.write(param.getAttribute()+" = "+value.isSelected()+"\n");
								}
								else System.out.println(mGui.getValue().getClass());
								System.out.println("passou");
							}
						}
						itGui = sGui.iterator();
					}
						
					out.close();
				} catch (IOException ex) {
				}
				System.out.println("*****************************************************");
//				CommandOptions options = new CommandOptions();
				int k=0;
				Field[] fields = options.getClass().getDeclaredFields();
				for(Field f : fields){
					Annotation[] annotations = f.getDeclaredAnnotations();
				
					for(Annotation annotation : annotations){
					    if(annotation instanceof Option){
					    	Option option = (Option) annotation;
					        System.out.println("annotation: " + option.name());
					    }
					}
					System.out.println("name: " + f.getName());
//					System.out.println(f.get
				}
				System.out.println("*****************************************************");
			}
		});
	
		
		paramSaveButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					Field[] fields = options.getClass().getDeclaredFields();
					
					BufferedWriter out = new BufferedWriter(new FileWriter(parameterFileName));
//					out.write("Escreveu");
					Set<Map.Entry<String,Parameter>> sParam = parameterMap.entrySet();
					Iterator itParam = sParam.iterator();
					System.out.println(sParam.getClass());
					
					Set<Map.Entry<String,JComponent>> sGui = parameterGuiMap.entrySet();
					Iterator itGui = sGui.iterator();
					System.out.println(sGui.getClass());
					
					while(itParam.hasNext()){
						Map.Entry mParam = (Map.Entry)itParam.next();
						System.out.println("mParam -> "+mParam.getKey());
						while(itGui.hasNext()){
							Map.Entry mGui = (Map.Entry)itGui.next();
							System.out.println("paramKey "+mParam.getKey()+", GuiKey "+mGui.getKey());
							if(mParam.getKey().equals(mGui.getKey())){
								System.out.println("entrou");
								Parameter param =  ((Entry<String,Parameter>) mParam).getValue();
								if(mGui.getValue().getClass().equals(textField.getClass())){
									JTextField value = ((Entry<String,JTextField>) mGui).getValue();
									
									for(Field field : fields){
										Annotation[] annotations = field.getDeclaredAnnotations();
									
										for(Annotation annotation : annotations){
										    if(annotation instanceof Option){
										    	option = (Option) annotation;
//										        System.out.println("annotation: " + option.name());
										    }
										}
//										System.out.println("name: " + field.getName());

										Object fieldValue = null;
										try {
											fieldValue = field.get(options);
										} catch (IllegalArgumentException e2) {
											e2.printStackTrace();
										} catch (IllegalAccessException e2) {
											e2.printStackTrace();
										} 
										if(option.name().equals(param.getLabel())){
											if(param.getVariableType().equals(Parameter.VariableType.String)){
												try {
													field.set(options, value.getText());
												} catch (IllegalArgumentException e1) {
													e1.printStackTrace();
												} catch (IllegalAccessException e1) {
													e1.printStackTrace();
												}
	//											System.out.println("++++++++++++++++++ -marginal: "+options.marginal);
											}
											else if(param.getVariableType().equals(Parameter.VariableType.Integer)){
												try {
													field.set(options, Integer.parseInt(value.getText()));
												} catch (IllegalArgumentException e1) {
													e1.printStackTrace();
												} catch (IllegalAccessException e1) {
													e1.printStackTrace();
												}
	//											System.out.println("++++++++++++++++++ -marginal: "+options.marginal);
											}
										}
//									    if (fieldValue != null) {
//									        System.out.println(field.getName() + "=" + fieldValue);
//									    }
									}
									
									out.write(param.getLabel()+" = "+value.getText()+"\n");
								}
								else if(mGui.getValue().getClass().equals(checkBox.getClass())){
									JCheckBox value = ((Entry<String,JCheckBox>) mGui).getValue();

									for(Field field : fields){
										Annotation[] annotations = field.getDeclaredAnnotations();
									
										for(Annotation annotation : annotations){
										    if(annotation instanceof Option){
										    	option = (Option) annotation;
//										        System.out.println("annotation: " + option.name());
										    }
										}
//										System.out.println("name: " + field.getName());

										Object fieldValue = null;
										try {
											fieldValue = field.get(options);
										} catch (IllegalArgumentException e2) {
											e2.printStackTrace();
										} catch (IllegalAccessException e2) {
											e2.printStackTrace();
										} 
										if(option.name().equals(param.getLabel())){
											try {
												if(value.isSelected()){
													field.set(options, true);
												}
												else{
													field.set(options, false);
												}
											} catch (IllegalArgumentException e1) {
												e1.printStackTrace();
											} catch (IllegalAccessException e1) {
												e1.printStackTrace();
											}
//											System.out.println("++++++++++++++++++ -marginal: "+options.marginal);
										}
//									    if (fieldValue != null) {
//									        System.out.println(field.getName() + "=" + fieldValue);
//									    }
									}
									
									out.write(param.getLabel()+" = "+value.isSelected()+"\n");
								}
								else System.out.println(mGui.getValue().getClass());
								System.out.println("passou");
							}
						}
						itGui = sGui.iterator();
					}
						
					out.close();
				} catch (IOException ex) {
				}
				System.out.println("*****************************************************");
				
			}
		});

		search.addKeyListener(this);
			if((!MLNFile.equals("")) || (!EvdFile.equals(""))){
				search.setEnabled(true);
			}
		}
	
	
	private JTextField getJTextField(JTextField jTF, String nome) {
		if (jTF == null) {
			jTF = new JTextField(15);
			jTF.setText(nome);
		}
		return jTF;
	}
	
	private JTextArea getJTextArea(JTextArea jTA) {
		if (jTA == null) {
			jTA = new JTextArea();
		}
		return jTA;
	}
	
	public JScrollPane getJScrollPaneTA(JTextArea jTA) {
		jSP = new JScrollPane(getJTextArea(jTA));
		jSP.setPreferredSize(new Dimension(250,180));
		
		return jSP;
	}
	
	public JScrollPane getJScrollPanePanel(JPanel jPanel) {
		jSP = new JScrollPane(jPanel);
		jSP.setPreferredSize(new Dimension(250,180));
		
		return jSP;
	}
	
	/** Positions of the inference types in the combo box (#512). */
	static final int DUAL = 0, MARGINAL = 1, MAP = 2;

	private JComboBox getInferenceTypeComboBox() {
		if (jCB == null) {
			jCB = new JComboBox();
			
			// in the order of DUAL, MARGINAL and MAP: the inference reads the selected index (#512)
			jCB.addItem(Texts.get("dual"));
			jCB.addItem(Texts.get("marginal"));
			jCB.addItem(Texts.get("map"));
		}
		return jCB;
	}

	private JCheckBox getJCheckBox(JCheckBox jCheckBox, Boolean value) {
		if (jCheckBox == null) {
			jCheckBox = new JCheckBox();
			
			jCheckBox.setSelected(value);
		}
		return jCheckBox;
	}
	
	private JButton getJButton(String name) {
		jB = new JButton(name);

		return jB;
	}
	
	private DefaultMutableTreeNode processHierarchy(Object[] hierarchy) {
	    DefaultMutableTreeNode node =
	      new DefaultMutableTreeNode(hierarchy[0]);
	    DefaultMutableTreeNode child;
	    for(int i=1; i<hierarchy.length; i++) {
	      Object nodeSpecifier = hierarchy[i];
	      if (nodeSpecifier instanceof Object[])  // Ie node with children
	        child = processHierarchy((Object[])nodeSpecifier);
	      else
	        child = new DefaultMutableTreeNode(nodeSpecifier); // Ie Leaf
	      node.add(child);
	    }
	    return(node);
	}
	
	public boolean IsIntNumber(String num){
	    try{
	        Integer.parseInt(num);
	    } catch(NumberFormatException nfe) {
	        return false;
	    }
	    return true;
	}

	public void keyPressed(KeyEvent e) {
//		System.out.println("caracter de entrada: "+e.getKeyChar());
//		System.out.println("texto completo: "+search.getText());
		
	}

	public void keyReleased(KeyEvent e) {
		// TODO Auto-generated method stub
		
	}

	public void keyTyped(KeyEvent e) {
		displayInfo(e, "texto completo: ");

	}
	
	public void displayInfo(KeyEvent e, String keyEvent) {
		int code;
		
		code = (int)e.getKeyChar();
		if(code != 8){
			searchString = search.getText()+e.getKeyChar();
//			System.out.println("code: "+(int)e.getKeyChar());
			System.out.println("texto completo: "+searchString);
//			System.out.println("char: "+e.getKeyChar());
		}
		else if(code == 8){
			searchString = searchString.substring(0, searchString.length() - 1);
			System.out.println("texto completo: "+searchString);
		}
		simpleTree(PRED_ROW);
	}
	
	private void samingToEvidence(){
		int i;
		String line = "";
		//tempo para 3%: 33 13 54 38 23 9 10m38
		try {
			BufferedReader in = new BufferedReader(new FileReader("samples/asia/asia_sampling"));
	    	String input = "";
	    	String[] inputSplit;
	    	float j = 1;
	    	input = in.readLine();
	    	while (in.ready()) {
	    		if(j%500 == 0){
	    			System.out.println(j/5000+"%");
	    		}
	    		input = in.readLine();
	    		inputSplit = input.split("\t", 8);
	    		if(inputSplit[0].equals("no")){
	    			line += "!VisitToAsia(a"+j+")\n";
	    		}
	    		else if(inputSplit[0].equals("yes")){
	    			line += "VisitToAsia(a"+j+")\n";
	    		}
	    		if(inputSplit[1].equals("no")){
	    			line += "!Smoking(a"+j+")\n";
	    		}
	    		else if(inputSplit[1].equals("yes")){
	    			line += "Smoking(a"+j+")\n";
	    		}
	    		if(inputSplit[2].equals("no")){
	    			line += "!Tuberculosis(a"+j+")\n";
	    		}
	    		else if(inputSplit[2].equals("yes")){
	    			line += "Tuberculosis(a"+j+")\n";
	    		}
	    		if(inputSplit[3].equals("no")){
	    			line += "!LungCancer(a"+j+")\n";
	    		}
	    		else if(inputSplit[3].equals("yes")){
	    			line += "LungCancer(a"+j+")\n";
	    		}
	    		if(inputSplit[4].equals("no")){
	    			line += "!Bronchitis(a"+j+")\n";
	    		}
	    		else if(inputSplit[4].equals("yes")){
	    			line += "Bronchitis(a"+j+")\n";
	    		}
	    		if(inputSplit[5].equals("no")){
	    			line += "!TuberculosisOrCancer(a"+j+")\n";
	    		}
	    		else if(inputSplit[5].equals("yes")){
	    			line += "TuberculosisOrCancer(a"+j+")\n";
	    		}
	    		if(inputSplit[6].equals("no")){
	    			line += "!XRayResult(a"+j+")\n";
	    		}
	    		else if(inputSplit[6].equals("yes")){
	    			line += "XRayResult(a"+j+")\n";
	    		}
	    		if(inputSplit[7].equals("no")){
	    			line += "!Dyspnea(a"+j+")\n";
	    		}
	    		else if(inputSplit[7].equals("yes")){
	    			line += "Dyspnea(a"+j+")\n";
	    		}
	    		line += "\n";
	    		j++;
	    	}
		} catch (IOException ex) {
	    	System.out.println("File Not Found!");
	    }
		
		try {
			BufferedWriter add = new BufferedWriter(new FileWriter("samples/asia/asia-train.db"));
//			BufferedWriter add = new BufferedWriter(new FileWriter(MLNFile));
	    	add.write(line);
	    	add.close();
	    } catch (IOException ex) {
	    	System.out.println("File Not Found!");
	    }
	}


//	private void process(String str) {
//		String substr = "";
//		if (str.substring(0, 1) == "//"){
//			
//		}
//	}
	
	/**
	 * Register the JDBC driver.
	 */
	private void registerJDBCDriver(){
		
		try {
			Class.forName("org.postgresql.Driver");
		} catch (ClassNotFoundException e) {
			e.printStackTrace();
			JOptionPane.showMessageDialog(jpanel, e.getMessage(), 
					Texts.get("operationError"),
					JOptionPane.ERROR_MESSAGE);
			return; 
		}
		 
	}
	
}
