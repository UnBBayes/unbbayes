package unbbayes.gui.mebn.extension.kb.triplestore;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBaseBuilder;
import unbbayes.triplestore.SAILTriplestoreParameters;
import unbbayes.triplestore.Triplestore;
import unbbayes.triplestore.exception.TriplestoreException;
import unbbayes.util.Parameters;
import unbbayes.util.ResourceController;

public class TriplestoreOptionPanelBuilder extends JScrollPane implements 
                                                          IKBOptionPanelBuilder,
                                                          DatabaseStatusObserver{

	private TriplestoreKnowledgeBase kb;
	
	private JLabel status;
	
  	private ResourceBundle resource; 
  	
	public TriplestoreOptionPanelBuilder(){
		
		super(); 
		
		resource = ResourceController.newInstance().getBundle(
	  			unbbayes.gui.mebn.extension.kb.triplestore.resources.Resources.class.getName(),
				Locale.getDefault(),
				this.getClass().getClassLoader());
	  	
		this.setName("Triplestore");
		this.showSettings();
		
	}
	
	@Override
	public JComponent getPanel() {
		return this;
	}

	@Override
	public void commitChanges() {
		// TODO Auto-generated method stub
	}

	@Override
	public void discardChanges() {
		// TODO Auto-generated method stub
	}

	@Override
	public void setKB(KnowledgeBase kb) {
		if (this.kb == kb) {
			// no change. Do nothing
			return;
		}else{
			if(this.kb != null){
				this.kb.getTriplestoreController().detach(this);
			}
			this.kb = (TriplestoreKnowledgeBase)kb;
			this.kb.getTriplestoreController().atach(this);
		}
	}

	@Override
	public KnowledgeBase getKB() {
		return kb;
	}
	
	/**
	 * Fills this panel once. A change of theme doesn't, or it would clear the address that the user has typed. It has no title,
	 * because the options that show it name the knowledge base above it (#2217).
	 */
	private void showSettings() {
		
		final JTextField databaseURLTextField = field("DatabaseURL");
		final JTextField repositoryNameTextField = field("RepositoryName");
		
		JButton btnConnect = new JButton(resource.getString("Connect"));
		btnConnect.setName("Connect");
		status = new JLabel();
		status.setName("Status");
		setStatusOff();
		
		JPanel newView = new JPanel(new GridBagLayout());
		newView.setOpaque(false);
		addRow(newView, 0, label("DatabaseURL", databaseURLTextField), databaseURLTextField);
		addRow(newView, 1, label("RepositoryName", repositoryNameTextField), repositoryNameTextField);
		addRow(newView, 2, btnConnect, status);
		
		btnConnect.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) {
            	
            	Parameters params = new SAILTriplestoreParameters();
            	
        		params.setParameterValue(Triplestore.PARAM_URL, databaseURLTextField.getText());
        		params.setParameterValue(Triplestore.PARAM_REPOSITORY, repositoryNameTextField.getText());
        		
        		try {
					kb.getTriplestoreController().startConnection(params);
					kb.getTriplestoreController().iterateNamespaces();
					
					setStatusOn();
					
					JOptionPane.showMessageDialog(null, 
							resource.getString("ConnectionSuccessfull"),
							resource.getString("Message"), 
							JOptionPane.INFORMATION_MESSAGE);
					
				} catch (TriplestoreException e2) {
					
					setStatusOff();
					
					JOptionPane.showMessageDialog(null, 
							connectionError(e2),
							resource.getString("Error"), 
							JOptionPane.ERROR_MESSAGE);
					e2.printStackTrace();
					
				} catch (Exception e1) {
					
					setStatusOff();
					JOptionPane.showMessageDialog(null, 
							connectionError(e1),
							resource.getString("Error"), 
							JOptionPane.ERROR_MESSAGE);
					e1.printStackTrace();
					
				}
            }
        });
		
		JPanel top = new JPanel(new BorderLayout()); // in a tall window the settings stay together at the top
		top.setOpaque(false);
		top.add(newView, BorderLayout.NORTH);
		this.setViewportView(top);
		this.setBorder(BorderFactory.createEmptyBorder());
		this.setOpaque(false);
		this.getViewport().setOpaque(false);
	}

	/** @return what to do, and in a second line what the system says, if it says anything */
	String connectionError(Exception e) {
		String details = e.getMessage() == null ? "" : e.getMessage().trim();
		return resource.getString("ConnectionError")
				+ (details.isEmpty() ? "" : "\n" + MessageFormat.format(resource.getString("ConnectionErrorDetails"), details));
	}

	private static JTextField field(String name) {
		JTextField field = new JTextField(20);
		field.setName(name);
		return field;
	}

	private JLabel label(String key, JTextField field) {
		JLabel label = new JLabel(resource.getString(key));
		label.setLabelFor(field);
		return label;
	}

	private static void addRow(JPanel panel, int row, JComponent left, JComponent right) {
		GridBagConstraints place = new GridBagConstraints();
		place.gridy = row;
		place.anchor = GridBagConstraints.LINE_START;
		place.insets = new Insets(4, 4, 4, 8);
		panel.add(left, place);
		place.fill = GridBagConstraints.HORIZONTAL;
		place.weightx = 1;
		panel.add(right, place);
	}

	/** The state is in words, and not only in a colour. */
	private void setStatusOff() {
		status.setText(resource.getString("TriplestoreNotConnected"));
	}
	
	private void setStatusOn() {
		status.setText(resource.getString("TriplestoreConnected"));
	}

	@Override
	public void update(boolean state) {
		if(state){
			setStatusOn(); 
		}else{
			setStatusOff();
		}
	}
	
	public static void main(String[] args){
    	Parameters params = new SAILTriplestoreParameters();
    
    	TriplestoreKnowledgeBaseBuilder builder = new TriplestoreKnowledgeBaseBuilder(); 
    	
    	TriplestoreKnowledgeBase kb = null;
		try {
			kb = (TriplestoreKnowledgeBase)builder.buildKB();
		} catch (InstantiationException e) {
			e.printStackTrace();
		} 
    	
		params.setParameterValue(Triplestore.PARAM_URL, "http://localhost:7200/");
		params.setParameterValue(Triplestore.PARAM_REPOSITORY, "Base_15");
		
		try {
			kb.getTriplestoreController().startConnection(params);
			kb.getTriplestoreController().iterateNamespaces();
			
//			setStatusOn();
			
			
			System.out.println("Connection Successfull!");
			
		} catch (TriplestoreException e2) {
			
//			setStatusOff();
			
			System.out.println("Connection Error!");
			e2.printStackTrace();
			
		} catch (Exception e1) {
			
//			setStatusOff();
			System.out.println("Connection Error!");
			e1.printStackTrace();
			
		}
	}
	
}
