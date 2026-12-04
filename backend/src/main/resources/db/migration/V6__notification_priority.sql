-- M6 notification priority levels
ALTER TABLE monolith.notification
    ADD COLUMN priority varchar(10) NOT NULL DEFAULT 'MEDIUM'
    CHECK (priority IN ('HIGH', 'MEDIUM', 'LOW'));

-- Speeds up unread lookups
CREATE INDEX idx_notification_recipient_read ON monolith.notification (recipient_id, is_read);
