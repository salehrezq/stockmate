/*
 * The MIT License
 *
 * Copyright 2023 Saleh.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package warehousebox.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.flywaydb.core.Flyway;
import warehousebox.db.model.Recipient;

/**
 *
 * @author Saleh
 */
public class Connect {

    // JDBC driver name and database URL
    private static final String JDBC_DRIVER = "org.apache.derby.jdbc.EmbeddedDriver";
    //  Database credentials
    private static final String APP_DIR_NAME = "warehouse-box";
    private static final String DB_NAME = "warehouse-box-db";
    private static final String USER = "root";
    private static final String PASS = "$%^1Rt!&*d!21";

    private static final String DB_URL = "jdbc:derby:"
            + System.getProperty("user.home")
            + File.separator
            + APP_DIR_NAME
            + File.separator
            + DB_NAME + ";create=true;territory=en_US;collation=TERRITORY_BASED:PRIMARY";

    private static final String DB_SHUTDOWN_URL = "jdbc:derby:"
            + System.getProperty("user.home")
            + File.separator
            + DB_NAME + ";user=" + USER + ";password=" + PASS + ";shutdown=true";

    // For atomic statements
    private static Connection conn;

    public static void buildDatabaseIfNotExist() {
        Flyway flyway = Flyway.configure().dataSource(DB_URL, USER, PASS).load();
        flyway.migrate();
        Connect.ensurePreallocatorIsSet();
        Connect.createScrapperRecipient();
    }


    public static void ensurePreallocatorIsSet() {
        String sql = "VALUES SYSCS_UTIL.SYSCS_GET_DATABASE_PROPERTY(?)";
        try (PreparedStatement check = Connect.getConnection().prepareStatement(sql)) {
            check.setString(1, "derby.language.sequence.preallocator");
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    String currentValue = rs.getString(1);
                    if (!"1".equals(currentValue)) {
                        try (PreparedStatement set = Connect.getConnection().prepareStatement(
                                "CALL SYSCS_UTIL.SYSCS_SET_DATABASE_PROPERTY(?, ?)")) {
                            set.setString(1, "derby.language.sequence.preallocator");
                            set.setString(2, "1");
                            set.execute();
                        }
                    }
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(Connect.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    /**
     * Create the recipient "Scrapper" for the Scrap category of outbounds. This
     * recipient is assigned when the item is issued as scrap.
     */
    private static void createScrapperRecipient() {
        Recipient recipient = new Recipient();
        recipient.setName("Scrapper");
        if (!CRUDRecipients.isExist(recipient)) {
            CRUDRecipients.create(recipient);
        }
    }

    public static Connection getConnection() {
        try {
            Class.forName(JDBC_DRIVER);
            conn = DriverManager.getConnection(DB_URL, USER, PASS);
        } catch (SQLException | ClassNotFoundException ex) {
            Logger.getLogger(Connect.class.getName()).log(Level.SEVERE, null, ex);
        }
        return conn;
    }

    public static Connection getConnection(boolean usePreviousConnectionForAtomicCommit) {

        if (conn != null && usePreviousConnectionForAtomicCommit) {
            return conn;
        }

        conn = null;

        try {
            Class.forName(JDBC_DRIVER);
            conn = DriverManager.getConnection(DB_URL, USER, PASS);
            conn.setAutoCommit(false);
        } catch (SQLException | ClassNotFoundException ex) {
            Logger.getLogger(Connect.class.getName()).log(Level.SEVERE, null, ex);
        }
        return conn;
    }

    public static void rollBack() {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ex) {
                Logger.getLogger(Connect.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
    }

    public static void shutdown() {
        try {
            DriverManager.getConnection(DB_SHUTDOWN_URL);
        } catch (SQLException ex) {
            Logger.getLogger(Connect.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

}
