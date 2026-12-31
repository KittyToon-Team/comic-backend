package org.example.comicbackend.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotent compatibility migration for older local SQL Server databases.
 * Adds columns and wallet tables introduced by the chapter/point features.
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public DatabaseSchemaInitializer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        requireTable("dbo.Users");
        requireTable("dbo.Chapters");

        execute("""
            IF COL_LENGTH(N'dbo.Users', N'points') IS NULL
            BEGIN
                ALTER TABLE dbo.Users ADD points INT NOT NULL
                    CONSTRAINT DF_Users_points DEFAULT (0) WITH VALUES;
            END
            """);

        execute("""
            IF COL_LENGTH(N'dbo.Chapters', N'price') IS NULL
            BEGIN
                ALTER TABLE dbo.Chapters ADD price INT NOT NULL
                    CONSTRAINT DF_Chapters_price DEFAULT (0) WITH VALUES;
            END
            """);

        execute("""
            IF COL_LENGTH(N'dbo.Chapters', N'access_type') IS NULL
            BEGIN
                ALTER TABLE dbo.Chapters ADD access_type INT NULL;
            END
            """);

        execute("""
            IF COL_LENGTH(N'dbo.Chapters', N'view_count') IS NULL
            BEGIN
                ALTER TABLE dbo.Chapters ADD view_count INT NOT NULL
                    CONSTRAINT DF_Chapters_view_count DEFAULT (0) WITH VALUES;
            END
            """);

        execute("""
            IF COL_LENGTH(N'dbo.Chapters', N'created_at') IS NULL
            BEGIN
                ALTER TABLE dbo.Chapters ADD created_at DATETIME2 NULL;
            END
            """);

        createWalletTables();
    }

    private void requireTable(String tableName) {
        Integer exists = jdbc.queryForObject(
                "SELECT CASE WHEN OBJECT_ID(?, 'U') IS NULL THEN 0 ELSE 1 END",
                Integer.class,
                tableName
        );
        if (exists == null || exists == 0) {
            throw new IllegalStateException("Không tìm thấy bảng " + tableName
                    + ". Hãy kiểm tra database WebComicsDB trong application.properties.");
        }
    }

    private void execute(String sql) {
        jdbc.execute(sql);
    }

    private void createWalletTables() {
        execute("""
            IF OBJECT_ID(N'dbo.topup_orders', N'U') IS NULL
            BEGIN
                CREATE TABLE dbo.topup_orders (
                    id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                    user_id INT NOT NULL,
                    amount_vnd INT NOT NULL,
                    points INT NOT NULL,
                    status NVARCHAR(20) NOT NULL,
                    created_at DATETIME2 NOT NULL,
                    paid_at DATETIME2 NULL,
                    CONSTRAINT FK_topup_orders_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id)
                );
            END
            """);

        execute("""
            IF OBJECT_ID(N'dbo.point_transactions', N'U') IS NULL
            BEGIN
                CREATE TABLE dbo.point_transactions (
                    id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                    user_id INT NOT NULL,
                    type NVARCHAR(20) NOT NULL,
                    amount INT NOT NULL,
                    ref NVARCHAR(100) NULL,
                    note NVARCHAR(255) NULL,
                    created_at DATETIME2 NOT NULL,
                    CONSTRAINT UQ_point_transactions_ref UNIQUE (ref),
                    CONSTRAINT FK_point_transactions_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id)
                );
            END
            """);

        execute("""
            IF OBJECT_ID(N'dbo.chapter_unlocks', N'U') IS NULL
            BEGIN
                CREATE TABLE dbo.chapter_unlocks (
                    id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                    user_id INT NOT NULL,
                    chapter_id INT NOT NULL,
                    created_at DATETIME2 NOT NULL,
                    CONSTRAINT UQ_chapter_unlocks_user_chapter UNIQUE (user_id, chapter_id),
                    CONSTRAINT FK_chapter_unlocks_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id),
                    CONSTRAINT FK_chapter_unlocks_chapters FOREIGN KEY (chapter_id) REFERENCES dbo.Chapters(id)
                );
            END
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
