
# sensitivity_bar_tornado_plot.py

This python script is for plotting the results of the what-if sensitivity analysis in a tornado plot.

Please, run the what-if analysis by running the UnBBayes-SBN CLI as follows:

	java -jar unbbayes.prs.sbn-<VERSION>-jar-with-dependencies.jar -n <NET FILE> -s "<MISSION NODE>,<STATE INDEX>" [-o <OUTPUT LOCATION>]

- <NET FILE> is the .net file storing the SBN model.

- <MISSION NODE> is the name of the node in the SBN which represents the mission (i.e., the variable to collect the outcome opinion).

- <STATE INDEX> is the integer index of the state of the node in the SBN to collect the opinion. If the mission node is boolean, then 0 represents the belief in the false state, 1 represents the belief in the true state, and 2 represents the uncertainty mass.

- The results will be stored to <OUTPUT LOCATION>. If this "-o" parameter is not specified, then the results will be printed to the console.
Its content is a CSV that looks like:

		NODE,MIN,MAX
		Node1,0.1,0.35
		Node2,0.01,0.5
		Node3,0.15,0.25
		Node4,0.0,1.0
		Node5,0.01,0.99
		Node6,0.2,0.3

What happens in each row is the following:

1. For the node indicated in the 1st column, insert evidence to its 1st state (if boolean, it's the "false" state).
2. Propagate the evidence within the SBN.
3. Collect the opinion of <MISSION NODE> at state <STATE INDEX> (belief mass, or uncertainty mass).
4. Repeat the process from step 1, but for its next state (i.e., 2nd state, 3rd state, and so on), except for the uncertainty mass.
5. Store in the CSV the minimum and maximum values respectively to column 2 and column 3.

Once the CSV is generated, you can copy-paste its values to the arrays in the sensitivity_bar_tornado_plot.py.

- "labels" in the python script should be filled with the values in the NODE column.
- "negativeData" in the python script should be filled with the values in the MIN column.
- "positiveData" in the python script should be filled with the values in the MAX column.

You can open the CSV in MS excel and transpose it so that it's easier to copy-paste, or you may alternatively modify the script so that it reads the CSV file directly.
