-- Remove the legacy single-organization association from users.
-- Organization access is now managed through organization_memberships.

SET @user_organization_fk = (
    SELECT CONSTRAINT_NAME
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'organization_id'
      AND REFERENCED_TABLE_NAME = 'organizations'
    LIMIT 1
);

SET @drop_user_organization_fk_sql = CONCAT(
    'ALTER TABLE `users` DROP FOREIGN KEY `',
    @user_organization_fk,
    '`'
);

PREPARE drop_user_organization_fk_stmt
FROM @drop_user_organization_fk_sql;

EXECUTE drop_user_organization_fk_stmt;

DEALLOCATE PREPARE drop_user_organization_fk_stmt;

ALTER TABLE users
    DROP COLUMN organization_id;