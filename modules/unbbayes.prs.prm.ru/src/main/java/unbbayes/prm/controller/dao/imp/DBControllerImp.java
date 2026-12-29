package unbbayes.prm.controller.dao.imp;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import org.apache.commons.beanutils.DynaBean;
import org.apache.ddlutils.Platform;
import org.apache.ddlutils.PlatformFactory;
import org.apache.ddlutils.model.Column;
import org.apache.ddlutils.model.Database;
import org.apache.ddlutils.model.Table;
import org.apache.derby.jdbc.EmbeddedDataSource;
import org.apache.log4j.Logger;

import com.mysql.cj.jdbc.MysqlDataSource;

import unbbayes.prm.controller.dao.IDBController;
import unbbayes.prm.model.Attribute;
import unbbayes.prm.model.AttributeStates;
import unbbayes.prm.model.ParentRel;
import unbbayes.prm.util.helper.DBSchemaHelper;

/**
 * Get a relational schema from a DB.
 * <p>
 * Values that come from the data or from the user (instance ids, states) are
 * never written into the SQL text: each one is a {@code ?} parameter, bound by
 * DdlUtils through a {@link java.sql.PreparedStatement} (issue #321). Table and
 * column names still are, because they come from the schema DdlUtils reads
 * from the database, not from row values.
 * 
 * @author David Saldaña
 * 
 */
public class DBControllerImp implements IDBController {
	/**
	 * Logger
	 */
	Logger log = Logger.getLogger(DBControllerImp.class);

	Platform platform;

	/**
	 * The schema read from the database, kept until {@link #init(String)} or {@link #end()} (#2694). Every query
	 * passes the schema to DdlUtils, and reading it again from the database's metadata was most of a PRM
	 * compilation's time (about 0.5 s a query on MySQL 8).
	 */
	private Database relSchema;

	/**
	 * The relational schema, read from the database the first time and then kept: a schema changed while connected
	 * is seen after the next {@link #init(String)}.
	 *
	 * @see unbbayes.prm.controller.dao.IDBController
	 */
	public Database getRelSchema() {
		if (relSchema == null) {
			relSchema = platform.readModelFromDatabase("model");
		}
		return relSchema;
	}

	/**
	 * @see unbbayes.prm.controller.dao.IDBController
	 */
	public void init(String URL) throws Exception {
		relSchema = null;	// a new connection reads its own schema
		// FIXME it must be a general DataSource for any type of DB.
		if (URL.contains("derby")) {
			EmbeddedDataSource ds;
			ds = new EmbeddedDataSource();
			ds.setDatabaseName(getDerbyDatabaseName(URL));
			ensureDerbyLogFolder(getDerbyDatabaseName(URL));
			String attributes = getDerbyConnectionAttributes(URL);
			if (attributes != null) {
				ds.setConnectionAttributes(attributes);
			}

			platform = PlatformFactory.createNewPlatformInstance(ds);
		} else if (URL.contains("mysql")) {

			// Eg. jdbc:mysql://localhost:3306/MDA?user=root&password=unb
			int tmpEnd = URL.lastIndexOf(":");
			String host = URL.substring(URL.indexOf("//") + 2, tmpEnd);
			String tmp = URL.substring(tmpEnd);
			tmpEnd = tmp.indexOf("/");
			String port = tmp.substring(1, tmpEnd);
			tmp = tmp.substring(tmpEnd);
			tmpEnd = tmp.indexOf("?");
			String dbname = tmp.substring(1, tmpEnd);
			tmp = tmp.substring(tmpEnd);
			tmpEnd = tmp.indexOf("&");
			String user = tmp.substring(tmp.indexOf("=") + 1, tmpEnd);
			tmp = tmp.substring(tmpEnd);
			String pass = tmp.substring(tmp.indexOf("=") + 1);

			MysqlDataSource ds2 = new MysqlDataSource();
			// ds2.setUser(user);
			// ds2.setPassword(pass);
			// ds2.setDatabaseName(dbname);
			ds2.setURL(URL);
			// Connector/J 8+ lists the tables of every database when DdlUtils
			// reads the metadata with a null catalog; 5.1 listed only the
			// database of the URL. Keep 5.1's behaviour (#322).
			ds2.setNullCatalogMeansCurrent(true);
			platform = PlatformFactory.createNewPlatformInstance(ds2);
		} else {
			throw new Exception("Database is not supported");
		}

	}

