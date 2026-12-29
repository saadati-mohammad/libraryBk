-- A single pre-existing row used as a database-wide mutex for cash drawer opening.
-- It prevents two application instances from both observing an empty open-session set.
MERGE INTO app_setting
    (setting_key, setting_value, description, updated_at, updated_by)
KEY(setting_key)
VALUES
    ('system.cash_drawer_open_lock', 'LOCK',
     'Internal serialization lock for cash drawer session opening; do not delete.',
     CURRENT_TIMESTAMP, 'system');
