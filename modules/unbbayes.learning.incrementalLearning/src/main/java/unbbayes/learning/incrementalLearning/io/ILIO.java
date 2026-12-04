/*
 *  UnBBayes
 *  Copyright (C) 2002, 2008 Universidade de Brasilia - http://www.unb.br
 *
 *  This file is part of UnBBayes.
 *
 *  UnBBayes is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  UnBBayes is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with UnBBayes.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package unbbayes.learning.incrementalLearning.io;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFileChooser;

import unbbayes.controller.FileHistoryController;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.io.BaseIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * @author Administrador
 * To change this generated comment go to 
 * Window>Preferences>Java>Code Generation>Code and Comments
 
 * @author Shou Matsumoto : refactories for plugin support
 */
public class ILIO {

   public ILIO() {
      super();

   }

   public ProbabilisticNetwork getNet(File file, BaseIO io) {
      try {
         return (ProbabilisticNetwork)io.load(file);
      } catch (LoadException e) {
         e.printStackTrace();
      } catch (IOException e) {
         e.printStackTrace();
      } catch (Exception e){
      	e.printStackTrace(); 
      }
      return null;
   }

   /**
    * Classes a sufficient-statistics file written by {@link #makeContFile(List, File)} may contain
    * (an {@link ObjectInputFilter} pattern): lists of Object[] holding names, numbers and arrays.
    * Anything else is rejected when reading (#369).
    */
   public static final String SUFFICIENT_STATISTICS_CLASSES = "java.lang.*;java.util.*;unbbayes.**;!*";

   public List getSuficStatistics(File file) {
      FileInputStream fis;
      try {
         fis = new FileInputStream(file);
         ObjectInputStream ois = new ObjectInputStream(fis);
         // the file holds lists of Object[] with names and counts: refuse any other class (#369)
         ois.setObjectInputFilter(ObjectInputFilter.Config.createFilter(SUFFICIENT_STATISTICS_CLASSES));
         return (List) ois.readObject();
      } catch (IOException e1) {
         e1.printStackTrace();
      } catch (ClassNotFoundException e1) {
         e1.printStackTrace();
      } 
      return null;

   }

   public void makeNetFile(File file, BaseIO io, ProbabilisticNetwork pn) {
      try {
         io.save(file, pn);
      } catch (IOException e) {
         e.printStackTrace();
      } catch (Exception e){
      	e.printStackTrace(); 
      }
   }

   /**
    * Saves a network, and says so when it fails, unlike {@link #makeNetFile(File, BaseIO, ProbabilisticNetwork)},
    * which only prints the error (#544).
    *
    * @param file where to save it
    * @param io the writer, e.g. a {@link unbbayes.io.NetIO}
    * @param pn the network
    * @throws IOException if the file cannot be written, or the writer fails
    */
   public void saveNet(File file, BaseIO io, ProbabilisticNetwork pn) throws IOException {
      try {
         io.save(file, pn);
      } catch (IOException e) {
         throw e;
      } catch (Exception e) {
         throw new IOException(file + ": " + e, e);
      }
   }

   public void makeContFile(List ssList, File file) {
      try {
         FileOutputStream fos = new FileOutputStream(file);
         ObjectOutputStream oos = new ObjectOutputStream(fos);
         oos.writeObject((ArrayList) ssList);
         oos.close();
      } catch (IOException ioe) {
         ioe.printStackTrace();
      }
   }
   
   public File getFile() {
       FileHistoryController fileHistoryController = FileHistoryController.getInstance();
       JFileChooser chooser = new JFileChooser(fileHistoryController
               .getCurrentDirectory());
       chooser.setMultiSelectionEnabled(false);
       chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
       // adicionar FileView no FileChooser para desenhar ícones de
       // arquivos
       int option = chooser.showSaveDialog(null);
       if (option == JFileChooser.APPROVE_OPTION) {
           File file = chooser.getSelectedFile();
           if (file != null) {
               return file;
           } 
       }
       return null;
   }
	
   /**
    * Asks for a file to read with an Open dialog.
    *
    * @param types the extensions of the expected type, e.g. {@code net}
    * @param title the dialog's title
    * @return the file, or null if the user cancelled
    */
   public File chooseFile(String[] types, String title) {
       return showChooser(types, title, false);
   }

   /**
    * Asks for a file to write with a Save dialog (#545).
    *
    * @param types the extensions of the expected type, e.g. {@code obj}
    * @param title the dialog's title
    * @return the file, or null if the user cancelled
    */
   public File chooseFileToSave(String[] types, String title) {
       return showChooser(types, title, true);
   }

   private File showChooser(String[] types, String title, boolean save) {
       try {
           JFileChooser chooser = newChooser(types, title, save);
           int option = save ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
           if (option == JFileChooser.APPROVE_OPTION) {
               /* Seta o arquivo escolhido */
               return chooser.getSelectedFile();
           }
       } catch (Exception e) {
           e.printStackTrace();
           return null;
       }
       return null;
   }

   /**
    * Makes the file chooser of {@link #chooseFile} and {@link #chooseFileToSave}: in the last folder used,
    * with the filter of the expected type selected, not "All Files" (#545).
    *
    * @param types the extensions of the expected type
    * @param title the dialog's title
    * @param save true for a Save dialog, false for an Open dialog
    * @return the chooser, not shown yet
    */
   JFileChooser newChooser(String[] types, String title, boolean save) {
       FileHistoryController fileHistoryController = FileHistoryController.getInstance();
       JFileChooser chooser = new JFileChooser(fileHistoryController.getCurrentDirectory());
       chooser.setMultiSelectionEnabled(false);
       SimpleFileFilter filter = new SimpleFileFilter(types, this.generateDescriptionFromTypes(title, types));
       chooser.addChoosableFileFilter(filter);
       chooser.setFileFilter(filter);
       chooser.setDialogTitle(title);
       chooser.setDialogType(save ? JFileChooser.SAVE_DIALOG : JFileChooser.OPEN_DIALOG);
       return chooser;
   }

   /**
    * It just creates a string describing a file type.
    * @param types
    * @return
    */
	private String generateDescriptionFromTypes(String title, String[] types) {
		String ret = title + " - ";
		for (int i = 0; i < types.length; i++) {
			ret += types[i];
			if (i + 1 < types.length) {
				ret += ", ";
			}
		}
		return ret;
	}

}
