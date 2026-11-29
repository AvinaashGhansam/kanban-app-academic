package com.metservice.kanban.csv;

import static com.metservice.kanban.csv.CsvConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.util.stream.Stream;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for DefaultWorkItemParser.
 *
 * The parser has one method, parseWorkItem, which copies each CSV column into the matching field of a new
 * work item. Every test builds a row from column-name and cell pairs, so a column that is not in the row is a missing
 * column. The tests are selected as follows:
 *
 *
 *   each field is parsed from its own column, and a row with no columns gives every field its default;
 *   the three flags (excluded, stopped, must have) are each set alone, to catch a column wired to the wrong
 *   field;
 *   the backwards-compatibility decision {@code averageCaseEstimate == default && size != default} is covered for
 *   every combination of its two clauses: estimate missing with size set (size is used), both set, estimate set
 *   with size missing, and both missing. An estimate of 0 and a size of 0 are covered as well;
 *   the colour falls back to white when its cell is empty or its column is missing, and a malformed colour is
 *   rejected;
 *   dates are read from the columns named after the phases of the parser's type: none, some or all of them
 *   present, an empty cell, an invalid date, and a column that is not a phase;
 *   a non-numeric cell in any integer column is rejected.
 *
 * The disabled tests document bug CR-01: an empty cell in an integer column throws instead of giving the default,
 * so a row whose estimate cell is empty cannot fall back to the old size either.
 */
class DefaultWorkItemParserTest {

    private static final String BACKLOG = "Backlog";
    private static final String IN_PROGRESS = "In Progress";
    private static final String COMPLETED = "Completed";

    private static final String ALPHA = "alpha";

    private final WorkItemType type = new WorkItemType(BACKLOG, IN_PROGRESS, COMPLETED);
    private final DefaultWorkItemParser parser = new DefaultWorkItemParser(type);

    static Stream<String> integerColumns() {
        return Stream.of(
                ID_COLUMN_NAME,
                PARENT_ID_COLUMN_NAME,
                AVERAGE_CASE_ESIMATE,
                SIZE_COLUMN_NAME,
                IMPORTANCE_COLUMN_NAME,
                WORST_CASE_ESIMATE);
    }

    /** Parses a row given as alternating column names and cells, e.g. {@code parse(ID_COLUMN_NAME, "7")}. */
    private WorkItem parse(String... namesAndCells) {
        return parse(parser, namesAndCells);
    }

    private static WorkItem parse(DefaultWorkItemParser itemParser, String... namesAndCells) {
        int columnCount = namesAndCells.length / 2;
        String[] names = new String[columnCount];
        String[] cells = new String[columnCount];
        for (int i = 0; i < columnCount; i++) {
            names[i] = namesAndCells[2 * i];
            cells[i] = namesAndCells[2 * i + 1];
        }
        return itemParser.parseWorkItem(new CsvColumnNames(names), cells);
    }

    @Test
    void parseWorkItem_AnyRow_ReturnsItemOfParserType() {
        assertThat(parse(ID_COLUMN_NAME, "7").getType()).isSameAs(type);
    }

    @Test
    void parseWorkItem_FullRow_SetsEveryField() {
        WorkItem item = parse(
                ID_COLUMN_NAME, "7",
                PARENT_ID_COLUMN_NAME, "3",
                NAME_COLUMN_NAME, "Story seven",
                AVERAGE_CASE_ESIMATE, "5",
                WORST_CASE_ESIMATE, "9",
                IMPORTANCE_COLUMN_NAME, "2",
                NOTES_COLUMN_NAME, "some notes",
                EXCLUDED_COLUMN_NAME, "true",
                STOPPED_COLUMN_NAME, "true",
                COLOR_COLUMN_NAME, "00FF00",
                MUST_HAVE, "true",
                WORK_STREAMS, ALPHA,
                BACKLOG, "2012-02-29",
                IN_PROGRESS, "2012-03-01",
                COMPLETED, "2013-03-04");

        assertThat(item.getId()).isEqualTo(7);
        assertThat(item.getParentId()).isEqualTo(3);
        assertThat(item.getName()).isEqualTo("Story seven");
        assertThat(item.getAverageCaseEstimate()).isEqualTo(5);
        assertThat(item.getWorstCaseEstimate()).isEqualTo(9);
        assertThat(item.getImportance()).isEqualTo(2);
        assertThat(item.getNotes()).isEqualTo("some notes");
        assertThat(item.isExcluded()).isTrue();
        assertThat(item.isBlocked()).isTrue();
        assertThat(item.getColour().toString()).isEqualTo("#00FF00");
        assertThat(item.isMustHave()).isTrue();
        assertThat(item.getWorkStreams()).containsExactly(ALPHA);
        assertThat(item.getDate(BACKLOG)).isEqualTo(new LocalDate(2012, 2, 29));
        assertThat(item.getDate(IN_PROGRESS)).isEqualTo(new LocalDate(2012, 3, 1));
        assertThat(item.getDate(COMPLETED)).isEqualTo(new LocalDate(2013, 3, 4));
    }

