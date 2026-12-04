package com.metservice.kanban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.metservice.kanban.model.EstimatesProject;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for EstimatesDao.
 *
 * The DAO keeps a project's budget, cost per point and daily costs in a properties file. The daily costs are
 * stored as one string of yyyy-MM-dd cost entries, and the two static methods that convert between that
 * string and a map hold nearly all of the logic, so they are what these tests cover. The input space of each is
 * partitioned as follows:
 *
 *   getCostDailyMap: a null, empty or blank string; one entry and several entries (in date order and out
 *   of it); a trailing semicolon; negative and zero costs; a repeated date; an entry that is malformed (no cost,
 *   no date, no separator, a date that does not exist, a cost that is not a whole number, a date in the wrong
 *   format), which must be skipped without losing the entries around it; and an entry with an extra field;
 *   getCostDailyStr: an empty map, one entry and several entries, zero-padded dates, negative and zero
 *   costs, and a null map;
 *   round trips in both directions, over maps that include the leap day 2012-02-29 and costs that are negative or
 *   zero.
 *
 * The disabled test documents bug KD-01: the separator passed to StringUtils.split is treated as a set of
 * characters, not a regular expression, so a backslash is accepted as a separator as well as a bar.
 *
 * loadProject and storeProjectEstimates are not covered, because they read and write the project's
 * properties file through a KanbanService. Of the instance methods only storeUpdatedFeatures can be
 * reached without one.
 */
class EstimatesDaoTest {

    private static final LocalDate LEAP_DAY = new LocalDate(2012, 2, 29);
    private static final LocalDate MARCH_1_2012 = new LocalDate(2012, 3, 1);
    private static final LocalDate MARCH_4_2013 = new LocalDate(2013, 3, 4);

    static Stream<Map<LocalDate, Integer>> costMaps() {
        return Stream.of(
                new TreeMap<LocalDate, Integer>(),
                new TreeMap<LocalDate, Integer>(Map.of(LEAP_DAY, 150)),
                new TreeMap<LocalDate, Integer>(Map.of(LEAP_DAY, 150, MARCH_1_2012, 250, MARCH_4_2013, 100)),
                new TreeMap<LocalDate, Integer>(Map.of(LEAP_DAY, -50, MARCH_4_2013, 0)));
    }

    @ParameterizedTest(name = "string \"{0}\"")
    @NullAndEmptySource
    void getCostDailyMap_NullOrEmptyString_ReturnsEmptyMap(String costStr) {
        assertThat(EstimatesDao.getCostDailyMap(costStr)).isEmpty();
    }

    @ParameterizedTest(name = "string \"{0}\"")
    @ValueSource(strings = {"   ", ";", ";;", "|"})
    void getCostDailyMap_BlankString_ReturnsEmptyMap(String costStr) {
        assertThat(EstimatesDao.getCostDailyMap(costStr)).isEmpty();
    }

    @Test
    void getCostDailyMap_OneEntry_ReturnsThatEntry() {
        assertThat(EstimatesDao.getCostDailyMap("2012-02-29|150")).containsExactlyEntriesOf(Map.of(LEAP_DAY, 150));
    }

    @Test
    void getCostDailyMap_TrailingSemicolon_IsIgnored() {
        assertThat(EstimatesDao.getCostDailyMap("2012-02-29|150;")).containsExactlyEntriesOf(Map.of(LEAP_DAY, 150));
    }

    @Test
    void getCostDailyMap_SeveralEntriesOutOfOrder_ReturnsAllSortedByDate() {
        Map<LocalDate, Integer> result = EstimatesDao.getCostDailyMap("2013-03-04|100;2012-02-29|150;2012-03-01|250");

        assertThat(result.keySet()).containsExactly(LEAP_DAY, MARCH_1_2012, MARCH_4_2013);
        assertThat(result.values()).containsExactly(150, 250, 100);
    }

    @Test
    void getCostDailyMap_NegativeAndZeroCosts_AreKept() {
        Map<LocalDate, Integer> result = EstimatesDao.getCostDailyMap("2012-02-29|-50;2012-03-01|0");

        assertThat(result)
                .containsEntry(LEAP_DAY, -50)
                .containsEntry(MARCH_1_2012, 0)
                .hasSize(2);
    }

    @Test
    void getCostDailyMap_RepeatedDate_LastEntryWins() {
        assertThat(EstimatesDao.getCostDailyMap("2012-02-29|1;2012-02-29|2"))
                .containsExactlyEntriesOf(Map.of(LEAP_DAY, 2));
    }

