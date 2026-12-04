-- Expand the resumable seed ceiling without inserting examples or changing reviews.
-- Apply after 20261012_ai_training_seed_progress.sql.
BEGIN;
ALTER TABLE ai_training.seed_progress
    DROP CONSTRAINT IF EXISTS seed_progress_target_count_check;
ALTER TABLE ai_training.seed_progress
    ADD CONSTRAINT seed_progress_target_count_check
    CHECK (target_count BETWEEN 2 AND 100000000 AND target_count % 2 = 0);
COMMIT;
