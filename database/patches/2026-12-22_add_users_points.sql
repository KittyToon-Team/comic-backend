/*
 * KittyToon - SQL Server compatibility patch
 * Fixes: Invalid column name 'points' when loading a User during login.
 *
 * Run this script against the WebComicsDB database.
 * Safe to re-run: it only adds the column when it does not already exist.
 * Existing users receive a balance of 0; existing columns/data are untouched.
 */

IF OBJECT_ID(N'dbo.Users', N'U') IS NULL
BEGIN
    THROW 50001, 'Table dbo.Users was not found. Check that the current database is WebComicsDB and that the users table is in dbo schema.', 1;
END;
GO

IF COL_LENGTH(N'dbo.Users', N'points') IS NULL
BEGIN
    ALTER TABLE dbo.Users
        ADD points INT NOT NULL
            CONSTRAINT DF_Users_points DEFAULT (0) WITH VALUES;
END;
GO

-- Verify the column exists and current balances are initialized.
SELECT TOP (10)
    id,
    username,
    points
FROM dbo.Users
ORDER BY id;
GO
