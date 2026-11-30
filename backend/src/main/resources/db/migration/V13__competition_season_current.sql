ALTER TABLE competition_seasons ADD COLUMN is_current BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX uq_competition_seasons_current_competition
    ON competition_seasons (competition_id) WHERE is_current = TRUE;
