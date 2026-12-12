package unbbayes.learning;

import java.awt.Container;
import java.awt.Frame;
import java.util.ArrayList;

import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;



public class LogAprendizagem extends JDialog{

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
    private JTextArea caixaLog;
    private JScrollPane painel;


    public LogAprendizagem(java.util.List variaveis) {
        super(new Frame(),"Log",true);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        Container container = getContentPane();
        caixaLog = new JTextArea();
        int tamanho = variaveis.size();
        caixaLog.setText("Lista com os pais de cada variável\n\n");
        for(int i = 0 ; i < tamanho; i++){
                LearningNode variavel = (LearningNode)variaveis.get(i);
                caixaLog.append("Variável : "+variavel.getName()+"\n");
                ArrayList<Node> pais = variavel.getPais();
                for(int j = 0 ; j < pais.size(); j++){
                    LearningNode variavel2 = (LearningNode)pais.get(j);
                    int k = j+1;
                    caixaLog.append("\tPai "+k+" : "+variavel2.getName()+"\n");
                }
                if(pais.size() == 0 ){
                    caixaLog.append("\tNão possui pais\n");
                }
        }
        painel = new JScrollPane(caixaLog);
        container.add(painel);
        setResizable(true);
        setBounds(100,100,500,500);
        setVisible(true);
    }
}