    @Test
    void parseWorkItem_NoColumns_ReturnsItemWithDefaults() {
        WorkItem item = parse();

        assertThat(item.getId()).isZero();
        assertThat(item.getParentId()).isZero();
        assertThat(item.getName()).isNullOrEmpty();
        assertThat(item.getNotes()).isNullOrEmpty();
        assertThat(item.getAverageCaseEstimate()).isZero();
        assertThat(item.getWorstCaseEstimate()).isZero();
        assertThat(item.getImportance()).isZero();
        assertThat(item.isExcluded()).isFalse();
        assertThat(item.isBlocked()).isFalse();
        assertThat(item.isMustHave()).isFalse();
        assertThat(item.getColour().toString()).isEqualToIgnoringCase("#FFFFFF");
        assertThat(item.getWorkStreams()).isEmpty();
        assertThat(item.getDate(BACKLOG)).isNull();
        assertThat(item.getDate(IN_PROGRESS)).isNull();
        assertThat(item.getDate(COMPLETED)).isNull();
    }

    @Test
    void parseWorkItem_IdAndParentIdColumns_SetsIdAndParentId() {
        WorkItem item = parse(ID_COLUMN_NAME, "7", PARENT_ID_COLUMN_NAME, "3");

        assertThat(item.getId()).isEqualTo(7);
        assertThat(item.getParentId()).isEqualTo(3);
    }

    @Test
    void parseWorkItem_NameColumn_SetsName() {
        assertThat(parse(NAME_COLUMN_NAME, "Story seven").getName()).isEqualTo("Story seven");
    }

    @Test
    void parseWorkItem_NotesColumn_SetsNotes() {
        assertThat(parse(NOTES_COLUMN_NAME, "some notes").getNotes()).isEqualTo("some notes");
    }

    @Test
    void parseWorkItem_ImportanceColumn_SetsImportance() {
        assertThat(parse(IMPORTANCE_COLUMN_NAME, "2").getImportance()).isEqualTo(2);
    }

