package org.example.comicbackend.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Applies small, backward-compatible SQL Server schema fixes required by the
 * current application version. This keeps older local databases usable after
 * deploying a version that introduces a new User field.
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        // User.points is mapped by the JPA entity and selected during login.
        // Older WebComicsDB installations may not have this column yet.
        jdbcTemplate.execute("""
            IF OBJECT_ID(N'dbo.Users', N'U') IS NULL
            BEGIN
                THROW 50001, 'Required table dbo.Users was not found in the configured database.', 1;
            END;

            IF COL_LENGTH(N'dbo.Users', N'points') IS NULL
            BEGIN
                ALTER TABLE dbo.Users
                    ADD points INT NOT NULL
                        CONSTRAINT DF_Users_points DEFAULT (0) WITH VALUES;
            END;
            """);
    }
}
