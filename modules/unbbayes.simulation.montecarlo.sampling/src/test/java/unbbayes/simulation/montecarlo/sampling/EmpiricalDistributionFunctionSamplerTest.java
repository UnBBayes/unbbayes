package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.*;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.CSVMultiEvidenceIO;
import unbbayes.simulation.montecarlo.io.NumberMonteCarloIO;

public class EmpiricalDistributionFunctionSamplerTest {

	/** Folder for the files the tests write, so that a test run leaves the source tree clean (#160). */
	private static final File OUTPUT_DIR = new File("target", "sampler-test-output");

	@BeforeClass
	public static void createOutputDir() {
		OUTPUT_DIR.mkdirs();
		assertTrue(OUTPUT_DIR.getAbsolutePath(), OUTPUT_DIR.isDirectory());
	}

	public EmpiricalDistributionFunctionSamplerTest() {}

	@Test
	public final void testSamplerA() throws Exception {
		
		for (int iteration = 0; iteration < 1; iteration++) {
			// files to read
			URL dataURL = getClass().getResource("./empiricalDistTestAFalse.txt");
			assertNotNull(dataURL);
			
			String outFileName = "samples_3a_VarKernel_GausSmooth_" + System.currentTimeMillis() + ".txt";
			File outFile = new File(OUTPUT_DIR, outFileName);
			outFile.delete();
			
			// create a stub network
			ProbabilisticNetworkInputFileWrapper wrapper = new ProbabilisticNetworkInputFileWrapper(dataURL.toString());
			
			// the sampler to test
			EmpiricalDistributionFunctionSampler sampler = new EmpiricalDistributionFunctionSampler();
			
			// do all sampling
			sampler.start(wrapper, Integer.MAX_VALUE);
			assertEquals(3245, sampler.getSampledNumbersMatrix().length);
			assertEquals(36, sampler.getSampledNumbersMatrix()[0].length);
			
			
			// store all generated samples
			NumberMonteCarloIO io = new NumberMonteCarloIO(sampler);
			io.setFile(outFile);
			io.makeFile(true);
			assertTrue(outFile.exists());
			
			// columns to be considered immutable
			File evidenceFile = new File(getClass().getResource("evidence3NoNAFalse.txt").toURI());
			assertTrue(evidenceFile.exists());
			assertTrue(evidenceFile.isFile());
			
			// generate csv file
			File appendedOutput = new File(OUTPUT_DIR, outFileName.replace(".txt", ".csv"));
			appendedOutput.delete();
			CSVMultiEvidenceIO.mergeEvidenceDataByColumn(evidenceFile, outFile, appendedOutput, ',');
			outFile.delete();
			
			
			// files to read
			dataURL = getClass().getResource("./empiricalDistTestATrue.txt");
			assertNotNull(dataURL);
			
			outFileName = "samples_VarKernel_GausSmooth_True" + System.currentTimeMillis() + ".txt";
			outFile = new File(OUTPUT_DIR, outFileName);
			outFile.delete();
			
			// create a stub network
			wrapper = new ProbabilisticNetworkInputFileWrapper(dataURL.toString());
			
			// the sampler to test
			sampler = new EmpiricalDistributionFunctionSampler();
			
			// do all sampling
			sampler.start(wrapper, Integer.MAX_VALUE);
			assertEquals(337, sampler.getSampledNumbersMatrix().length);
			assertEquals(36, sampler.getSampledNumbersMatrix()[0].length);
			
			// store all generated samples
			io = new NumberMonteCarloIO(sampler);
			io.setFile(outFile);
			io.makeFile(true);
			assertTrue(outFile.exists());
			
			// columns to be considered immutable
			evidenceFile = new File(getClass().getResource("evidence3NoNATrue.txt").toURI());
			assertTrue(evidenceFile.exists());
			assertTrue(evidenceFile.isFile());
			
			// generate csv file
			File appendedOutput2 = new File(OUTPUT_DIR, "true.csv");
			appendedOutput2.delete();
			CSVMultiEvidenceIO.mergeEvidenceDataByColumn(evidenceFile, outFile, appendedOutput2, ',');
			outFile.delete();
			
			
			appendFiles(appendedOutput, appendedOutput2, 1);
			
			appendedOutput2.delete();
			
			Thread.sleep(10);
		}
		
	
	}
	