	/**
	 * Creates the empty {@code log/} folder of an existing Derby database that
	 * has none (#322).
	 * <p>
	 * The example databases ({@code examples/bloodType/BloodType.db},
	 * {@code examples/movies/MovieTest.db}) were made with Derby 10.1. Git and
	 * the plug-in ZIP keep no empty folders, so their copies have no
	 * {@code log/}. Derby 10.1 created it; Derby 10.14 refuses to boot them
	 * ("Cannot create log file", XSLAQ) unless the folder exists. With an empty
	 * one it boots the database and writes a fresh log.
	 * <p>
	 * Only a folder that already holds a Derby database (its
	 * {@code service.properties}) is touched; a new database
	 * ({@code ;create=true}) or one inside a jar is left to Derby.
	 * 
	 * @param databaseName
	 *            the database name of the URL, as
	 *            {@link #getDerbyDatabaseName(String)} returns it; a relative
	 *            name is resolved against {@code derby.system.home} when set,
	 *            as Derby does, else against the working folder
	 * @return true if the folder was created
	 */
	public static boolean ensureDerbyLogFolder(String databaseName) {
		File database = new File(databaseName);
		String home = System.getProperty("derby.system.home");
		if (!database.isAbsolute() && home != null) {
			database = new File(home, databaseName);
		}
		if (!new File(database, "service.properties").isFile()) {
			return false;
		}
		File log = new File(database, "log");
		return !log.exists() && log.mkdir();
	}

	/**
	 * Prefix of an embedded Derby JDBC URL.
	 */
	private static final String DERBY_URL_PREFIX = "jdbc:derby:";

	/**
	 * Index of the first character of the database name in a Derby JDBC URL:
	 * the character after {@link #DERBY_URL_PREFIX}. If the URL does not start
	 * with that prefix, the character after its last ':' (old behavior).
	 */
	private static int getDerbyDatabaseNameStart(String url) {
		if (url.startsWith(DERBY_URL_PREFIX)) {
			return DERBY_URL_PREFIX.length();
		}
		return url.lastIndexOf(':') + 1;
	}

	/**
	 * Index of the character after the database name in a Derby JDBC URL:
	 * the first ';' (Derby attributes) or '?' after the name starts, or the
	 * length of the URL if there is neither.
	 */
	private static int getDerbyDatabaseNameEnd(String url) {
		int start = getDerbyDatabaseNameStart(url);
		for (int i = start; i < url.length(); i++) {
			char c = url.charAt(i);
			if (c == ';' || c == '?') {
				return i;
			}
		}
		return url.length();
	}

	/**
	 * Extracts the database name from an embedded Derby JDBC URL of the form
	 * <code>jdbc:derby:[subsubprotocol:]databaseName[;attribute=value]*</code>.
	 * For example, <code>jdbc:derby:examples/movies/MovieTest.db</code> and
	 * <code>jdbc:derby:examples/movies/MovieTest.db;create=true</code> both
	 * give <code>examples/movies/MovieTest.db</code>.
	 * 
	 * @param url
	 *            : the JDBC URL
	 * @return the database name, to be passed to
	 *         {@link EmbeddedDataSource#setDatabaseName(String)}
	 */
	public static String getDerbyDatabaseName(String url) {
		return url.substring(getDerbyDatabaseNameStart(url),
				getDerbyDatabaseNameEnd(url));
	}

	/**
	 * Extracts the attributes after the first ';' of an embedded Derby JDBC
	 * URL. For example, <code>jdbc:derby:foo;create=true;user=app</code> gives
	 * <code>create=true;user=app</code>.
	 * 
	 * @param url
	 *            : the JDBC URL
	 * @return the attributes, to be passed to
	 *         {@link EmbeddedDataSource#setConnectionAttributes(String)}, or
	 *         null if the URL has none
	 */
	public static String getDerbyConnectionAttributes(String url) {
		int end = getDerbyDatabaseNameEnd(url);
		if (end >= url.length() || url.charAt(end) != ';'
				|| end + 1 >= url.length()) {
			return null;
		}
		return url.substring(end + 1);
	}

	/**
	 * @see unbbayes.prm.controller.dao.IDBController
	 */
	public String[] getPossibleValues(Table t, Column[] cols) {
		List<String> possibleValues = new ArrayList<String>();

		// Possible values for each column.
		for (Column column : cols) {
			String colName = column.getName();

			// SQL query.
			String sqlQuery = "SELECT " + colName + " FROM " + t.getName()
					+ " GROUP by " + colName;
			log.debug("Sql query: " + sqlQuery);

			// Query to DB.
			Iterator<?> it = platform.query(getRelSchema(), sqlQuery);

			// Get results
			while (it.hasNext()) {
				DynaBean bean = (DynaBean) it.next();
				String val = String.valueOf(bean.get(colName));

				if (val.equalsIgnoreCase("null")) {
					continue;
				}

				possibleValues.add(val);
			}

		}

		return possibleValues.toArray(new String[0]);
	}

