package com.alexstudio.ai.competitionseason.controller;

import com.alexstudio.ai.competitionseason.dto.CompetitionSeasonFilter;
import com.alexstudio.ai.competitionseason.service.CompetitionSeasonService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/competition-seasons")
public class PublicCompetitionSeasonController {
    private final CompetitionSeasonService service;

    public PublicCompetitionSeasonController(CompetitionSeasonService service) {
        this.service = service;
    }

    @GetMapping("/filters")
    public List<CompetitionSeasonFilter> filters(@RequestParam LocalDate date) {
        return service.customerFilters(date);
    }
}
