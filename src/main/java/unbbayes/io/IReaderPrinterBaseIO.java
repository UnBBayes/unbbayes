package unbbayes.io;

/**
 * Common interface for {@link BaseIO} which can read from a reader and write to
 * print streams.
 * 
 * @author cardialfly
 */
public interface IReaderPrinterBaseIO extends BaseIO {
	
	IPrintStreamBuilder getPrintStreamBuilder();
	
	void setPrintStreamBuilder(IPrintStreamBuilder builder);
	
	IReaderBuilder getReaderBuilder();
	
	void setReaderBuilder(IReaderBuilder builder);
}
