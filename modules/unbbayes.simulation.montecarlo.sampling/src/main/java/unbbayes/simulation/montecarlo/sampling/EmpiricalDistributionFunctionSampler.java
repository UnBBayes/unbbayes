package unbbayes.simulation.montecarlo.sampling;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.math3.random.EmpiricalDistribution;
import org.apache.log4j.Logger;

import unbbayes.io.CSVMultiEvidenceIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

/**
 * This class simply generates data (samples)
 * which are similar to another input data,
 * based on Empirical Distribution Function.
 * @author Shou Matsumoto
 */
public class EmpiricalDistributionFunctionSampler implements IMonteCarloSampling, IRealSampler {
	
	
	private CSVFormat csvFormat = CSVMultiEvidenceIO.DEFAULT_EVIDENCE_FILE_FORMAT;
	
	
	private String inputFilePropertyName = ProbabilisticNetworkInputFileWrapper.INPUT_FILE_PROPERTY_NAME;
	
	private File inputFile = null;

	private List<ILongTaskProgressObserver> observers = new ArrayList<ILongTaskProgressObserver>();

	private Logger logger = Logger.getLogger(getClass());
	

	private float[][] sampledNumbersMatrix;
	
	private List<String> attributeNames = new ArrayList<String>();


	private int defaultBinCount = 3000;
	
	
	
