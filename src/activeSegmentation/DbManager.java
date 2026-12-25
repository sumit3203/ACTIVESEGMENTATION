package activeSegmentation;


import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Vector;

import javax.swing.DefaultListModel;
import javax.swing.table.DefaultTableModel;

import java.util.*;

 

public class DbManager {
	   public final static String driver="org.sqlite.jdbc";
	   
	   private String dbFile="";
	   private Connection con;
	   private long lastUsedTime;
	   private long connectionTimeout;
	   
	   // Connection pool configuration
	   private static final long CONNECTION_TIMEOUT_MS = 30000; // 30 seconds
	   private static final long MAX_IDLE_TIME_MS = 300000; // 5 minutes idle before validation
	   private static final String VALIDATION_QUERY = "SELECT 1";
	   
	   private boolean active=false;
	   
	   public DbManager() {
		   this.connectionTimeout = CONNECTION_TIMEOUT_MS;
	   }
	   
	   public DbManager(String dbfile) {
		   this();
		   loadDB(dbfile);
	   }
	   
	   /**
	    * Set connection timeout in milliseconds.
	    * @param timeout timeout in milliseconds
	    */
	   public void setConnectionTimeout(long timeout) {
		   this.connectionTimeout = timeout;
	   }
	   
	   public void loadDB(String dbfile) {
		   dbFile=dbfile;
		   active=connStart(dbFile);
	   }
	   
	   /**
	    * Gets a valid connection from the pool.
	    * Validates the connection before returning, and reconnects if necessary.
	    * 
	    * @return a valid Connection object
	    */
	   public Connection getConnection() {
		   if (con == null || !active) {
			   if (!dbFile.isEmpty()) {
				   active = connStart(dbFile);
			   }
			   return con;
		   }
		   
		   // Check if connection needs validation (idle too long or timeout)
		   long currentTime = System.currentTimeMillis();
		   if ((currentTime - lastUsedTime > MAX_IDLE_TIME_MS) || 
			   (currentTime - lastUsedTime > connectionTimeout)) {
			   if (!validateConnection()) {
				   // Reconnect if validation failed
				   active = connStart(dbFile);
			   }
		   }
		   
		   return con;
	   }
	   
	   /**
	    * Validates the current connection by executing a simple query.
	    * 
	    * @return true if connection is valid, false otherwise
	    */
	   private boolean validateConnection() {
		   if (con == null) {
			   return false;
		   }
		   try {
			   try (Statement stmt = con.createStatement()) {
				   stmt.execute(VALIDATION_QUERY);
				   return true;
			   }
		   } catch (SQLException e) {
			   System.out.println("Connection validation failed: " + e.getMessage());
			   return false;
		   }
	   }
	   
	   /**
	    * Returns the connection to the pool and updates last used time.
	    * Call this after completing database operations.
	    */
	   public void returnConnection() {
		   lastUsedTime = System.currentTimeMillis();
	   }
	   
	   public String getDB() {
		   return dbFile;
	   }
	   
	   public boolean isActive() {
		   return active;
	   }
	   
		/**
		 * 
		 * @param dbName
		 * @return
		 */
		boolean connStart(String dbName) {
	    	String dbUrl="jdbc:sqlite:"+ dbName;

	        try {
	            con = DriverManager.getConnection(dbUrl);
	            // Enable foreign key constraints
	            try (Statement stmt = con.createStatement()) {
	                stmt.execute("PRAGMA foreign_keys = ON");
	            }
	            lastUsedTime = System.currentTimeMillis();
	            System.out.println("Connected to " + dbUrl);
	            return true;
	        } catch(SQLException E) {
	        	logError(E);
	        	con = null;
	        	active = false;
	            return false;
	        }
	    }
		
		/** closes the connection to the Database server */
	    boolean connDestroy() {
	        try {
	            if (con != null) {
	                con.close();
	                con = null;
	            }
	            active = false;
	            System.out.println("Disconnected from database ");
	            return true;
	        } catch(SQLException E) {
	        	logError(E);
	        	return false;
	        }
	    }
	    
	    /**
	     * Closes the connection and resets state.
	     * Call this when the DbManager is no longer needed.
	     */
	    public void close() {
	    	connDestroy();
	    }
	    
	    /**
		 * @param E
		 */
		public void logError(SQLException E) {
			System.out.println("SQL Message: " + E.getMessage());
			   System.out.println("SQL State:     " + E.getSQLState());
			   System.out.println("Error Code:  " + E.getErrorCode());
		}

	    
	    
		public  DefaultTableModel buildTableModel(ResultSet rs)
		        throws SQLException {

		    final ResultSetMetaData metaData = rs.getMetaData();

		    // names of columns
		    final Vector<String> columnNames = new Vector<>();
		    int columnCount = metaData.getColumnCount();
		    for (int column = 1; column <= columnCount; column++) {
		    	final String name=metaData.getColumnName(column);
		    	//System.out.println(name);
		        columnNames.add(name);
		    }
		 
		    // data of the table
		    final Vector<Vector<Object>> data = new Vector<>();
		    while (rs.next()) {
		        Vector<Object> vector = new Vector<>();
		        for (int columnIndex = 1; columnIndex <= columnCount; columnIndex++) {
		        	final Object obj=rs.getObject(columnIndex);
		        //	System.out.print(obj+ " ");
		            vector.add(obj);
		        }
		       // System.out.println();
		        data.add(vector);
		    }

		    return new DefaultTableModel(data, columnNames);

		}

 
		
		
		
	
}
