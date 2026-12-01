CREATE UNIQUE INDEX uq_matches_pair_vietnam_day ON matches (
    LEAST(home_team_id, away_team_id),
    GREATEST(home_team_id, away_team_id),
    ((kickoff_time AT TIME ZONE 'Asia/Ho_Chi_Minh')::date)
);
