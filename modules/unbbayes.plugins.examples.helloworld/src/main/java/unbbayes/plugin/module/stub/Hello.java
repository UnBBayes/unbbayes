package unbbayes.plugin.module.stub;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * @author estevaoaguiar
 * 
 */

public class Hello extends JPanel{
	
	private static final long serialVersionUID = 1L;
	
	private JPanel panel = new JPanel();
	
	public Hello() {
		super();
		initialize();
	}
	
	private void initialize() {
		panels();
		labels();
	}
	
	private void panels() {
		this.setLayout(new BorderLayout());
		panel.setLayout(new BorderLayout());
		
		this.add(panel, BorderLayout.NORTH);
	}
	
	private void labels() {
		
		panel.add(new JLabel("Hello World!!!"));
	}

}
