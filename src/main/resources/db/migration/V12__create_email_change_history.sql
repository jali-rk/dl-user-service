-- Append-only trace of email change attempts: one REQUESTED row per request,
-- one CONFIRMED row when the student clicks the link and the email changes.
-- email_reset_tokens only holds the current pending link, so it can't be the history.
CREATE TABLE email_change_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    old_email VARCHAR(255) NOT NULL,
    new_email VARCHAR(255) NOT NULL,
    event VARCHAR(20) NOT NULL CHECK (event IN ('REQUESTED', 'CONFIRMED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_change_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_email_change_history_user ON email_change_history(user_id, created_at);

-- Backfill from existing links. Before this release a link was only ever marked
-- used by confirming it (replacing an unused link always failed), so used = confirmed.
INSERT INTO email_change_history (user_id, old_email, new_email, event, created_at)
SELECT user_id, old_email, new_email, 'REQUESTED', created_at FROM email_reset_tokens;

INSERT INTO email_change_history (user_id, old_email, new_email, event, created_at)
SELECT user_id, old_email, new_email, 'CONFIRMED', used_at FROM email_reset_tokens
WHERE used = TRUE AND used_at IS NOT NULL;
