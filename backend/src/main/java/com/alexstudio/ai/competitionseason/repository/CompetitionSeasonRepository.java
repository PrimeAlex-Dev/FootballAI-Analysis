package com.alexstudio.ai.competitionseason.repository;

import com.alexstudio.ai.competitionseason.entity.CompetitionSeason;
import com.alexstudio.ai.competitionseason.dto.CompetitionSeasonFilter;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CompetitionSeasonRepository
        extends
            JpaRepository<CompetitionSeason, Long>,
            JpaSpecificationExecutor<CompetitionSeason> {
    boolean existsByCompetition_Id(Long competitionId);
    boolean existsBySeason_Id(Long seasonId);
    boolean existsByCompetition_IdAndSeason_Id(Long competitionId, Long seasonId);
    Optional<CompetitionSeason> findByCompetition_IdAndSeason_Id(Long competitionId, Long seasonId);

    @Query("select new com.alexstudio.ai.competitionseason.dto.CompetitionSeasonFilter(cs.id, concat(c.name, ' ', s.name)) "
            + "from CompetitionSeason cs join cs.competition c join cs.season s "
            + "where exists (select m.id from Match m where m.competitionSeasonId = cs.id and m.hidden = false "
            + "and m.kickoffTime >= :fromTime and m.kickoffTime < :toTime) " + "order by c.name, s.name, cs.id")
    List<CompetitionSeasonFilter> filtersWithPublicMatches(Instant fromTime, Instant toTime);

    @Override
    @EntityGraph(attributePaths = {"competition", "season"})
    Page<CompetitionSeason> findAll(org.springframework.data.jpa.domain.Specification<CompetitionSeason> spec,
            Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"competition", "season"})
    java.util.Optional<CompetitionSeason> findById(Long id);
}