	public String[] getPossibleValues(Attribute attribute) {
		return getPossibleValues(attribute.getTable(),
				new Column[] { attribute.getAttribute() });
	}

	/**
	 * @see unbbayes.prm.controller.dao.IDBController
	 */
	public Iterator<DynaBean> getTableValues(Table t) {
		// SQL query.
		String sqlQuery = "SELECT * FROM " + t.getName();

		// Query to DB.
		Iterator<DynaBean> it1 = platform.query(getRelSchema(), sqlQuery);

		return it1;
	}

	public void end() {
		relSchema = null;
		// Close the connection.
		platform.shutdownDatabase();
	}

	/**
	 * 
	 * @return String[][] with two columns. The first column is the id and the
	 *         second is the value.
	 */
	public String[][] getParentRelatedInstances(ParentRel relationship,
			final String queryIndex2) {
		Attribute[] path = relationship.getPath();
		Attribute childAtt = relationship.getChild();
		// To create a list of non duplicated table names.
		Set<String> tableNames = new HashSet<String>();

		// Identify if the direction is FK to ID or ID to FK.
		boolean fkToIdDirection = !path[1].getAttribute().isPrimaryKey();

		// Get the index value in the chain (path).

		Attribute keyAtt;
		// if (fkToIdDirection) {
		int keyInChain = path.length - 3;
		keyAtt = path[keyInChain];
		// } else {
		// keyAtt = new Attribute(childAtt.getTable(), childAtt.getTable()
		// .getPrimaryKeyColumns()[0]);
		// }

		// The index value is bound as a parameter, never written in the SQL (#321).

		int initInChain = fkToIdDirection ? path.length - 2 : path.length - 3;
		// Path example: PERSON.BLOODTYPE -> PERSON.MOTHER -> PERSON.ID ->
		// PERSON.BLOODTYPE. Child to -> parent.
		// Then we have path[0]=PERSON.BLOODTYPE, path[1]=PERSON.MOTHER, etc.

		// The fist id in the query.
		String where = " WHERE " + keyAtt + "=?";

		// Slot chain.
		for (int i = initInChain; i > 1; i -= 2) {
			// If i is even then is a remote index.
			Attribute attributeRemoteId = path[i];
			// If i is odd then is a local FK.
			Attribute attributeLocalFk = path[i - 1]; // Be careful with this +1

			// Validate Fk - Fk
			boolean remoteIdIsFK = DBSchemaHelper
					.isAttributeFK(attributeRemoteId);
			boolean localFkIsFK = DBSchemaHelper
					.isAttributeFK(attributeLocalFk);

			// FK-FK then it moves one place the slot chain.
			if (remoteIdIsFK && localFkIsFK) {
				i++;
				continue;
			}

			// Table names
			String remoteIdName = attributeRemoteId.getTable().getName();
			String localFkName = attributeLocalFk.getTable().getName();

			// If the table names are different, then add the cross.
			if (!remoteIdName.equals(localFkName)) {
				where = where + " AND " + attributeRemoteId + "="
						+ attributeLocalFk;
			}

			// add if it is not duplicated.
			tableNames.add(remoteIdName);
			tableNames.add(localFkName);
		}

		// Related tables
		String queryTables = "";
		for (String tableName : tableNames) {
			queryTables = queryTables
					+ (queryTables.length() == 0 ? tableName : "," + tableName);
		}

		if (initInChain == 1) {
			queryTables = path[0].getTable().getName();
		}

		// fixme validate tablenames not cero elements
		// Parent information.
		String parentAttName = relationship.getParent().getAttribute()
				.getName();

		// Column Index.
		String columnId;
		String table;

		// The parent id node is related to the primary key of the parent.
		columnId = relationship.getParent().getTable().getPrimaryKeyColumns()[0]
				.getName();
		table = relationship.getParent().getTable().getName();

		// SQL query.
		String sqlQuery = "SELECT " + table + "." + columnId + ", "
				+ relationship.getParent() + " FROM " + queryTables + where;
		log.debug("SQL query = " + sqlQuery);

		// Query to DB.
		Iterator<?> it1 = platform.query(getRelSchema(), sqlQuery,
				Collections.singletonList(queryIndex2));

		// Convert to string[]
		List<String[]> instances = new ArrayList<String[]>();
		while (it1.hasNext()) {
			DynaBean dynaBean = (DynaBean) it1.next();
			String inst = String.valueOf(dynaBean.get(parentAttName));
			String id = String.valueOf(dynaBean.get(columnId));

			instances.add(new String[] { id, inst });

		}

		return instances.toArray(new String[0][0]);
	}

