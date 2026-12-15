 package unbbayes.learning;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/** 
 * Class which controlls a screen where the user should define which variable
 * must contain the mumber of times a particular case repeats within the archive
 * @author Danilo Custodio da Silva
 * @version 1.0
 */

public class CompactChooseWindow extends JDialog{
	
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
    private ArrayList<Node> variablesVector;
    private JPanel centerPanel;
    private JButton ok;
    private JButton cancel;
    private JComboBox variablesCombo;
    private CompactChooseInterationController chooseController;

    /**
     * Builds a screen containing a list where the user should choose the variable containing
     * the number of times a particular case is repeating.
     * @param vetorVariaveis - variable vector
     * do arquivo(<code>java.util.List<code>)
     * @see LearningNode
     * @see Container
     */
    CompactChooseWindow(ArrayList<Node> variablesVector){
        super(LearningWindows.owner(), LearningWindows.title(), true);
        Container container = getContentPane();
        this.variablesVector = variablesVector;
        container.add(getCenterPanel(),BorderLayout.CENTER);
        container.add(new JLabel(LearningWindows.text("compactChooseLabel")),BorderLayout.NORTH);
        chooseController = new CompactChooseInterationController(this);
        setResizable(false);
        pack();
        setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
        setVisible(true);        
    }

    private JPanel getCenterPanel(){
        centerPanel     = new JPanel(new GridLayout(1,3,5,5));
        ok              = new JButton(LearningWindows.text("ok"));
        cancel          = new JButton(LearningWindows.text("cancel"));
        variablesCombo  = new JComboBox();
        variablesCombo.setMaximumRowCount(5);
        LearningNode aux;
        List<String> names = new ArrayList<String>();
        for (int i = 0 ; i < variablesVector.size() ;i++ ){
            aux = (LearningNode)variablesVector.get(i);
            if(aux.getParticipa()){
               variablesCombo.addItem(aux.getName());
               names.add(aux.getName());
            }
        }
        // a column named as a count (tot, count...) comes chosen, not the first column (#1857)
        int count = countColumn(names);
        if (count >= 0) {
            variablesCombo.setSelectedIndex(count);
        }
        ok.addActionListener(ActionOk);
        cancel.addActionListener(ActionCancel);
        centerPanel.add(variablesCombo);
        centerPanel.add(ok);
        centerPanel.add(cancel);
        return centerPanel;
    }

    /**
     * The names a count column usually has, in the order they are preferred, compared ignoring case (#1857):
     * {@code tot} (UnBBayes's own compacted examples, such as contact-lenses3.txt), then English and Portuguese
     * words for a count, a frequency or a weight.
     */
    static final List<String> COUNT_NAMES = Collections.unmodifiableList(Arrays.asList("tot", "total", "count",
            "counts", "frequency", "frequencies", "freq", "weight", "contagem", "frequ\u00eancia", "frequencia",
            "peso"));

    /**
     * The column the window chooses before the user does (#1857): the first of {@code names} that is one of
     * {@link #COUNT_NAMES}, in that list's order and ignoring case and surrounding spaces. It used to be the
     * first column, which in a compacted file is a variable (contact-lenses3.txt: {@code age} rather than
     * {@code tot}).
     *
     * @param names the columns the window lists, in its order
     * @return the index in {@code names} of the count column, or -1 when no column has such a name (the window
     *         then keeps the first)
     */
    static int countColumn(List<String> names) {
        for (String count : COUNT_NAMES) {
            for (int i = 0; i < names.size(); i++) {
                String name = names.get(i);
                if (name != null && name.trim().equalsIgnoreCase(count)) {
                    return i;
                }
            }
        }
        return -1;
    }

    ActionListener ActionOk = new ActionListener(){
        public void actionPerformed(ActionEvent ae){
            chooseController.actionOk(variablesCombo, variablesVector);            
        }
    };

    ActionListener ActionCancel = new ActionListener(){
        public void actionPerformed(ActionEvent ae){
            chooseController.actionCancel();
        }
    };

}

