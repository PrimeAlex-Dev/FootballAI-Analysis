package com.alexstudio.ai;

import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import com.jayway.jsonpath.JsonPath;
import com.alexstudio.ai.match.service.MatchService;
import com.alexstudio.ai.match.service.MatchStatusJob;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, useMainMethod = SpringBootTest.UseMainMethod.ALWAYS, properties = "match.live-update-delay-ms=3600000")
@ActiveProfiles("test")
class MatchApiTests {
    @LocalServerPort
    private int port;
    @Autowired
    private MatchService service;
    @Autowired
    private MatchStatusJob job;
    @Autowired
    private DataSource dataSource;
    @MockitoBean
    private Clock clock;
    private static final Instant NOW = Instant.parse("2035-01-01T00:00:00Z");
    private final List<Integer> matches = new ArrayList<>();
    private int competition, season, link, home, away;
    private String prefix;
    @BeforeEach
    void setup() throws Exception {
        when(clock.instant()).thenReturn(NOW);
        prefix = "Match QA " + UUID.randomUUID();
        home = id(call("POST", "/api/teams",
                "{\"name\":\"" + prefix + " Home\",\"type\":\"CLUB\",\"logo\":\"/home.png\"}"));
        away = id(call("POST", "/api/teams", "{\"name\":\"" + prefix + " Away\",\"type\":\"CLUB\"}"));
        competition = id(call("POST", "/api/competitions", "{\"name\":\"" + prefix + " League\",\"type\":\"LEAGUE\"}"));
        // A dedicated year for this fixture; all records are removed after each test.
        season = id(call("POST", "/api/seasons", "{\"name\":\"2188/2189\"}"));
        link = id(call("POST", "/api/competition-seasons",
                "{\"competitionId\":" + competition + ",\"seasonId\":" + season + "}"));
    }
    @AfterEach
    void cleanup() throws Exception {
        for (int value : matches)
            call("DELETE", "/api/matches/" + value, null);
        call("DELETE", "/api/competition-seasons/" + link, null);
        call("DELETE", "/api/seasons/" + season, null);
        call("DELETE", "/api/competitions/" + competition, null);
        call("DELETE", "/api/teams/" + home, null);
        call("DELETE", "/api/teams/" + away, null);
    }
    @Test
    void crudDefaultFutureAndHistoricalScores() throws Exception {
        String future = body(null, NOW.plusSeconds(60), null, null);
        int match = create(future);
        var response = get(match);
        assertThat(read(response, "$.status")).isEqualTo("SCHEDULED");
        assertThat(read(response, "$.homeScore")).isNull();
        assertThat(read(response, "$.awayScore")).isNull();
        assertThat(read(response, "$.homeTeamName")).isEqualTo(prefix + " Home");
        assertThat(read(response, "$.homeTeamLogo")).isEqualTo("/home.png");
        assertThat(read(response, "$.competitionSeasonName")).isEqualTo(prefix + " League 2188/2189");
        assertThat(call("PUT", "/api/matches/" + match, body("FINISHED", NOW.minusSeconds(60), 0, 0)).statusCode())
                .isEqualTo(200);
        assertThat(read(get(match), "$.homeScore")).isEqualTo(0);
        assertThat(read(get(match), "$.status")).isEqualTo("FINISHED");
        int historical = create(body("FINISHED", NOW.minusSeconds(2 * 86400), 2, 1));
        assertThat(read(get(historical), "$.awayScore")).isEqualTo(1);
        assertThat(call("DELETE", "/api/matches/" + historical, null).statusCode()).isEqualTo(204);
        assertThat(call("GET", "/api/matches/" + historical, null).statusCode()).isEqualTo(404);
        assertThat(call("PUT", "/api/matches/" + historical, future).statusCode()).isEqualTo(404);
        assertThat(call("DELETE", "/api/matches/" + historical, null).statusCode()).isEqualTo(404);
    }
    @Test
    void vietnamOffsetPreservesInstantAndFilters() throws Exception {
        String vietnamTime = "2035-01-01T20:00:00+07:00";
        int match = create(body("SCHEDULED", Instant.parse("2035-01-01T13:00:00Z"), null, null)
                .replace("2035-01-01T13:00:00Z", vietnamTime));
        String result = (String) read(get(match), "$.kickoffTime");
        assertThat(result).endsWith("+07:00");
        assertThat(result).startsWith("2035-01-01T20:00:00");
        assertThat(Instant.parse(result)).isEqualTo(Instant.parse("2035-01-01T13:00:00Z"));
        assertThat(total(
                "competitionSeasonId=" + link + "&from=2035-01-01T20:00:00%2B07:00&to=2035-01-01T20:00:00%2B07:00"))
                .isEqualTo(1);
        assertThat(total("competitionSeasonId=" + link + "&from=2035-01-01T13:00:00Z&to=2035-01-01T13:00:00Z"))
                .isEqualTo(1);
    }
    @Test
    void automaticLiveIsConditionalRepeatableAndUsesLatestKickoff() throws Exception {
        int due = create(body("SCHEDULED", NOW.plusSeconds(1), null, null));
        int moved = create(body("SCHEDULED", NOW.plusSeconds(86401), null, null));
        call("PUT", "/api/matches/" + moved, body("SCHEDULED", NOW.plusSeconds(2 * 86400), null, null));
        int live = create(body("LIVE", NOW.minusSeconds(86400), null, null));
        int finished = create(body("FINISHED", NOW.minusSeconds(2 * 86400), 0, 0));
        int postponed = create(body("POSTPONED", NOW.minusSeconds(3 * 86400), null, null));
        int cancelled = create(body("CANCELLED", NOW.minusSeconds(4 * 86400), null, null));
        int past = create(body("SCHEDULED", NOW.minusSeconds(5 * 86400), 7, 8));
        assertThat(read(get(past), "$.status")).isEqualTo("LIVE");
        assertThat(read(get(past), "$.homeScore")).isNull();
        service.promoteDue();
        assertThat(service.promoteDue()).isZero();
        when(clock.instant()).thenReturn(NOW.plusSeconds(1));
        job.run();
        assertThat(read(get(due), "$.status")).isEqualTo("LIVE");
        assertThat(read(get(due), "$.homeScore")).isNull();
        assertThat(read(get(due), "$.awayScore")).isNull();
        assertThat(service.promoteDue()).isZero();
        assertThat(read(get(moved), "$.status")).isEqualTo("SCHEDULED");
        assertThat(read(get(live), "$.status")).isEqualTo("LIVE");
        assertThat(read(get(finished), "$.status")).isEqualTo("FINISHED");
        assertThat(read(get(postponed), "$.status")).isEqualTo("POSTPONED");
        assertThat(read(get(cancelled), "$.status")).isEqualTo("CANCELLED");
        assertThat(call("PUT", "/api/matches/" + moved, body("SCHEDULED", NOW.minusSeconds(6 * 86400), null, null))
                .statusCode()).isEqualTo(200);
        assertThat(read(get(moved), "$.status")).isEqualTo("LIVE");
    }
    @Test
    void statusScoreRulesAndInputValidation() throws Exception {
        int live = create(body("LIVE", NOW, null, null));
        assertThat(call("PUT", "/api/matches/" + live, body(null, NOW, null, null)).statusCode()).isEqualTo(400);
        assertThat(call("PUT", "/api/matches/" + live, body("LIVE", NOW, 1, 0)).statusCode()).isEqualTo(200);
        for (String status : List.of("SCHEDULED", "POSTPONED", "CANCELLED")) {
            var result = call("PUT", "/api/matches/" + live, body(status, NOW.plusSeconds(60), 3, 2));
            assertThat(result.statusCode()).isEqualTo(200);
            assertThat(read(result, "$.homeScore")).isNull();
            assertThat(read(result, "$.awayScore")).isNull();
        }
        for (String invalid : List.of(body("LIVE", NOW, 1, null), body("FINISHED", NOW, null, null),
                body("LIVE", NOW, -1, 0), body("UNKNOWN", NOW, null, null),
                body("LIVE", NOW, null, null).replace("\"homeScore\":null", "\"homeScore\":1.5")
                        .replace("\"awayScore\":null", "\"awayScore\":0"),
                body("LIVE", NOW, null, null).replace("\"homeScore\":null", "\"homeScore\":2147483648"),
                body("SCHEDULED", NOW, null, null).replace("\"awayTeamId\":" + away, "\"awayTeamId\":" + home),
                body("SCHEDULED", NOW, null, null).replace("\"kickoffTime\":\"" + NOW + "\"", "\"kickoffTime\":null"),
                "{}")) {
            assertThat(call("POST", "/api/matches", invalid).statusCode()).as(invalid).isEqualTo(400);
        }
        for (String path : List.of("/api/matches/0", "/api/matches?page=-1", "/api/matches?size=0",
                "/api/matches?size=101", "/api/matches?teamId=0", "/api/matches?status=OTHER",
                "/api/matches?direction=OTHER", "/api/matches?from=bad",
                "/api/matches?from=2036-01-01T00:00:00Z&to=2035-01-01T00:00:00Z"))
            assertThat(call("GET", path, null).statusCode()).as(path).isEqualTo(400);
        assertThat(call("POST", "/api/matches",
                body("LIVE", NOW, null, null).replace("\"homeTeamId\":" + home, "\"homeTeamId\":999999999"))
                .statusCode()).isEqualTo(404);
        assertThat(call("POST", "/api/matches", body("LIVE", NOW, null, null).replace("\"competitionSeasonId\":" + link,
                "\"competitionSeasonId\":999999999")).statusCode()).isEqualTo(404);
    }
    @Test
    void rejectsSamePairOnVietnamDateRegardlessOfSideTimeCompetitionOrStatus() throws Exception {
        int otherCompetition = id(
                call("POST", "/api/competitions", "{\"name\":\"" + prefix + " Cup\",\"type\":\"CUP\"}"));
        int otherLink = id(call("POST", "/api/competition-seasons",
                "{\"competitionId\":" + otherCompetition + ",\"seasonId\":" + season + "}"));
        try {
            Instant kickoff = Instant.parse("2035-02-01T13:00:00Z");
            int existing = create(body("POSTPONED", kickoff, null, null));
            String reversed = body("CANCELLED", kickoff.plusSeconds(3600), null, null)
                    .replace("\"homeTeamId\":" + home + ",\"awayTeamId\":" + away,
                            "\"homeTeamId\":" + away + ",\"awayTeamId\":" + home)
                    .replace("\"competitionSeasonId\":" + link, "\"competitionSeasonId\":" + otherLink);
            var rejected = call("POST", "/api/matches", reversed);
            assertThat(rejected.statusCode()).isEqualTo(409);
            assertThat((String) read(rejected, "$.detail")).contains("ID: " + existing);
            assertThat(call("PUT", "/api/matches/" + existing, body("CANCELLED", kickoff, null, null)).statusCode())
                    .isEqualTo(200);
            assertThat(call("PATCH", "/api/matches/" + existing + "/visibility", "{\"hidden\":true}").statusCode())
                    .isEqualTo(200);
            assertThat(call("POST", "/api/matches", reversed).statusCode()).isEqualTo(409);
            int nextDay = create(body("SCHEDULED", kickoff.plusSeconds(86400), null, null));
            assertThat(get(nextDay).statusCode()).isEqualTo(200);
        } finally {
            call("DELETE", "/api/competition-seasons/" + otherLink, null);
            call("DELETE", "/api/competitions/" + otherCompetition, null);
        }
    }
    @Test
    void updateRejectsAnotherMatchButAllowsSameMatchAndDifferentPair() throws Exception {
        int third = id(call("POST", "/api/teams", "{\"name\":\"" + prefix + " Third\",\"type\":\"CLUB\"}"));
        try {
            int first = create(body("FINISHED", NOW.minusSeconds(86400), 1, 0));
            int second = create(body("SCHEDULED", NOW.plusSeconds(86400), null, null));
            assertThat(call("PUT", "/api/matches/" + first,
                    body("FINISHED", NOW.minusSeconds(86400).plusSeconds(3600), 2, 0)).statusCode()).isEqualTo(200);
            var rejected = call("PUT", "/api/matches/" + second,
                    body("SCHEDULED", NOW.minusSeconds(86400), null, null));
            assertThat(rejected.statusCode()).isEqualTo(409);
            assertThat((String) read(rejected, "$.detail")).contains("ID: " + first);
            assertThat(read(get(second), "$.kickoffTime")).isNotNull();
            String differentPair = body("SCHEDULED", NOW.minusSeconds(86400), null, null)
                    .replace("\"awayTeamId\":" + away, "\"awayTeamId\":" + third);
            assertThat(call("PUT", "/api/matches/" + second, differentPair).statusCode()).isEqualTo(200);
        } finally {
            for (int value : matches)
                call("DELETE", "/api/matches/" + value, null);
            matches.clear();
            call("DELETE", "/api/teams/" + third, null);
        }
    }
    @Test
    void vietnamMidnightAndDatabaseIndexEnforceThePairRule() throws Exception {
        Instant beforeMidnight = Instant.parse("2034-12-31T16:59:59Z");
        Instant afterMidnight = Instant.parse("2034-12-31T17:00:00Z");
        create(body("FINISHED", beforeMidnight, 1, 0));
        int nextDay = create(body("FINISHED", afterMidnight, 0, 1));
        assertThat(call("POST", "/api/matches", body("FINISHED", afterMidnight.plusSeconds(1), 2, 0)).statusCode())
                .isEqualTo(409);
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            assertThatThrownBy(() -> statement.executeUpdate("INSERT INTO matches "
                    + "(competition_season_id,home_team_id,away_team_id,kickoff_time,status) VALUES (" + link + ","
                    + away + "," + home + ",'2034-12-31T18:00:00Z','LIVE')")).isInstanceOf(java.sql.SQLException.class)
                    .hasMessageContaining("uq_matches_pair_vietnam_day");
        }
        assertThat(get(nextDay).statusCode()).isEqualTo(200);
    }
    @Test
    void searchFiltersSortingAndPagination() throws Exception {
        int earlier = create(body("FINISHED", NOW.minusSeconds(2 * 86400), 1, 0));
        int later = create(body("FINISHED", NOW.minusSeconds(86400), 0, 0));
        int tie = create(body("FINISHED", NOW, 0, 2));
        int reverse = create(body("FINISHED", NOW.minusSeconds(3 * 86400), 1, 2).replace(
                "\"homeTeamId\":" + home + ",\"awayTeamId\":" + away,
                "\"homeTeamId\":" + away + ",\"awayTeamId\":" + home));
        String path = "/api/matches?competitionSeasonId=" + link + "&teamId=" + home + "&status=FINISHED&from="
                + NOW.minusSeconds(2 * 86400) + "&to=" + NOW + "&size=1";
        var page = call("GET", path, null);
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(read(page, "$.page.totalElements")).isEqualTo(3);
        assertThat(read(page, "$.content[0].id")).isEqualTo(tie);
        assertThat(read(call("GET", path + "&page=1", null), "$.content[0].id")).isEqualTo(later);
        assertThat(read(call("GET", path + "&direction=ASC", null), "$.content[0].id")).isEqualTo(earlier);
        assertThat(total("competitionSeasonId=" + link + "&name=HOME")).isEqualTo(4);
        assertThat(total("competitionSeasonId=" + link + "&name=away")).isEqualTo(4);
        assertThat(total("competitionSeasonId=" + link + "&homeTeamId=" + home)).isEqualTo(3);
        assertThat(total("competitionSeasonId=" + link + "&awayTeamId=" + home)).isEqualTo(1);
        assertThat(total("competitionSeasonId=" + link + "&teamId=" + home)).isEqualTo(4);
        assertThat(total("competitionSeasonId=" + link + "&status=LIVE")).isZero();
        assertThat(total("name=%25")).isZero();
        assertThat(total("name=not-a-team-" + UUID.randomUUID())).isZero();
    }
    @Test
    void recentFormAndHeadToHeadUseFinishedHistoryBeforeKickoff() throws Exception {
        int target = create(body("SCHEDULED", NOW.plusSeconds(600), null, null));
        int homeWin = create(body("FINISHED", NOW.minusSeconds(86400), 2, 1));
        int draw = create(body("FINISHED", NOW.minusSeconds(2 * 86400), 0, 0));
        int awayWin = create(body("FINISHED", NOW.minusSeconds(3 * 86400), 1, 3).replace(
                "\"homeTeamId\":" + home + ",\"awayTeamId\":" + away,
                "\"homeTeamId\":" + away + ",\"awayTeamId\":" + home));
        create(body("LIVE", NOW.minusSeconds(4 * 86400), 2, 0));
        create(body("FINISHED", NOW.plusSeconds(86400), 5, 0));
        String formPath = "/api/matches/" + target + "/recent-form";
        var form = call("GET", formPath, null);
        assertThat(form.statusCode()).withFailMessage(form.body()).isEqualTo(200);
        assertThat(read(form, "$.home.length()")).isEqualTo(3);
        assertThat(read(form, "$.home[0].match.id")).isEqualTo(homeWin);
        assertThat(read(form, "$.home[0].outcome")).isEqualTo("W");
        assertThat(read(form, "$.home[1].outcome")).isEqualTo("D");
        assertThat(read(form, "$.home[2].outcome")).isEqualTo("W");
        assertThat(read(form, "$.away[0].outcome")).isEqualTo("L");
        assertThat(read(form, "$.away[2].outcome")).isEqualTo("L");
        String h2hPath = "/api/matches/" + target + "/head-to-head?size=2";
        var first = call("GET", h2hPath, null);
        assertThat(first.statusCode()).withFailMessage(first.body()).isEqualTo(200);
        assertThat(read(first, "$.matches.page.totalElements")).isEqualTo(3);
        assertThat(read(first, "$.homeWins")).isEqualTo(2);
        assertThat(read(first, "$.draws")).isEqualTo(1);
        assertThat(read(first, "$.awayWins")).isEqualTo(0);
        assertThat(read(first, "$.matches.content[0].id")).isEqualTo(homeWin);
        assertThat(read(first, "$.matches.content[1].id")).isEqualTo(draw);
        assertThat(read(call("GET", h2hPath + "&page=1", null), "$.matches.content[0].id")).isEqualTo(awayWin);
        assertThat(call("GET", h2hPath + "&page=-1", null).statusCode()).isEqualTo(400);
        assertThat(call("GET", "/api/matches/999999999/recent-form", null).statusCode()).isEqualTo(404);
    }
    @Test
    void hiddenMatchDisappearsFromPublicPagesAndAllLaterHistory() throws Exception {
        int third = id(call("POST", "/api/teams", "{\"name\":\"" + prefix + " Third\",\"type\":\"CLUB\"}"));
        try {
            int historical = create(body("FINISHED", NOW.minusSeconds(3 * 86400), 2, 1));
            int laterSamePair = create(body("SCHEDULED", NOW.minusSeconds(2 * 86400), null, null));
            int laterDifferentPair = create(body("SCHEDULED", NOW.minusSeconds(86400), null, null)
                    .replace("\"awayTeamId\":" + away, "\"awayTeamId\":" + third));
            assertThat(read(call("GET", "/api/public/matches/" + laterSamePair + "/head-to-head", null),
                    "$.matches.page.totalElements")).isEqualTo(1);
            assertThat(read(call("GET", "/api/public/matches/" + laterDifferentPair + "/recent-form", null),
                    "$.home.length()")).isEqualTo(1);
            var hidden = call("PATCH", "/api/matches/" + historical + "/visibility", "{\"hidden\":true}");
            assertThat(hidden.statusCode()).withFailMessage(hidden.body()).isEqualTo(200);
            assertThat(read(hidden, "$.hidden")).isEqualTo(true);
            assertThat(call("GET", "/api/public/matches/" + historical, null).statusCode()).isEqualTo(404);
            assertThat(
                    read(call("GET", "/api/public/matches?competitionSeasonId=" + link, null), "$.page.totalElements"))
                    .isEqualTo(2);
            assertThat(read(call("GET", "/api/matches?competitionSeasonId=" + link + "&hidden=true", null),
                    "$.page.totalElements")).isEqualTo(1);
            assertThat(read(call("GET", "/api/public/matches/" + laterSamePair + "/head-to-head", null),
                    "$.matches.page.totalElements")).isEqualTo(0);
            assertThat(read(call("GET", "/api/public/matches/" + laterDifferentPair + "/recent-form", null),
                    "$.home.length()")).isEqualTo(0);
            assertThat(call("GET", "/api/public/matches/" + historical + "/recent-form", null).statusCode())
                    .isEqualTo(404);
            assertThat(call("PUT", "/api/matches/" + historical, body("FINISHED", NOW.minusSeconds(3 * 86400), 3, 1))
                    .statusCode()).isEqualTo(200);
            assertThat(read(get(historical), "$.hidden")).isEqualTo(true);
            assertThat(call("PATCH", "/api/matches/" + historical + "/visibility", "{}").statusCode()).isEqualTo(400);
            assertThat(call("PATCH", "/api/matches/" + historical + "/visibility", "{\"hidden\":false}").statusCode())
                    .isEqualTo(200);
            assertThat(call("GET", "/api/public/matches/" + historical, null).statusCode()).isEqualTo(200);
        } finally {
            for (int value : matches)
                call("DELETE", "/api/matches/" + value, null);
            matches.clear();
            call("DELETE", "/api/teams/" + third, null);
        }
    }
    @Test
    void analysisPromptUsesFiveLatestMatchesBothStatSidesAndHiddenHistoryWithoutWriting() throws Exception {
        int target = create(body("SCHEDULED", NOW.plusSeconds(86400), null, null));
        create(body("FINISHED", NOW.minusSeconds(86400), 0, 0));
        int awayFixture = create(body("FINISHED", NOW.minusSeconds(2 * 86400), 2, 1).replace(
                "\"homeTeamId\":" + home + ",\"awayTeamId\":" + away,
                "\"homeTeamId\":" + away + ",\"awayTeamId\":" + home));
        create(body("FINISHED", NOW.minusSeconds(3 * 86400), 3, 1));
        for (int index = 4; index <= 6; index++)
            create(body("FINISHED", NOW.minusSeconds(index * 86400L), 1, 0));
        create(body("LIVE", NOW.minusSeconds(7 * 86400), 2, 0));
        create(body("FINISHED", NOW.plusSeconds(2 * 86400), 4, 0));
        assertThat(call("PATCH", "/api/matches/" + awayFixture + "/visibility", "{\"hidden\":true}").statusCode())
                .isEqualTo(200);
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate(
                    "insert into match_statistics(match_id,created_at,updated_at,home_shots,away_shots,home_xg,away_xg) values ("
                            + awayFixture + ",now(),now(),0,7,0.00,1.25)");
        }
        try {
            var exported = call("GET", "/api/matches/" + target + "/analysis-prompt", null);
            assertThat(exported.statusCode()).withFailMessage(exported.body()).isEqualTo(200);
            assertThat(read(exported, "$.homeRecentCount")).isEqualTo(5);
            assertThat(read(exported, "$.awayRecentCount")).isEqualTo(5);
            assertThat(read(exported, "$.homeMatchesWithStatistics")).isEqualTo(1);
            assertThat(read(exported, "$.awayMatchesWithStatistics")).isEqualTo(1);
            String prompt = JsonPath.read(exported.body(), "$.prompt");
            assertThat(prompt).startsWith("# OddAI — MASTER PROMPT V2.0");
            assertThat(prompt).contains("# 10. QUY TẮC VIẾT BÀI NHẬN ĐỊNH — BẮT BUỘC",
                    "# DỮ LIỆU TRẬN ĐẤU TỪ HỆ THỐNG OddAI", "# ODDS THỦ CÔNG — NẾU CÓ",
                    "BẮT ĐẦU NGHIÊN CỨU VÀ VIẾT BÀI NHẬN ĐỊNH CHUYÊN SÂU");
            assertThat(prompt).doesNotContain("Kết nối dữ liệu từ hệ thống cung cấp vô đây", "MASTER PROMPT V1.0");
            assertThat(prompt.indexOf("# DỮ LIỆU TRẬN ĐẤU TỪ HỆ THỐNG OddAI"))
                    .isLessThan(prompt.indexOf("PHẦN 1 — THÔNG TIN TRẬN ĐẤU"));
            assertThat(prompt.indexOf("PHẦN 5 — TÌNH TRẠNG DỮ LIỆU"))
                    .isLessThan(prompt.indexOf("# ODDS THỦ CÔNG — NẾU CÓ"));
            assertThat(prompt).contains("PHẦN 1", "PHẦN 5", prefix + " League 2188/2189",
                    prefix + " Away 2–1 " + prefix + " Home", "Thống kê " + prefix + " Away: Sút 0; xG 0.00",
                    "Thống kê " + prefix + " Home: Sút 7; xG 1.25", "Chưa có Match Statistics.",
                    "Phong độ (mới nhất → cũ nhất): D-L-W-W-W");
            assertThat(prompt).doesNotContain("Match QA invalid", "Phạt góc 0", "fouls");
            assertThat(prompt.indexOf("0–0")).isLessThan(prompt.indexOf("2–1"));
            assertThat(call("GET", "/api/matches/999999999/analysis-prompt", null).statusCode()).isEqualTo(404);
            assertThat(read(get(target), "$.status")).isEqualTo("SCHEDULED");
            assertThat(call("GET", "/api/matches/" + target + "/analysis-prompt", null).body())
                    .isEqualTo(exported.body());
            assertThat(call("PATCH", "/api/matches/" + target + "/visibility", "{\"hidden\":true}").statusCode())
                    .isEqualTo(200);
            assertThat(call("GET", "/api/matches/" + target + "/analysis-prompt", null).body())
                    .isEqualTo(exported.body());
        } finally {
            try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                statement.executeUpdate("delete from match_statistics where match_id=" + awayFixture);
            }
        }
    }
    @Test
    void analysisPromptReportsEmptyHistory() throws Exception {
        int target = create(body("SCHEDULED", NOW.plusSeconds(86400), null, null));
        var response = call("GET", "/api/matches/" + target + "/analysis-prompt", null);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200);
        assertThat(read(response, "$.homeRecentCount")).isEqualTo(0);
        assertThat(read(response, "$.awayRecentCount")).isEqualTo(0);
        String prompt = JsonPath.read(response.body(), "$.prompt");
        assertThat(prompt).contains("Hệ thống OddAI chưa có dữ liệu.", "Không có dữ liệu đối đầu trước trận mục tiêu.",
                "0/5 trận lịch sử; 0/0 trận có Match Statistics.");
    }
    @Test
    void recentFormKeepsOnlyTenNewestMatches() throws Exception {
        int target = create(body("SCHEDULED", NOW.plusSeconds(600), null, null));
        int newest = 0;
        for (int index = 0; index < 12; index++)
            newest = create(body("FINISHED", NOW.minusSeconds(86400L * (12 - index)), 1, 0));
        var response = call("GET", "/api/matches/" + target + "/recent-form", null);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200);
        assertThat(read(response, "$.home.length()")).isEqualTo(10);
        assertThat(read(response, "$.away.length()")).isEqualTo(10);
        assertThat(read(response, "$.home[0].match.id")).isEqualTo(newest);
    }
    @Test
    void foreignKeysAndChecksProtectData() throws Exception {
        int match = create(body("FINISHED", NOW, 0, 0));
        assertThat(call("DELETE", "/api/teams/" + home, null).statusCode()).isEqualTo(409);
        assertThat(call("DELETE", "/api/teams/" + away, null).statusCode()).isEqualTo(409);
        assertThat(call("DELETE", "/api/competition-seasons/" + link, null).statusCode()).isEqualTo(409);
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            String base = "INSERT INTO matches(competition_season_id,home_team_id,away_team_id,kickoff_time,status,home_score,away_score) VALUES (";
            for (String values : List.of(link + "," + home + "," + home + ",now(),'LIVE',null,null",
                    link + "," + home + "," + away + ",now(),'FINISHED',null,null",
                    link + "," + home + "," + away + ",now(),'LIVE',1,null",
                    link + "," + home + "," + away + ",now(),'LIVE',-1,0",
                    link + "," + home + "," + away + ",now(),'SCHEDULED',0,0",
                    "999999999," + home + "," + away + ",now(),'LIVE',null,null",
                    link + ",999999999," + away + ",now(),'LIVE',null,null")) {
                assertThatThrownBy(() -> statement.executeUpdate(base + values + ")"))
                        .isInstanceOf(java.sql.SQLException.class);
            }
        }
        assertThat(read(get(match), "$.homeScore")).isEqualTo(0);
    }
    private int total(String query) throws Exception {
        var response = call("GET", "/api/matches?" + query, null);
        assertThat(response.statusCode()).isEqualTo(200);
        return JsonPath.read(response.body(), "$.page.totalElements");
    }
    private int create(String body) throws Exception {
        int id = id(call("POST", "/api/matches", body));
        matches.add(id);
        return id;
    }
    private String body(String status, Instant kickoff, Integer homeScore, Integer awayScore) {
        return "{\"competitionSeasonId\":" + link + ",\"homeTeamId\":" + home + ",\"awayTeamId\":" + away
                + ",\"kickoffTime\":\"" + kickoff + "\",\"status\":" + (status == null ? "null" : "\"" + status + "\"")
                + ",\"homeScore\":" + homeScore + ",\"awayScore\":" + awayScore + ",\"round\":\" Round 1 \"}";
    }
    private HttpResponse<String> get(int id) throws Exception {
        return call("GET", "/api/matches/" + id, null);
    }
    private Object read(HttpResponse<String> response, String path) {
        return JsonPath.read(response.body(), path);
    }
    private int id(HttpResponse<String> response) {
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(201);
        return JsonPath.read(response.body(), "$.id");
    }
    private HttpResponse<String> call(String method, String path, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Authorization", TestAuth.bearer(port));
        if (body == null)
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        else
            builder.header("Content-Type", "application/json").method(method,
                    HttpRequest.BodyPublishers.ofString(body));
        try (var client = HttpClient.newHttpClient()) {
            return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
