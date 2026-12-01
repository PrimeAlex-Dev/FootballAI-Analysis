package com.alexstudio.ai.match.repository;
import java.time.Instant;
import java.util.Optional;
import java.util.List;
import com.alexstudio.ai.match.entity.Match;
import com.alexstudio.ai.match.entity.MatchStatus;
import com.alexstudio.ai.match.dto.MatchResponse;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
public interface MatchRepository extends JpaRepository<Match, Long> {
    @Query(value = """
            select id from matches
            where ((home_team_id = :firstTeamId and away_team_id = :secondTeamId)
                or (home_team_id = :secondTeamId and away_team_id = :firstTeamId))
                and kickoff_time >= :dayStart and kickoff_time < :nextDayStart
                and id <> :excludedId
            order by id limit 1
            """, nativeQuery = true)
    Long findConflictingMatchId(Long firstTeamId, Long secondTeamId, Instant dayStart, Instant nextDayStart,
            Long excludedId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.id = :id")
    Optional<Match> findForUpdate(Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Match m set m.status = com.alexstudio.ai.match.entity.MatchStatus.LIVE where m.status = com.alexstudio.ai.match.entity.MatchStatus.SCHEDULED and m.kickoffTime <= :now")
    int promoteDue(Instant now);

    String PROJECTION = """
            select new com.alexstudio.ai.match.dto.MatchResponse(
                m.id, m.competitionSeasonId, m.homeTeamId, m.awayTeamId, m.kickoffTime, m.status,
                m.homeScore, m.awayScore, m.round, concat(c.name, ' ', s.name), h.name, h.logo, a.name, a.logo,
                exists (select ms.id from MatchStatistics ms where ms.matchId = m.id), m.hidden)
            from Match m, CompetitionSeason cs, Competition c, Season s, Team h, Team a
            where m.competitionSeasonId = cs.id and cs.competition.id = c.id and cs.season.id = s.id
                and m.homeTeamId = h.id and m.awayTeamId = a.id
            """;
    @Query(PROJECTION + " and m.id = :id and (:publicOnly = false or m.hidden = false)")
    Optional<MatchResponse> findResponse(Long id, boolean publicOnly);

    @Query(PROJECTION + """
            and (:publicOnly = false or m.hidden = false)
            and (:hidden is null or m.hidden = :hidden)
            and (:name is null or lower(h.name) like :name escape '\\' or lower(a.name) like :name escape '\\')
            and (:competitionSeasonId is null or m.competitionSeasonId = :competitionSeasonId)
            and (:homeTeamId is null or m.homeTeamId = :homeTeamId)
            and (:awayTeamId is null or m.awayTeamId = :awayTeamId)
            and (:teamId is null or m.homeTeamId = :teamId or m.awayTeamId = :teamId)
            and (:status is null or m.status = :status)
            and (cast(:fromTime as Instant) is null or m.kickoffTime >= :fromTime)
            and (cast(:toTime as Instant) is null or m.kickoffTime <= :toTime)
            """)
    Page<MatchResponse> search(String name, Long competitionSeasonId, Long homeTeamId, Long awayTeamId, Long teamId,
            MatchStatus status, Instant fromTime, Instant toTime, boolean publicOnly, Boolean hidden,
            Pageable pageable);

    @Query(PROJECTION + """
            and m.status = com.alexstudio.ai.match.entity.MatchStatus.FINISHED
            and m.hidden = false
            and m.kickoffTime < :beforeTime
            and (m.homeTeamId = :teamId or m.awayTeamId = :teamId)
            """)
    List<MatchResponse> recentForm(Long teamId, Instant beforeTime, Pageable pageable);

    @Query(value = """
            with appearances as (
                select id as match_id, home_team_id as team_id, true as home_side, kickoff_time
                from matches where status = 'FINISHED' and is_hidden = false and kickoff_time < :beforeTime
                union all
                select id as match_id, away_team_id as team_id, false as home_side, kickoff_time
                from matches where status = 'FINISHED' and is_hidden = false and kickoff_time < :beforeTime
            ), ranked as (
                select team_id, match_id, home_side,
                    row_number() over (partition by team_id order by kickoff_time desc, match_id desc) as position
                from appearances
            )
            select team_id, match_id, home_side from ranked where position <= 5
            """, nativeQuery = true)
    List<Object[]> recentAppearancesForRadar(Instant beforeTime);

    @Query(PROJECTION + """
            and m.status = com.alexstudio.ai.match.entity.MatchStatus.FINISHED
            and m.kickoffTime < :beforeTime
            and (m.homeTeamId = :teamId or m.awayTeamId = :teamId)
            """)
    List<MatchResponse> recentForPrompt(Long teamId, Instant beforeTime, Pageable pageable);

    @Query(PROJECTION + """
            and m.status = com.alexstudio.ai.match.entity.MatchStatus.FINISHED
            and m.kickoffTime < :beforeTime
            and ((m.homeTeamId = :homeTeamId and m.awayTeamId = :awayTeamId)
                or (m.homeTeamId = :awayTeamId and m.awayTeamId = :homeTeamId))
            """)
    List<MatchResponse> headToHeadForPrompt(Long homeTeamId, Long awayTeamId, Instant beforeTime, Pageable pageable);

    String HEAD_TO_HEAD = """
            m.status = com.alexstudio.ai.match.entity.MatchStatus.FINISHED
            and m.hidden = false
            and m.kickoffTime < :beforeTime
            and ((m.homeTeamId = :homeTeamId and m.awayTeamId = :awayTeamId)
                or (m.homeTeamId = :awayTeamId and m.awayTeamId = :homeTeamId))
            """;

    @Query(value = PROJECTION + " and " + HEAD_TO_HEAD, countQuery = "select count(m) from Match m where "
            + HEAD_TO_HEAD)
    Page<MatchResponse> headToHead(Long homeTeamId, Long awayTeamId, Instant beforeTime, Pageable pageable);

    @Query("select count(m) from Match m where " + HEAD_TO_HEAD
            + " and ((m.homeTeamId = :homeTeamId and m.homeScore > m.awayScore) or (m.awayTeamId = :homeTeamId and m.awayScore > m.homeScore))")
    long countHomeWins(Long homeTeamId, Long awayTeamId, Instant beforeTime);

    @Query("select count(m) from Match m where " + HEAD_TO_HEAD + " and m.homeScore = m.awayScore")
    long countDraws(Long homeTeamId, Long awayTeamId, Instant beforeTime);
}