	/**
	 * 
	 * @return String[][] with two columns. The first column is the id and the
	 *         second is the value.
	 */
	public String[][] getChildRelatedInstances(ParentRel relationship,
			final String queryIndex2, Column indexCol, Object indexValue) {
		Attribute[] path = relationship.getPath();
		// To create a list of non duplicated table names.
		Set<String> tableNames = new HashSet<String>();

		// Identify if the direction is FK to ID or ID to FK.
		boolean fkToIdDirection = !path[1].getAttribute().isPrimaryKey();

		// Get the index value in the chain (path).
		int indexInChain = 2;

		Attribute keyAtt = path[indexInChain];
		// Values of the WHERE clause, bound in order to its '?' (#321).
		List<Object> parameters = new ArrayList<Object>();
		parameters.add(queryIndex2);

		// Path example: PERSON.BLOODTYPE -> PERSON.MOTHER -> PERSON.ID ->
		// PERSON.BLOODTYPE. Child to -> parent.
		// Then we have path[0]=PERSON.BLOODTYPE, path[1]=PERSON.MOTHER, etc.

		// The fist FK is the query.
		String where = " WHERE " + keyAtt + "=?";

		if (fkToIdDirection) {
			// Bound as text, as the old quoted literal was.
			parameters.add(String.valueOf(indexValue));

			where += " AND " + path[0].getTable().getName() + "."
					+ indexCol.getName() + "=?";
		}

		// Index position depends on the direction
		int intitChain = (fkToIdDirection ? 1 : 2);

		// Slot chain.
		for (int i = intitChain; i < path.length - 2; i += 2) {

			// If i is even then is a remote index.
			Attribute attributeRemoteId = path[i];
			// If i is odd then is a local FK.
			Attribute attributeLocalFk = path[i + 1];

			// Validate FK-FK relationship.
			boolean remoteIdIsFK = DBSchemaHelper
					.isAttributeFK(attributeRemoteId);
			boolean localFkIsFK = DBSchemaHelper
					.isAttributeFK(attributeLocalFk);

			// FK-FK then it moves one place the slot chain.
			if (remoteIdIsFK && localFkIsFK) {
				i--;
				continue;
			}

			// Table names
			String remoteIdTableName = attributeRemoteId.getTable().getName();
			String localFkTableName = attributeLocalFk.getTable().getName();

			// If the table names are different, then add the cross.
			if (!remoteIdTableName.equals(localFkTableName)) {
				where += " AND " + attributeRemoteId + "=" + attributeLocalFk;
			}

			// add if it is not duplicated.
			tableNames.add(remoteIdTableName);
			tableNames.add(localFkTableName);
		}

		// Related tables
		String queryTables = "";
		for (String tableName : tableNames) {
			queryTables = queryTables
					+ (queryTables.length() == 0 ? tableName : "," + tableName);
		}

		if (queryTables.isEmpty()) {
			queryTables = path[path.length - 2].getTable().getName();
		}

		// FIXME validar tableNames dif de cero.
		// Column Index.
		String tableId;

		// If this is the primary key
		if (fkToIdDirection) {
			// if indexInChain=1 then with -3 it will change to 2 (and bis).
			tableId = path[path.length - 2].getAttribute().getName();
		} else {
			tableId = path[path.length - 2].getTable().getPrimaryKeyColumns()[0]
					.getName();
		}

		String tableIdName = path[path.length - 2].getTable().getName() + "."
				+ tableId;

		// SQL query.
		String sqlQuery = "SELECT " + tableIdName + ", "
				+ relationship.getChild() + " FROM " + queryTables + where;
		log.debug("SQL query = " + sqlQuery);

		// Query to DB.
		Iterator<DynaBean> it1 = platform.query(getRelSchema(), sqlQuery,
				parameters);

		// Convert to string[]
		List<String[]> instances = new ArrayList<String[]>();
		while (it1.hasNext()) {
			DynaBean dynaBean = (DynaBean) it1.next();
			String id = String.valueOf(dynaBean.get(tableId));
			String inst = String.valueOf(dynaBean.get(relationship.getChild()
					.getAttribute().getName()));

			instances.add(new String[] { id, inst });
		}

		return instances.toArray(new String[0][0]);
	}