	@Test
	public final void testSamplerB() throws Exception {
		
		for (int iteration = 0; iteration < 9; iteration++) {
			// files to read
			URL dataURL = getClass().getResource("./empiricalDistTestBFalse.txt");
			assertNotNull(dataURL);
			
			String outFileName = "samples_3b_VarKernel_GausSmooth_" + System.currentTimeMillis() + ".txt";
			File outFile = new File(OUTPUT_DIR, outFileName);
			outFile.delete();
			
			// create a stub network
			ProbabilisticNetworkInputFileWrapper wrapper = new ProbabilisticNetworkInputFileWrapper(dataURL.toString());
			
			// the sampler to test
			EmpiricalDistributionFunctionSampler sampler = new EmpiricalDistributionFunctionSampler();
			
			// do all sampling
			sampler.start(wrapper, Integer.MAX_VALUE);
			assertEquals(3245, sampler.getSampledNumbersMatrix().length);
			assertEquals(37, sampler.getSampledNumbersMatrix()[0].length);
			
			
			// store all generated samples
			NumberMonteCarloIO io = new NumberMonteCarloIO(sampler);
			io.setFile(outFile);
			io.makeFile(true);
			assertTrue(outFile.exists());
			
			// columns to be considered immutable
			File evidenceFile = new File(getClass().getResource("evidence3NoNAFalse.txt").toURI());
			assertTrue(evidenceFile.exists());
			assertTrue(evidenceFile.isFile());
			
			// generate csv file
			File appendedOutput = new File(OUTPUT_DIR, outFileName.replace(".txt", ".csv"));
			appendedOutput.delete();
			CSVMultiEvidenceIO.mergeEvidenceDataByColumn(evidenceFile, outFile, appendedOutput, ',');
			outFile.delete();
			
			
			// files to read
			dataURL = getClass().getResource("./empiricalDistTestBTrue.txt");
			assertNotNull(dataURL);
			
			outFileName = "samples_VarKernel_GausSmooth_True" + System.currentTimeMillis() + ".txt";
			outFile = new File(OUTPUT_DIR, outFileName);
			outFile.delete();
			
			// create a stub network
			wrapper = new ProbabilisticNetworkInputFileWrapper(dataURL.toString());
			
			// the sampler to test
			sampler = new EmpiricalDistributionFunctionSampler();
			
			// do all sampling
			sampler.start(wrapper, Integer.MAX_VALUE);
			assertEquals(337, sampler.getSampledNumbersMatrix().length);
			assertEquals(37, sampler.getSampledNumbersMatrix()[0].length);
			
			// store all generated samples
			io = new NumberMonteCarloIO(sampler);
			io.setFile(outFile);
			io.makeFile(true);
			assertTrue(outFile.exists());
			
			// columns to be considered immutable
			evidenceFile = new File(getClass().getResource("evidence3NoNATrue.txt").toURI());
			assertTrue(evidenceFile.exists());
			assertTrue(evidenceFile.isFile());
			
			// generate csv file
			File appendedOutput2 = new File(OUTPUT_DIR, "true.csv");
			appendedOutput2.delete();
			CSVMultiEvidenceIO.mergeEvidenceDataByColumn(evidenceFile, outFile, appendedOutput2, ',');
			outFile.delete();
			
			
			appendFiles(appendedOutput, appendedOutput2, 1);
			
			appendedOutput2.delete();
			
			Thread.sleep(10);
		}
		
		
	}
	
	/**
	 * Appends file "tmpFile" to the end of "permFile"
	 * 
	 * @param permFile
	 * @param tmpFile
	 * @param skipLine : this number of lines will be skipped from tmpFile
	 * @throws IOException
	 */
    public static void appendFiles(File permFile, File tmpFile, int skipLine) throws IOException {
    	if (skipLine < 0) {
    		skipLine = 0;
    	}
    	// create a writer for permFile
    	BufferedWriter out = new BufferedWriter(new FileWriter(permFile, true));
    	// create a reader for tmpFile
    	BufferedReader in = new BufferedReader(new FileReader(tmpFile));
    	String str;
//    	out.newLine();
    	while ((str = in.readLine()) != null) {
    		if (skipLine > 0) {
    			skipLine--;
    			continue;
    		}
    		out.write(str);
    		out.newLine();
    	}
    	in.close();
    	out.close();
    }

}
