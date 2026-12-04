package unbbayes.learning.Gibbs.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;

import javax.swing.JFileChooser;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.prs.Node;

/**
 * @author Administrador
 *
 * To change this generated comment go to 
 * Window>Preferences>Java>Code Generation>Code and Comments
 */
public class IOGibbs {
	
	private byte data[][];
	private  ArrayList<Node> variables;
	private PrintStream ps;
	private File file;
	
	public IOGibbs(byte data[][],  ArrayList<Node> variables){
		this.data = data;
		this.variables = variables;
		try{
			file = getFile();
			ps = new PrintStream(new FileOutputStream(file));
		}catch(Exception e){
			e.printStackTrace();
		}
			
	}	
	
	
	public void makeFile(){
			makeFirstLine();
			Node node;
			byte index;
			for(int i = 0 ; i < data.length; i++){
				for(int j = 0 ; j < variables.size(); j++){
					node = variables.get(j);
					ps.print(node.getStateAt(data[i][j]));
				if(j != variables.size()-1){
					ps.print('\t');   	    	 	
				}else{
					ps.println();
				}   				   				   				
				}
			}  	   	   	
	}
   
	private void makeFirstLine(){
		 Node node;
		 for(int i = 0 ; i < variables.size();i++){
			node = variables.get(i);
			ps.print(node.getName());
			if(i != variables.size()-1){
				ps.print('\t');   	    	 	
			}else{
				ps.println();
			}
		 }  	 
	}
	
	private File getFile(){	
		String[] nets = new String[] { "net", "xml" };
		FileHistoryController fileHistoryController = FileHistoryController.getInstance();;
		JFileChooser chooser = new JFileChooser(fileHistoryController.getCurrentDirectory());
		chooser.setMultiSelectionEnabled(false);
		chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		// adicionar FileView no FileChooser para desenhar �cones de
		// arquivos		
		chooser.addChoosableFileFilter(
			new SimpleFileFilter(
				nets,
				"txt"));
		int option = chooser.showSaveDialog(null);
		if (option == JFileChooser.APPROVE_OPTION) {
			File file = chooser.getSelectedFile();
			if (file != null) {
				return file;				
			}
		}
		return null;		 
		}

}