	/**
	 * Get a specific value of an instance.
	 * 
	 * @param queryColumn
	 *            query column
	 * @param localIdColum
	 *            unique index column or a FK.
	 * @param idValue
	 *            instance id.
	 * @return
	 */
	public String getSpecificValue(Column queryColumn, Attribute localIdColum,
			String instanceId) {
		// SQL query; the id is bound as a parameter (#321).
		String sqlQuery = "SELECT " + queryColumn.getName() + " FROM "
				+ localIdColum.getTable().getName() + " WHERE "
				+ localIdColum.toString() + "=?";

		log.debug("SQL for specific value=" + sqlQuery);

		// Query to DB.
		Iterator<DynaBean> it1 = platform.query(getRelSchema(), sqlQuery,
				Collections.singletonList(instanceId));

		if (it1.hasNext()) {
			DynaBean bean = it1.next();

			return String.valueOf(bean.get(queryColumn.getName()));
		} else {
			return null;
		}
	}

	/**
	 * Get a specific value of an instance.
	 * 
	 * @param queryColumn
	 *            query column
	 * @param destinyIdAttribute
	 *            unique index column.
	 * @param idValue
	 *            instance id.
	 * @return
	 */
	public String getSpecificValue(Column queryColumn,
			Attribute destinyIdAttribute, Attribute origRefAttribute,
			Attribute origIdAttribute, String originInstanceId) {
		// The origin id is bound as a parameter, never written in the SQL (#321).

		// Validate if the origin attribute exists.
		// String originAtt = origAttribute.getAttribute().getName();
		// String fkValidationQuery = "SELECT " + originAtt + " FROM "
		// + origAttribute.getTable().getName() + " WHERE " + originAtt + "="
		// + instanceId+" AND "+;
		// Iterator<DynaBean> itVal = platform.query(getRelSchema(),
		// fkValidationQuery);
		// log.debug("SQL for specific value=" + fkValidationQuery);
		// if(!itVal.hasNext()){
		// return null;
		// }
		//
		//

		//
		String fkInstanceValue = "(SELECT "
				+ origRefAttribute.getAttribute().getName() + " FROM "
				+ origRefAttribute.getTable().getName() + " WHERE "
				+ origIdAttribute.getAttribute().getName() + "=?)";

		// Instance query.
		String fromTable = destinyIdAttribute.getTable().getName();
		String where = destinyIdAttribute.toString() + "=" + fkInstanceValue;

		// SQL query.
		String sqlQuery = "SELECT " + queryColumn.getName() + " FROM "
				+ fromTable + " WHERE " + where;

		log.debug("SQL for specific value=" + sqlQuery);

		// Query to DB.
		Iterator<DynaBean> it1 = platform.query(getRelSchema(), sqlQuery,
				Collections.singletonList(originInstanceId));

		if (it1.hasNext()) {
			DynaBean bean = it1.next();

			return String.valueOf(bean.get(queryColumn.getName()));
		} else {
			return null;
		}
	}

	/**
	 * Relative frequency of each state of an attribute in its table.
	 * 
	 * @param attributeStates
	 *            the attribute and its states
	 * @return for each state, the share of the rows whose value is that state; if no row has any of them, the same
	 *         share for each
	 */
	public double[] getStateProbability(AttributeStates attributeStates) {
		Attribute attribute = attributeStates.getAttribute();
		String columnName = attribute.getAttribute().getName();
		String[] states = attributeStates.getStates();

		// Probabilities
		double[] probs = new double[states.length];

		for (int i = 0; i < states.length; i++) {
			// SELECT COUNT(isECMDeployed) FROM SHIP WHERE isECMDeployed=?
			// with the state bound as a parameter (#321).
			String sqlQuery = "SELECT COUNT(" + columnName + ") AS R  FROM "
					+ attribute.getTable().getName() + " WHERE " + columnName
					+ "=?";

			log.debug("query=" + sqlQuery);

			Iterator<DynaBean> it1 = platform.query(getRelSchema(), sqlQuery,
					Collections.singletonList(states[i]));
			DynaBean bean = it1.next();

			probs[i] = Double.parseDouble(bean.get("R").toString());
		}

		// sum probs
		double sum = 0;
		for (double d : probs) {
			sum += d;
		}

		// Normalize
		if (sum > 0) {
			for (int i = 0; i < probs.length; i++) {
				probs[i] /= sum;
			}
		} else {
			for (int i = 0; i < probs.length; i++) {
				probs[i] = 1.0 / probs.length; // no row has any state: each is as likely as the others (#1413)
			}
		}

		return probs;

	}
}
