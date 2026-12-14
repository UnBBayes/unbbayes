package unbbayes.learning;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Class which builds a screen where the user should inform the program if the archive
 * is compressed or not.
 * @author Danilo Custodio da Silva
 * @version 1.0
 */
public class CompactFileWindow extends JDialog
{
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
    private ArrayList<Node> variablesVector;
    private JPanel centerPanel;
    private JButton yes;
    private JButton no;
    private CompactInterationController compactController;
    /**
     * Builds a screen. That screen has a label which asks the user if that archive
     * is compressed or not, and two buttons.
     * @param variablesVector - variables inside
     * (<code>java.util.List<code>)
     * @see LearningNode
     * @see Container
     * @see JDialog
     */
    CompactFileWindow(ArrayList<Node> variablesVector){
        super(LearningWindows.owner(), LearningWindows.title(), true);
        Container container = getContentPane();
        this.variablesVector = variablesVector;
        container.add(new JLabel(LearningWindows.text("compactFileQuestion")),BorderLayout.NORTH);
        container.add(getCenterPanel(),BorderLayout.CENTER);
        compactController = new CompactInterationController(this);
        setResizable(false);
        pack();
        setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
        setVisible(true);        
    }

    private JPanel getCenterPanel(){
        centerPanel         = new JPanel(new GridLayout(1,2,5,5));
        yes                 = new JButton(LearningWindows.text("yes"));
        no                  = new JButton(LearningWindows.text("no"));
        centerPanel.add(yes);
        centerPanel.add(no);
        yes.addActionListener(ActionYes);
        no.addActionListener(ActionNo);
        return centerPanel;
    }
    
    ActionListener ActionYes = new ActionListener(){
        public void actionPerformed(ActionEvent ae){            
            compactController.actionYes(variablesVector);
        }
    };

    ActionListener ActionNo = new ActionListener(){
        public void actionPerformed(ActionEvent ae){
        	compactController.actionNo();
        }
    };
}