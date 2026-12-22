-- =========================================================================
-- MIGRATION: Tinh nang nap Point va mo khoa chuong truyen (SQL Server)
-- Database: WebComicsDB
-- Ghi chu: Script duoc viet idempotent (co the chay lai an toan nhieu lan)
--          va KHONG sua truc tiep file DB mau.
-- =========================================================================

USE WebComicsDB;
GO

-- 1. Them cot points vao bang Users
IF COL_LENGTH('dbo.Users', 'points') IS NULL
BEGIN
    ALTER TABLE dbo.Users
    ADD points INT NOT NULL CONSTRAINT DF_Users_Points DEFAULT 0;
END
GO

-- 2. Them cot price vao bang Chapters (0 = mien phi)
IF COL_LENGTH('dbo.Chapters', 'price') IS NULL
BEGIN
    ALTER TABLE dbo.Chapters
    ADD price INT NOT NULL CONSTRAINT DF_Chapters_Price DEFAULT 0;
END
GO

-- 3. Tao bang topup_orders (don nap point)
IF OBJECT_ID('dbo.topup_orders', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.topup_orders (
        id INT IDENTITY(1,1) PRIMARY KEY,
        user_id INT NOT NULL,
        amount_vnd INT NOT NULL,
        points INT NOT NULL,
        status VARCHAR(20) NOT NULL CONSTRAINT DF_topup_orders_status DEFAULT 'PENDING',
        created_at DATETIME NOT NULL CONSTRAINT DF_topup_orders_created_at DEFAULT GETDATE(),
        paid_at DATETIME NULL,
        CONSTRAINT FK_topup_orders_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id),
        CONSTRAINT CK_topup_orders_status CHECK (status IN ('PENDING', 'PAID', 'FAILED')),
        CONSTRAINT CK_topup_orders_amount_positive CHECK (amount_vnd > 0 AND points > 0)
    );
END
GO

-- 4. Tao bang point_transactions (so cai bien dong so du)
IF OBJECT_ID('dbo.point_transactions', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.point_transactions (
        id INT IDENTITY(1,1) PRIMARY KEY,
        user_id INT NOT NULL,
        type VARCHAR(20) NOT NULL,
        amount INT NOT NULL,
        ref VARCHAR(100) NULL,
        note NVARCHAR(255) NULL,
        created_at DATETIME NOT NULL CONSTRAINT DF_point_transactions_created_at DEFAULT GETDATE(),
        CONSTRAINT FK_point_transactions_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id),
        CONSTRAINT CK_point_transactions_type CHECK (type IN ('TOPUP', 'SPEND'))
    );
END
GO

-- SQL Server chi cho phep 1 gia tri NULL voi UNIQUE constraint thuong,
-- nen dung filtered UNIQUE index de nhieu ban ghi co ref = NULL nhung moi ref khac NULL la duy nhat.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UX_point_transactions_ref'
      AND object_id = OBJECT_ID('dbo.point_transactions')
)
BEGIN
    CREATE UNIQUE INDEX UX_point_transactions_ref
    ON dbo.point_transactions(ref)
    WHERE ref IS NOT NULL;
END
GO

-- 5. Tao bang chapter_unlocks (lich su mo khoa chuong vinh vien)
IF OBJECT_ID('dbo.chapter_unlocks', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.chapter_unlocks (
        id INT IDENTITY(1,1) PRIMARY KEY,
        user_id INT NOT NULL,
        chapter_id INT NOT NULL,
        created_at DATETIME NOT NULL CONSTRAINT DF_chapter_unlocks_created_at DEFAULT GETDATE(),
        CONSTRAINT FK_chapter_unlocks_users FOREIGN KEY (user_id) REFERENCES dbo.Users(id),
        CONSTRAINT FK_chapter_unlocks_chapters FOREIGN KEY (chapter_id) REFERENCES dbo.Chapters(id) ON DELETE CASCADE,
        CONSTRAINT UQ_chapter_unlocks_user_chapter UNIQUE (user_id, chapter_id)
    );
END
GO