	/**
	 * Default constructor kept public to support plug-ins
	 */
	public EmpiricalDistributionFunctionSampler() {}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#registerObserver(unbbayes.util.longtask.ILongTaskProgressObserver)
	 */
	public void registerObserver(ILongTaskProgressObserver observer) {
		getObservers().add(observer);
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#removeObserver(unbbayes.util.longtask.ILongTaskProgressObserver)
	 */
	public void removeObserver(ILongTaskProgressObserver observer) {
		getObservers().remove(observer);
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#notityObservers(unbbayes.util.longtask.LongTaskProgressChangedEvent)
	 */
	public void notityObservers(LongTaskProgressChangedEvent event) {
		for(ILongTaskProgressObserver observer: getObservers()){
			observer.update(event); 
		}
	}


	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#getMaxProgress()
	 */
	@Deprecated
	public int getMaxProgress() {
		throw new UnsupportedOperationException("Should use observables instead of this deprecated method.");
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#getCurrentProgress()
	 */
	@Deprecated
	public int getCurrentProgress() {
		throw new UnsupportedOperationException("Should use observables instead of this deprecated method.");
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#getPercentageDone()
	 */
	@Deprecated
	public int getPercentageDone() {
		throw new UnsupportedOperationException("Should use observables instead of this deprecated method.");
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.longtask.ILongTaskProgressObservable#getCurrentProgressStatus()
	 */
	@Deprecated
	public String getCurrentProgressStatus() {
		throw new UnsupportedOperationException("Should use observables instead of this deprecated method.");
	}
	

	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getSampledStatesMatrix()
	 */
	public byte[][] getSampledStatesMatrix() {
		throw new UnsupportedOperationException();
//		return sampledStatesMatrix;
	}

	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getSampledStatesCompactMatrix()
	 */
	@Deprecated
	public byte[][] getSampledStatesCompactMatrix() {
		throw new UnsupportedOperationException("This is an unused deprecated operation not supported in this version anymore.");
	}


	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getStatesSetTimesSampled()
	 */
	@Deprecated
	public int[] getStatesSetTimesSampled() {
		throw new UnsupportedOperationException("This is an unused deprecated operation not supported in this version anymore.");
	}


	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getSampledStatesMap()
	 */
	@Deprecated
	public Map<Integer, Integer> getSampledStatesMap() {
		throw new UnsupportedOperationException("This is an unused deprecated operation not supported in this version anymore.");
	}

	/** 
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getSamplingNodeOrderQueue()
	 * @deprecated use {@link #getAttributeNames()} instead
	 */
	public List<Node> getSamplingNodeOrderQueue() {
		List<Node> ret = new ArrayList<Node>();
		if (attributeNames == null) {
			return ret;
		}
		for (String attribName : attributeNames) {
			Node node = new Node() {
				public int getType() {
					return Integer.MIN_VALUE;
				}
			};
			node.setName(attribName);
			node.appendState("STUB");
		}
		return ret;
	}

	/**
	 * Delegates to {@link #start(ProbabilisticNetwork, int, long)}
	 */
	public void start(ProbabilisticNetwork pn, int nTrials) {
		this.start(pn, nTrials, Long.MAX_VALUE);
	}
	
	/**
	 * Extracts a data file (similar to learning data txt format)
	 * and generates samples that are similar to it.
	 * 
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#start(unbbayes.prs.bn.ProbabilisticNetwork, int)
	 * @see #getDefaultBinCount()
	 * @see #getInputFile()
	 * @see #getCsvFormat()
	 */
	public void start(ProbabilisticNetwork pn, int nTrials, long elapsedTimeMillis) {
		
		// retrieve input file
		File inputFile = getInputFile();
		
		// if not retrieved, extract from network
		if (inputFile == null) {
			try {

				URI inputURI = null;
				
				// attempt to extract from wrapper
				if (pn instanceof ProbabilisticNetworkInputFileWrapper) {
					inputURI = ((ProbabilisticNetworkInputFileWrapper) pn).getURI();
				}
				
				// attempt to extract from network property if not ready yet
				if (inputURI == null) {
					Object property = pn.getProperty(inputFilePropertyName);
					if (property != null) {
						try {
							inputURI = new URI(property.toString());
						} catch (URISyntaxException e) {
							getLogger().warn("Invalid input file specification found in propety " + inputFilePropertyName + ": " + property);
						}
					}
				}
				
				// attempt to extract from ID if not ready
				if (inputURI == null) {
					inputURI = URI.create(pn.getId());
				}
				
				// create the file instance
				inputFile = new File(inputURI);
				
			} catch (Exception e) {
				throw new IllegalArgumentException("Failed to retrieve data file from network " 
							+ pn 
							+ ". Expected either " + ProbabilisticNetworkInputFileWrapper.class.getName()
							+ ", ProbabilisticNetwork#getProperty(" + getInputFilePropertyName() + "), "
							+ ", or network id/name to be the URI.", e);
			}
			
		}
		
		// read data;
		CSVParser csvParser;
		List<CSVRecord> eagerLoadedRecords;
		try {
			csvParser = new CSVParser(new BufferedReader(new FileReader(inputFile)), getCsvFormat());
			eagerLoadedRecords = csvParser.getRecords();
			csvParser.close();
		} catch (IOException e) {
			throw new IllegalArgumentException(e);
		}
		
		// consider only the records loaded, below specified number of trials
		int numRowsToConsider = Math.min(nTrials, eagerLoadedRecords.size());
		
		
		// init main lists
		// empiricalDistList and attributeNames are synchronized by indexs
		List<EmpiricalDistribution> empiricalDistList = new ArrayList<EmpiricalDistribution>();
		if (attributeNames == null) {
			attributeNames = new ArrayList<String>();
		}
		
		
		// sort header by index
		List<Entry<String, Integer>> sortedHeader = new ArrayList<Map.Entry<String,Integer>>(csvParser.getHeaderMap().entrySet());
		Collections.sort(sortedHeader, new Comparator<Entry<String, Integer>>() {
			public int compare(Entry<String, Integer> o1, Entry<String, Integer> o2) {
				return o1.getValue() - o2.getValue();
			}
		});
		
		for (Entry<String, Integer> headerEntry : sortedHeader) {
			// foreach column, generate empirical distribution function;
			
			// load data of current column
			double data[] = new double[numRowsToConsider];
			Arrays.fill(data, Double.NaN);
			for (int row = 0; row < numRowsToConsider; row++) {
				try {
					data[row] = Double.parseDouble(eagerLoadedRecords.get(row).get(headerEntry.getValue().intValue()));
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("Failed to parse row " + row  + " to number.", e);
				}
			}
			
			// populate empirical distribution functions
			EmpiricalDistribution dist = new CachedBoundsEmpiricalDistribution(defaultBinCount);
			dist.load(data);
			empiricalDistList.add(dist);
			
			// also populate attributeNames;
			attributeNames.add(headerEntry.getKey());
		}
		
		// prepare sample matrix
		sampledNumbersMatrix = new float[numRowsToConsider][csvParser.getHeaderMap().size()];
		
		// sample from empirical distribution function;
		for (int row = 0; row < sampledNumbersMatrix.length; row++) {
			for (int column = 0; column < sampledNumbersMatrix[row].length; column++) {
				sampledNumbersMatrix[row][column] = (float) empiricalDistList.get(column).getNextValue();
			}
		}
		
	}


	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getLinearCoord(int[])
	 */
	@Deprecated
	public int getLinearCoord(int[] multidimensionalCoord) {
		throw new UnsupportedOperationException("This is an unused deprecated operation not supported in this version anymore.");
	}

	/* (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling#getMultidimensionalCoord(int)
	 */
	@Deprecated
	public byte[] getMultidimensionalCoord(int linearCoord) {
		throw new UnsupportedOperationException("This is an unused deprecated operation not supported in this version anymore.");
	}


	/**
	 * @return the observers
	 * of {@link #registerObserver(ILongTaskProgressObserver)}
	 * @see #removeObserver(ILongTaskProgressObserver)
	 * @see #notityObservers(LongTaskProgressChangedEvent)
	 */
	public List<ILongTaskProgressObserver> getObservers() {
		return observers;
	}

	/**
	 * @param observers 
	 * the observers
	 * of {@link #registerObserver(ILongTaskProgressObserver)}
	 * @see #removeObserver(ILongTaskProgressObserver)
	 * @see #notityObservers(LongTaskProgressChangedEvent)
	 */
	public void setObservers(List<ILongTaskProgressObserver> observers) {
		this.observers = observers;
	}

	/**
	 * @return the logger
	 */
	public Logger getLogger() {
		return logger;
	}

	/**
	 * @param logger the logger to set
	 */
	public void setLogger(Logger logger) {
		this.logger = logger;
	}

	/**
	 * @return file to be read in {@link #start(ProbabilisticNetwork, int)}.
	 * If null, then file will be extracted from {@link ProbabilisticNetwork#getProperty(String)}
	 * with key {@link #getInputFilePropertyName()}
	 */
	public File getInputFile() {
		return inputFile;
	}

	/**
	 * @param inputFile : 
	 * file to be read in {@link #start(ProbabilisticNetwork, int)}.
	 * If null, then file will be extracted from {@link ProbabilisticNetwork#getProperty(String)}
	 * with key {@link #getInputFilePropertyName()}
	 */
	public void setInputFile(File inputFile) {
		this.inputFile = inputFile;
	}

	/**
	 * @return if {@link #getInputFile()} is null,
	 * then file to be read in {@link #start(ProbabilisticNetwork, int)}
	 * will be extracted from {@link ProbabilisticNetwork#getProperty(String)}
	 * with key {@link #getInputFilePropertyName()}
	 */
	public String getInputFilePropertyName() {
		return inputFilePropertyName;
	}

	/**
	 * @param inputFilePropertyName :
	 *  if {@link #getInputFile()} is null,
	 * then file to be read in {@link #start(ProbabilisticNetwork, int)}
	 * will be extracted from {@link ProbabilisticNetwork#getProperty(String)}
	 * with key {@link #getInputFilePropertyName()}
	 */
	public void setInputFilePropertyName(String inputFilePropertyName) {
		this.inputFilePropertyName = inputFilePropertyName;
	}

	/**
	 * @return name of the columns read from input file
	 * when {@link #start(ProbabilisticNetwork, int)}
	 * was executed the last time.
	 */
	public List<String> getAttributeNames() {
		return attributeNames;
	}

	/**
	 * @param attributeNames : 
	 * name of the columns read from input file
	 * when {@link #start(ProbabilisticNetwork, int)}
	 * was executed the last time.
	 */
	public void setAttributeNames(List<String> attributeNames) {
		this.attributeNames = attributeNames;
	}
	

	/**
	 * @return {@link #getInputFile()} will
	 * be parsed at {@link #start(ProbabilisticNetwork, int)}
	 * with this format.
	 * @see CSVParser
	 */
	public CSVFormat getCsvFormat() {
		return csvFormat;
	}

	/**
	 * @param csvFormat :
	 * {@link #getInputFile()} will
	 * be parsed at {@link #start(ProbabilisticNetwork, int)}
	 * with this format.
	 * @see CSVParser
	 */
	public void setCsvFormat(CSVFormat csvFormat) {
		this.csvFormat = csvFormat;
	}

	/**
	 * @return bin count to be used in
	 * {@link EmpiricalDistribution#EmpiricalDistribution(int)}
	 * @see #start(ProbabilisticNetwork, int)
	 */
	public int getDefaultBinCount() {
		return defaultBinCount;
	}

	/**
	 * @param defaultBinCount :
	 * bin count to be used in
	 * {@link EmpiricalDistribution#EmpiricalDistribution(int)}
	 * @see #start(ProbabilisticNetwork, int)
	 */
	public void setDefaultBinCount(int defaultBinCount) {
		this.defaultBinCount = defaultBinCount;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.simulation.montecarlo.sampling.IRealSampler#getSampledNumbersMatrix()
	 */
	public float[][] getSampledNumbersMatrix() {
		return sampledNumbersMatrix;
	}

	/**
	 * @param sampledNumbersMatrix the sampledNumbersMatrix to set
	 */
	public void setSampledNumbersMatrix(float[][] sampledNumbersMatrix) {
		this.sampledNumbersMatrix = sampledNumbersMatrix;
	}



	/**
	 * An {@link EmpiricalDistribution} that computes its bin upper bounds once per load (#2694). The library recomputes them,
	 * into a new array of one entry per bin (3,000 by default), on every {@link EmpiricalDistribution#getNextValue()}, which
	 * made sampling a 3,245-row file of 37 columns take 10 seconds. The bounds depend only on the loaded data, and the
	 * library only reads the array, so the samples are the same.
	 *
	 * <p>{@link #getUpperBounds()} returns the cached array itself: callers must not change it. This class is used only
	 * inside this sampler.</p>
	 */
	static final class CachedBoundsEmpiricalDistribution extends EmpiricalDistribution {
		private static final long serialVersionUID = 1L;
		private transient double[] upperBounds;

		CachedBoundsEmpiricalDistribution(int binCount) {
			super(binCount);
		}

		@Override
		public void load(double[] in) {
			upperBounds = null;	// new data, new bounds
			super.load(in);
		}

		@Override
		public void load(java.net.URL url) throws java.io.IOException {
			upperBounds = null;
			super.load(url);
		}

		@Override
		public void load(java.io.File file) throws java.io.IOException {
			upperBounds = null;
			super.load(file);
		}

		@Override
		public double[] getUpperBounds() {
			if (upperBounds == null) {
				upperBounds = super.getUpperBounds();
			}
			return upperBounds;
		}
	}
}
