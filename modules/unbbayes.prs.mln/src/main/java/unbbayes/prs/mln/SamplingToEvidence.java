package unbbayes.prs.mln;

import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class SamplingToEvidence {
	int i;
	String line = "";
	
	public void samplingToEvidence() {
		try {
//			BufferedReader in = new BufferedReader(new FileReader("samples/asia/asia_sampling"));
			String fileContents = readEntireFile("samples/asia/asia_sampling");
			String[] lines = fileContents.split("\n");
			float j = 1;
			//3%: 8m23 36 35 37 39 38 41 42 43 45 45 15m04 19m10 23h47 35h20,
//			7% -  48h32
			//6.4% -> 2.15GB, 7% -> 2.18
			for (String l : lines) {
				String[] inputSplit = l.split("\t", 8);
				if(j%500 == 0){
					System.out.println(j/5000+"%");
				}
				if(inputSplit[0].equals("no")){
					line += "!VisitToAsia(A"+(int)j+")\n";
				}
				else{
					line += "VisitToAsia(A"+(int)j+")\n";
				}
				if(inputSplit[1].equals("yes")){
					line += "Smoking(A"+(int)j+")\n";
				}
				else{
					line += "!Smoking(A"+(int)j+")\n";
				}
				if(inputSplit[2].equals("yes")){
					line += "Tuberculosis(A"+(int)j+")\n";
				}
				else{
					line += "!Tuberculosis(A"+(int)j+")\n";
				}
				if(inputSplit[3].equals("no")){
					line += "!LungCancer(A"+(int)j+")\n";
				}
				else{
					line += "LungCancer(A"+(int)j+")\n";
				}
				if(inputSplit[4].equals("no")){
					line += "!Bronchitis(A"+(int)j+")\n";
				}
				else{
					line += "Bronchitis(A"+(int)j+")\n";
				}
				if(inputSplit[5].equals("no")){
					line += "!TuberculosisOrCancer(A"+(int)j+")\n";
				}
				else{
					line += "TuberculosisOrCancer(A"+(int)j+")\n";
				}
				if(inputSplit[6].equals("yes")){
					line += "XRayResult(A"+(int)j+")\n";
				}
				else{
					line += "!XRayResult(A"+(int)j+")\n";
				}
				if(inputSplit[7].equals("no")){
					line += "!Dyspnea(A"+(int)j+")\n";
				}
				else{
					line += "Dyspnea(A"+(int)j+")\n";
				}
				line += "\n";
				if(j%500 == 0){
					try {
						FileWriter fstream = new FileWriter("samples/asia/asia-train.db",true);
			            BufferedWriter add = new BufferedWriter(fstream);
						add.write(line);
						add.close();
					} catch (IOException e) {
						System.out.println("File Not Found!");
					}
					line = "";
				}
				j++;
			}
		} catch (IOException ex) {
	    	System.out.println("File Not Found!");
	    }
	}
	
	private static String  readEntireFile(String  filename) throws IOException  {
        FileReader  in = new FileReader (filename);
        StringBuilder contents = new StringBuilder();
        char[] buffer = new char[4096];
        int read = 0;
        do {
            contents.append(buffer, 0, read);
            read = in.read(buffer);
        } while (read >= 0);
        return contents.toString();
    }
}
