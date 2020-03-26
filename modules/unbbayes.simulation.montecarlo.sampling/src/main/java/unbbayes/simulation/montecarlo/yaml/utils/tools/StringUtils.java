package unbbayes.simulation.montecarlo.yaml.utils.tools;

import java.util.StringTokenizer;

/**
* This class is responsible to perform a set of string operations.
* @author Alexandre B Barreto (adebarro@gmu.edu)
* 
*/
public class StringUtils {

	/**
	 * @param fullfileName - full path name
	 * @return name of file only
	 */
	public static String getFileName(String fullfileName) {
		String fileName = null;

		StringTokenizer str = new StringTokenizer(fullfileName, "/");
		while (str.hasMoreTokens())
			fileName = str.nextToken();
		return fileName;
	}

	/**
	 * @param fileName name of file included the "." and extension
	 * @param fileType file name only
	 * @return
	 */
	public static String removeTypeFile(String fileName, String fileType) {
		return fileName.replace("." + fileType, "");
	}

	/**
	 * @param value name with uri
	 * @return only name
	 */
	public static String removeURI(String value) {
		StringTokenizer str = new StringTokenizer(value, ":");
		if (str.countTokens() > 1) {
			str.nextToken();
			return str.nextToken();
		}

		else
			return str.nextToken();
	}

	/**
	 * @param fullName full name included parent
	 * @return array with the name and parent-name
	 */
	public static String[] separateNameURI(String fullName) {
		StringTokenizer str = new StringTokenizer(fullName, ":");
		String result[] = null;
		if (str.countTokens() == 2) {
			String context = str.nextToken();
			String name = str.nextToken();

			result = new String[2];

			result[0] = context;
			result[1] = name;
		}

		else {
			String name = str.nextToken();

			result = new String[1];
			result[0] = name;
		}

		return result;
	}

	/**
	 * @param fullName
	 * @return
	 */
	public static String adjustName(String fullName) {
		StringTokenizer str = new StringTokenizer(fullName, ":");
		String name = "";
		if (str.countTokens() > 1) {
			name = str.nextToken();
			name = name + "_" + str.nextToken();
		}

		else {
			// does not have prefix
			name = fullName;
		}

		return name;
	}

	/**
	 * @param param
	 * @param domain
	 * @return
	 */
	public static String adjustParam(String param, String domain) {
		StringTokenizer str = new StringTokenizer(param, "=");
		if (str.countTokens() > 1)
			param = str.nextToken();

		param=param.replace("(", "");
		param=param.replace(")", "");
		param=param.replace(":", "__");
		
		str = new StringTokenizer(param, "?");

		String answer = "";
		int count = 0;
		
		while (str.hasMoreTokens()) {
			if (count == 0) {
				answer = answer + str.nextToken();
				count++;
			}

			else {
				String token = str.nextToken();
				if (token.contains("actor")&&((token.contains("Loc")==false))) {
					String nans = token.substring(0, 1).toUpperCase() + token.substring(1);
					answer = answer + "_" +nans+ "_" +count ;
					count++;
				}
				
				if (token.contains("satellite")&&((token.contains("Loc")==false))) {
					String nans = token.substring(0, 1).toUpperCase() + token.substring(1);
					answer = answer + "_" +nans+ "_" +count ;
					count++;
				}


				if (token.contains("target")&&((token.contains("Loc")==false))) {
					String nans = token.substring(0, 1).toUpperCase() + token.substring(1);
					answer = answer + "_" +nans+ "_" +count ;
					count++;
				}

				if (token.contains("Loc")) {
					String nans = token.substring(0, 1).toUpperCase() + token.substring(1);
					answer = answer + "_" +nans+ "_" +count ;
					count++;
				}

			}

		}
		
		answer=answer.replace(" ", "");
		
		return answer;
	}
	
	
	

}