    @ParameterizedTest(name = "entry \"{0}\"")
    @ValueSource(
            strings = {
                "bad",
                "2012-02-29|",
                "|150",
                "2013-02-29|10",
                "2012-13-01|10",
                "2012-02-29|abc",
                "2012-02-29|1.5",
                "29/02/2012|150"
            })
    void getCostDailyMap_MalformedEntryBetweenValidOnes_SkipsOnlyThatEntry(String malformed) {
        Map<LocalDate, Integer> result = EstimatesDao.getCostDailyMap("2013-01-01|10;" + malformed + ";2013-01-02|20");

        Map<LocalDate, Integer> expected =
                new TreeMap<LocalDate, Integer>(Map.of(new LocalDate(2013, 1, 1), 10, new LocalDate(2013, 1, 2), 20));
        assertThat(result).containsExactlyEntriesOf(expected);
    }

    @Test
    void getCostDailyMap_EntryWithExtraField_IgnoresTheExtraField() {
        assertThat(EstimatesDao.getCostDailyMap("2012-02-29|10|20")).containsExactlyEntriesOf(Map.of(LEAP_DAY, 10));
    }

    @Test
    void getCostDailyMap_CalledTwice_ReturnsSeparateModifiableMaps() {
        Map<LocalDate, Integer> first = EstimatesDao.getCostDailyMap("2012-02-29|150");
        Map<LocalDate, Integer> second = EstimatesDao.getCostDailyMap("2012-02-29|150");

        first.put(MARCH_1_2012, 1);

        assertThat(second).isNotSameAs(first).hasSize(1);
    }

    @Disabled("documents bug KD-01")
    @Test
    void getCostDailyMap_BackslashInsteadOfBar_SkipsTheEntry() {
        assertThat(EstimatesDao.getCostDailyMap("2012-02-29\\150")).isEmpty();
    }

    @Test
    void getCostDailyStr_EmptyMap_ReturnsEmptyString() {
        assertThat(EstimatesDao.getCostDailyStr(new TreeMap<LocalDate, Integer>()))
                .isEmpty();
    }

    @Test
    void getCostDailyStr_OneEntry_ReturnsDayBarCostSemicolon() {
        assertThat(EstimatesDao.getCostDailyStr(Map.of(LEAP_DAY, 150))).isEqualTo("2012-02-29|150;");
    }

    @Test
    void getCostDailyStr_SeveralEntries_ListsThemInDateOrderWithZeroPaddedDates() {
        Map<LocalDate, Integer> costs =
                new TreeMap<LocalDate, Integer>(Map.of(MARCH_4_2013, 100, LEAP_DAY, 150, MARCH_1_2012, 250));

        assertThat(EstimatesDao.getCostDailyStr(costs)).isEqualTo("2012-02-29|150;2012-03-01|250;2013-03-04|100;");
    }

    @Test
    void getCostDailyStr_NegativeAndZeroCosts_AreWritten() {
        Map<LocalDate, Integer> costs = new TreeMap<LocalDate, Integer>(Map.of(LEAP_DAY, -50, MARCH_4_2013, 0));

        assertThat(EstimatesDao.getCostDailyStr(costs)).isEqualTo("2012-02-29|-50;2013-03-04|0;");
    }

    @Test
    void getCostDailyStr_NullMap_ThrowsNullPointerException() {
        assertThatThrownBy(() -> EstimatesDao.getCostDailyStr(null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("costMaps")
    void getCostDailyStr_ThenGetCostDailyMap_ReturnsOriginalMap(Map<LocalDate, Integer> costs) {
        assertThat(EstimatesDao.getCostDailyMap(EstimatesDao.getCostDailyStr(costs)))
                .isEqualTo(costs);
    }

    @ParameterizedTest(name = "string \"{0}\"")
    @ValueSource(strings = {"", "2012-02-29|150;", "2012-02-29|150;2012-03-01|250;", "2012-02-29|-50;2013-03-04|0;"})
    void getCostDailyMap_ThenGetCostDailyStr_ReturnsOriginalString(String costStr) {
        assertThat(EstimatesDao.getCostDailyStr(EstimatesDao.getCostDailyMap(costStr)))
                .isEqualTo(costStr);
    }

    @Test
    void storeUpdatedFeatures_ProjectWithoutKanbanProject_ThrowsNullPointerException() {
        EstimatesDao dao = new EstimatesDao();
        EstimatesProject project = new EstimatesProject();

        assertThatThrownBy(() -> dao.storeUpdatedFeatures(project)).isInstanceOf(NullPointerException.class);
    }
}
