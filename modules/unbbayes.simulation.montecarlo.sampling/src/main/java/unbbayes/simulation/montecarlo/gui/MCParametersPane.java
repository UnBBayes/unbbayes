package unbbayes.simulation.montecarlo.gui;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ActionListener;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/**
 * 
 * Class which constructs a GUI for user interaction, related to sample generation of Monte Carlo methods.
 * <p>
 * A small modal dialog owned by the UnBBayes window (#552). It was a {@code JFrame} without owner, which could
 * hide behind the main window and had its own taskbar entry. It no longer shows itself in its constructor:
 * {@link unbbayes.simulation.montecarlo.controller.MCMainController} adds its listener first, then shows it,
 * and closes it once the samples are saved.
 * 
 * @author Danilo Custódio (danilocustodio@gmail.com)
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 */
public class MCParametersPane extends JDialog {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
	/** Load resource file from this package */
  	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.simulation.montecarlo.resources.MCResources.class.getName());
	
	private JPanel mainPane; 
	private JPanel sampleSizePane;
	private JLabel sampleSizeLbl;
	private JTextField sampleSizeTxt;
	private JButton okBtn;
	
	/** A dialog with no owner; prefer {@link #MCParametersPane(Window)}. */
	public MCParametersPane(){
		this(null);
	}
	
	/**
	 * Builds the dialog, centred on its owner, without showing it.
	 *
	 * @param owner the UnBBayes window the dialog belongs to; may be {@code null}
	 */
	public MCParametersPane(Window owner){
		super(owner, resource.getString("mcTitle"), ModalityType.APPLICATION_MODAL);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		Container c = getContentPane();		
		c.add(createPane());		
		getRootPane().setDefaultButton(okBtn); // Enter in the field starts the sampling
		pack();
		setResizable(false);
		setLocationRelativeTo(owner);
	}
	
	private JPanel createPane(){
		mainPane = new JPanel(new BorderLayout());
		mainPane.add(getSampleSizePane());
		return mainPane;		
	}
	
	private JPanel getSampleSizePane(){
		sampleSizePane = new JPanel(new GridLayout(1,3,5,5));
		sampleSizeLbl = new JLabel(resource.getString("sampleSizeLbl"));
		sampleSizeTxt = new JTextField(8);		
		okBtn = new JButton(resource.getString("ok"));
		sampleSizePane.add(sampleSizeLbl);
		sampleSizePane.add(sampleSizeTxt);
		sampleSizePane.add(okBtn);
		return sampleSizePane;
	}	
	
	public String getSampleSize(){
		return sampleSizeTxt.getText();		
	}
	
	/**
	 * @param size the text of the sample size field (for tests and callers that know the size)
	 */
	public void setSampleSize(String size){
		sampleSizeTxt.setText(size);
	}
	
	/** @return the label in front of the sample size field */
	public String getSampleSizeLabel(){
		return sampleSizeLbl.getText();
	}
	
	public void addOKListener(ActionListener al){
		okBtn.addActionListener(al);		
	}	
	
}
