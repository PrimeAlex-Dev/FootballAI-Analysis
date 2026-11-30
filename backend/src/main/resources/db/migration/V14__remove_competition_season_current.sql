DROP INDEX IF EXISTS uq_competition_seasons_current_competition;

ALTER TABLE competition_seasons DROP COLUMN IF EXISTS is_current;