    @Test
    void parseWorkItem_WorstCaseEstimateColumn_SetsWorstCaseEstimate() {
        assertThat(parse(WORST_CASE_ESIMATE, "9").getWorstCaseEstimate()).isEqualTo(9);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateColumn_SetsAverageCaseEstimate() {
        assertThat(parse(AVERAGE_CASE_ESIMATE, "3").getAverageCaseEstimate()).isEqualTo(3);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateMissingAndSizeSet_UsesSize() {
        assertThat(parse(SIZE_COLUMN_NAME, "5").getAverageCaseEstimate()).isEqualTo(5);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateAndSizeSet_UsesAverageCaseEstimate() {
        WorkItem item = parse(AVERAGE_CASE_ESIMATE, "3", SIZE_COLUMN_NAME, "5");

        assertThat(item.getAverageCaseEstimate()).isEqualTo(3);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateSetAndSizeMissing_UsesAverageCaseEstimate() {
        assertThat(parse(AVERAGE_CASE_ESIMATE, "3").getAverageCaseEstimate()).isEqualTo(3);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateAndSizeMissing_AverageCaseEstimateIsZero() {
        assertThat(parse(ID_COLUMN_NAME, "7").getAverageCaseEstimate()).isZero();
    }

    @Test
    void parseWorkItem_AverageCaseEstimateZeroAndSizeSet_UsesSize() {
        WorkItem item = parse(AVERAGE_CASE_ESIMATE, "0", SIZE_COLUMN_NAME, "5");

        assertThat(item.getAverageCaseEstimate()).isEqualTo(5);
    }

    @Test
    void parseWorkItem_AverageCaseEstimateMissingAndSizeZero_AverageCaseEstimateIsZero() {
        assertThat(parse(SIZE_COLUMN_NAME, "0").getAverageCaseEstimate()).isZero();
    }

    @Test
    void parseWorkItem_SizeSetAndWorstCaseEstimateMissing_WorstCaseEstimateIsZero() {
        assertThat(parse(SIZE_COLUMN_NAME, "5").getWorstCaseEstimate()).isZero();
    }

    @Disabled("documents bug CR-01")
    @Test
    void parseWorkItem_EmptyAverageCaseEstimateCellAndSizeSet_UsesSize() {
        WorkItem item = parse(AVERAGE_CASE_ESIMATE, "", SIZE_COLUMN_NAME, "5");

        assertThat(item.getAverageCaseEstimate()).isEqualTo(5);
    }

    @Disabled("documents bug CR-01")
    @Test
    void parseWorkItem_EmptyImportanceCell_ImportanceIsDefault() {
        assertThat(parse(IMPORTANCE_COLUMN_NAME, "").getImportance()).isEqualTo(CsvRow.INTEGER_DEFAULT);
    }

    @ParameterizedTest(name = "column \"{0}\"")
    @MethodSource("integerColumns")
    void parseWorkItem_NonNumericIntegerColumn_ThrowsNumberFormatException(String columnName) {
        assertThatThrownBy(() -> parse(columnName, "abc")).isInstanceOf(NumberFormatException.class);
    }

    @Test
    void parseWorkItem_ExcludedTrue_OnlyExcludedFlagIsSet() {
        WorkItem item = parse(EXCLUDED_COLUMN_NAME, "true");

        assertThat(item.isExcluded()).isTrue();
        assertThat(item.isBlocked()).isFalse();
        assertThat(item.isMustHave()).isFalse();
    }

    @Test
    void parseWorkItem_StoppedTrue_OnlyBlockedFlagIsSet() {
        WorkItem item = parse(STOPPED_COLUMN_NAME, "true");

        assertThat(item.isBlocked()).isTrue();
        assertThat(item.isExcluded()).isFalse();
        assertThat(item.isMustHave()).isFalse();
    }

    @Test
    void parseWorkItem_MustHaveTrue_OnlyMustHaveFlagIsSet() {
        WorkItem item = parse(MUST_HAVE, "true");

        assertThat(item.isMustHave()).isTrue();
        assertThat(item.isExcluded()).isFalse();
        assertThat(item.isBlocked()).isFalse();
    }

    @ParameterizedTest(name = "cell \"{0}\"")
    @ValueSource(strings = {"true", "TRUE", "True"})
    void parseWorkItem_ExcludedTrueInAnyCase_ItemIsExcluded(String cell) {
        assertThat(parse(EXCLUDED_COLUMN_NAME, cell).isExcluded()).isTrue();
    }

    @ParameterizedTest(name = "cell \"{0}\"")
    @ValueSource(strings = {"false", "", "yes"})
    void parseWorkItem_ExcludedNotTrue_ItemIsNotExcluded(String cell) {
        assertThat(parse(EXCLUDED_COLUMN_NAME, cell).isExcluded()).isFalse();
    }

    @Test
    void parseWorkItem_ColourColumn_SetsColour() {
        assertThat(parse(COLOR_COLUMN_NAME, "00FF00").getColour().toString()).isEqualTo("#00FF00");
    }

    @Test
    void parseWorkItem_ColourColumnMissing_ColourIsWhite() {
        assertThat(parse(ID_COLUMN_NAME, "7").getColour().toString()).isEqualToIgnoringCase("#FFFFFF");
    }

    @Test
    void parseWorkItem_EmptyColourCell_ColourIsWhite() {
        assertThat(parse(COLOR_COLUMN_NAME, "").getColour().toString()).isEqualToIgnoringCase("#FFFFFF");
    }

    @ParameterizedTest(name = "cell \"{0}\"")
    @ValueSource(strings = {"red", "12345", "GGGGGG"})
    void parseWorkItem_InvalidColour_ThrowsIllegalArgumentException(String cell) {
        assertThatThrownBy(() -> parse(COLOR_COLUMN_NAME, cell)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parseWorkItem_WorkStreamsColumn_SetsWorkStreams() {
        assertThat(parse(WORK_STREAMS, ALPHA).getWorkStreams()).containsExactly(ALPHA);
    }

    @Test
    void parseWorkItem_WorkStreamsColumnMissing_HasNoWorkStreams() {
        assertThat(parse(ID_COLUMN_NAME, "7").getWorkStreams()).isEmpty();
    }

    @Test
    void parseWorkItem_EmptyWorkStreamsCell_HasNoWorkStreams() {
        assertThat(parse(WORK_STREAMS, "").getWorkStreams()).isEmpty();
    }

    @Test
    void parseWorkItem_PhaseColumnsPresent_SetsDateOfEachPhase() {
        WorkItem item = parse(BACKLOG, "2012-02-29", IN_PROGRESS, "2012-03-01", COMPLETED, "2013-03-04");

        assertThat(item.getDate(BACKLOG)).isEqualTo(new LocalDate(2012, 2, 29));
        assertThat(item.getDate(IN_PROGRESS)).isEqualTo(new LocalDate(2012, 3, 1));
        assertThat(item.getDate(COMPLETED)).isEqualTo(new LocalDate(2013, 3, 4));
    }

    @Test
    void parseWorkItem_SomePhaseColumnsMissing_MissingPhasesHaveNoDate() {
        WorkItem item = parse(BACKLOG, "2013-03-04");

        assertThat(item.getDate(BACKLOG)).isEqualTo(new LocalDate(2013, 3, 4));
        assertThat(item.getDate(IN_PROGRESS)).isNull();
        assertThat(item.getDate(COMPLETED)).isNull();
    }

    @Test
    void parseWorkItem_EmptyPhaseCell_PhaseHasNoDate() {
        WorkItem item = parse(BACKLOG, "2013-03-04", IN_PROGRESS, "");

        assertThat(item.getDate(IN_PROGRESS)).isNull();
    }

    @ParameterizedTest(name = "cell \"{0}\"")
    @ValueSource(strings = {"not a date", "04/03/2013", "2013-02-29", "2013-13-01"})
    void parseWorkItem_InvalidPhaseDate_ThrowsIllegalArgumentException(String cell) {
        assertThatThrownBy(() -> parse(BACKLOG, cell)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parseWorkItem_ColumnThatIsNotAPhase_IsIgnored() {
        WorkItem item = parse("Not A Phase", "2013-03-04");

        assertThat(item.getDate(BACKLOG)).isNull();
        assertThat(item.getDate(IN_PROGRESS)).isNull();
        assertThat(item.getDate(COMPLETED)).isNull();
    }

    @Test
    void parseWorkItem_TypeWithOtherPhases_ReadsThoseColumns() {
        WorkItemType otherType = new WorkItemType("Todo", "Done");
        DefaultWorkItemParser otherParser = new DefaultWorkItemParser(otherType);

        WorkItem item = parse(otherParser, "Todo", "2013-03-04", "Done", "2013-03-05");

        assertThat(item.getType()).isSameAs(otherType);
        assertThat(item.getDate("Todo")).isEqualTo(new LocalDate(2013, 3, 4));
        assertThat(item.getDate("Done")).isEqualTo(new LocalDate(2013, 3, 5));
    }

    @Test
    void parseWorkItem_CalledTwice_ReturnsIndependentItems() {
        WorkItem first = parse(ID_COLUMN_NAME, "1", NAME_COLUMN_NAME, "first");
        WorkItem second = parse(ID_COLUMN_NAME, "2", NAME_COLUMN_NAME, "second");

        assertThat(first).isNotSameAs(second);
        assertThat(first.getId()).isEqualTo(1);
        assertThat(first.getName()).isEqualTo("first");
        assertThat(second.getId()).isEqualTo(2);
        assertThat(second.getName()).isEqualTo("second");
    }
}
