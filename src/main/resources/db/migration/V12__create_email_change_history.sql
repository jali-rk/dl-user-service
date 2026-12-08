-- Append-only trace of email change attempts: one REQUESTED row when a
-- confirmation link is created, one CONFIRMED row when the student clicks it
-- and the email changes. email_reset_tokens only holds the current pending
-- link, so it can't be the history. Emails are stored trimmed and lowercased.
-- REQUESTED means "link created"; whether the email was delivered is recorded
-- by the notification service.
CREATE TABLE email_change_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seq BIGSERIAL NOT NULL UNIQUE,
    user_id UUID NOT NULL,
    old_email VARCHAR(255) NOT NULL,
    new_email VARCHAR(255) NOT NULL,
    event VARCHAR(20) NOT NULL CHECK (event IN ('REQUESTED', 'CONFIRMED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_change_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_email_change_history_user ON email_change_history(user_id, seq);

-- Backfill from existing links, in time order so seq follows history. Before
-- this release a link was only ever marked used by confirming it (replacing an
-- unused link always failed), so used = confirmed.
INSERT INTO email_change_history (user_id, old_email, new_email, event, created_at)
SELECT user_id, old_email, new_email, event, created_at FROM (
    SELECT user_id, LOWER(TRIM(old_email)) AS old_email, LOWER(TRIM(new_email)) AS new_email,
           'REQUESTED' AS event, created_at
    FROM email_reset_tokens
    UNION ALL
    SELECT user_id, LOWER(TRIM(old_email)), LOWER(TRIM(new_email)), 'CONFIRMED', used_at
    FROM email_reset_tokens
    WHERE used = TRUE AND used_at IS NOT NULL
) events
ORDER BY created_at, event DESC;
