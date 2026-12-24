package edu.cst3492.tripsync.shared;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.util.logging.Logger;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;

/**
 * Runs the versioned SQL migrations before the application serves traffic. A failed migration stops
 * startup instead of letting the application run against an unknown schema. JPA never creates or
 * alters tables.
 */
@WebListener
public class MigrationRunner implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(MigrationRunner.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            MigrateResult result = Flyway.configure()
                    .dataSource(dataSource())
                    .locations("classpath:db/migration")
                    .baselineOnMigrate(false)
                    .load()
                    .migrate();
            LOG.info(() -> "Flyway applied " + result.migrationsExecuted + " migration(s), schema version "
                    + result.targetSchemaVersion);
        } catch (Exception failure) {
            throw new IllegalStateException("Database migration failed; the application will not start.", failure);
        }
    }

    private DataSource dataSource() throws NamingException {
        InitialContext context = new InitialContext();
        try {
            return (DataSource) context.lookup("jdbc/tripsync");
        } catch (NamingException first) {
            return (DataSource) context.lookup("java:comp/env/jdbc/tripsync");
        }
    }
}
