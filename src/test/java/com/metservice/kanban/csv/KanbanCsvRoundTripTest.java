package com.metservice.kanban.csv;

import static com.metservice.kanban.csv.CsvConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import au.com.bytecode.opencsv.CSVReader;
import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.List;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Round-trip tests for KanbanCsvWriter and KanbanCsvReader.
 *
 * <p>The invariant under test is that read(write(items)) gives back items equal to the originals. Equality is
 * checked field by field: every field the writer saves must have the same value, and every phase must have the same
 * date or no date. The tests are selected as follows:
 *
 *   field values: a fully populated item, an item with only an id and a parent, every combination of the three
 *   flags that matters (each alone, all, none), several work streams, and text that CSV has to quote (commas,
 *   quotes, a newline, non-ASCII characters);
 *   phase dates: every phase, only the first phase, and the leap day 2012-02-29;
 *   list shapes: no items, one item and several items, which must come back in the order they were written;
 *   the legacy format: a row with a size column and no estimate column is read, written and read again;
 *   a bad row: the error names the zero-based number of the data row (the header is not counted), for the first,
 *   a middle and the last row, for a bad number and for a bad date, and for a parser that throws;
 *   the shape of the written file, checked by reading it with a plain CSV reader, and closing the reader and
 *   writer.
 *
 * The disabled test documents bug KC-01: the writer does not escape a backslash but the reader treats it as an
 * escape character, so backslashes in text are lost.
 */
class KanbanCsvRoundTripTest {

    private static final String BACKLOG = "Backlog";
    private static final String IN_PROGRESS = "In Progress";
    private static final String COMPLETED = "Completed";

    private final WorkItemType type = new WorkItemType(BACKLOG, IN_PROGRESS, COMPLETED);

    private static class TrackingWriter extends StringWriter {
        private boolean closed;

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static class FailingCloseReader extends StringReader {
        FailingCloseReader() {
            super("");
        }

        @Override
        public void close() {
            throw new IllegalStateException("close failed");
        }
    }

    private static class FailingCloseWriter extends StringWriter {
        @Override
        public void close() {
            throw new IllegalStateException("close failed");
        }
    }

    /** An item with an id and a parent and nothing else set. */
    private WorkItem makePlainItem(int id, int parentId) {
        return new WorkItem(id, parentId, type);
    }

    /** An item with every field and every phase date set to a value other than its default. */
    private WorkItem makeFullItem(int id, int parentId) {
        WorkItem item = makePlainItem(id, parentId);
        item.setName("Story " + id);
        item.setAverageCaseEstimate(5);
        item.setWorstCaseEstimate(9);
        item.setImportance(2);
        item.setNotes("some notes");
        item.setExcluded(true);
        item.setBlocked(true);
        item.setColour("00FF00");
        item.setMustHave(true);
        item.setWorkStreamsAsString("alpha");
        item.setDate(BACKLOG, new LocalDate(2012, 2, 29));
        item.setDate(IN_PROGRESS, new LocalDate(2012, 3, 1));
        item.setDate(COMPLETED, new LocalDate(2013, 3, 4));
        return item;
    }

    private String writeCsv(WorkItem... items) throws IOException {
        StringWriter out = new StringWriter();
        KanbanCsvWriter writer = new KanbanCsvWriter(out, type);
        writer.write(Arrays.asList(items));
        writer.close();
        return out.toString();
    }

    private List<WorkItem> readCsv(String csv) throws IOException {
        KanbanCsvReader reader = new KanbanCsvReader(new StringReader(csv), type);
        try {
            return reader.read();
        } finally {
            reader.closeQuietly();
        }
    }

    private List<WorkItem> roundTrip(WorkItem... items) throws IOException {
        return readCsv(writeCsv(items));
    }

    private static List<String[]> parseCsv(String csv) throws IOException {
        return new CSVReader(new StringReader(csv)).readAll();
    }

    private static String cell(List<String[]> rows, int rowIndex, String columnName) {
        int columnIndex = Arrays.asList(rows.get(0)).indexOf(columnName);
        return rows.get(rowIndex)[columnIndex];
    }

    /** An empty cell is read back as null, so a null or empty expected text matches a null or empty actual text. */
    private void assertSameText(String actual, String expected) {
        if (expected == null || expected.isEmpty()) {
            assertThat(actual).isNullOrEmpty();
        } else {
            assertThat(actual).isEqualTo(expected);
        }
    }

    private void assertRoundTripped(WorkItem actual, WorkItem expected) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getParentId()).isEqualTo(expected.getParentId());
        assertSameText(actual.getName(), expected.getName());
        assertThat(actual.getAverageCaseEstimate()).isEqualTo(expected.getAverageCaseEstimate());
        assertThat(actual.getWorstCaseEstimate()).isEqualTo(expected.getWorstCaseEstimate());
        assertThat(actual.getImportance()).isEqualTo(expected.getImportance());
        assertSameText(actual.getNotes(), expected.getNotes());
        assertThat(actual.isExcluded()).isEqualTo(expected.isExcluded());
        assertThat(actual.isBlocked()).isEqualTo(expected.isBlocked());
        assertThat(actual.getColour().toString()).isEqualTo(expected.getColour().toString());
        assertThat(actual.isMustHave()).isEqualTo(expected.isMustHave());
        assertSameText(actual.getWorkStreamsAsString(), expected.getWorkStreamsAsString());
        assertThat(actual.getType()).isSameAs(expected.getType());
        for (String phase : type.getPhases()) {
            assertThat(actual.hasDate(phase)).as("has date in " + phase).isEqualTo(expected.hasDate(phase));
            if (expected.hasDate(phase)) {
                assertThat(actual.getDate(phase)).as("date in " + phase).isEqualTo(expected.getDate(phase));
            }
        }
    }

    @Test
    void roundTrip_FullyPopulatedItem_EveryFieldAndPhaseDateSurvives() throws IOException {
        WorkItem item = makeFullItem(7, 3);

        List<WorkItem> result = roundTrip(item);

        assertThat(result).hasSize(1);
        assertRoundTripped(result.get(0), item);
    }

    @Test
    void roundTrip_ItemWithOnlyIdAndParent_DefaultsSurvive() throws IOException {
        WorkItem item = makePlainItem(4, 1);

        List<WorkItem> result = roundTrip(item);

        assertThat(result).hasSize(1);
        assertRoundTripped(result.get(0), item);
    }

    @ParameterizedTest(name = "excluded {0}, blocked {1}, must have {2}")
    @CsvSource({"true,false,false", "false,true,false", "false,false,true", "true,true,true", "false,false,false"})
    void roundTrip_FlagCombination_EveryFlagSurvives(boolean excluded, boolean blocked, boolean mustHave)
            throws IOException {
        WorkItem item = makeFullItem(1, 0);
        item.setExcluded(excluded);
        item.setBlocked(blocked);
        item.setMustHave(mustHave);

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.isExcluded()).isEqualTo(excluded);
        assertThat(result.isBlocked()).isEqualTo(blocked);
        assertThat(result.isMustHave()).isEqualTo(mustHave);
    }

    @Test
    void roundTrip_SeveralWorkStreams_WorkStreamsSurvive() throws IOException {
        WorkItem item = makeFullItem(1, 0);
        item.setWorkStreamsAsString("alpha,beta");

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.getWorkStreamsAsString()).isEqualTo(item.getWorkStreamsAsString());
    }

    @Test
    void roundTrip_OnlyFirstPhaseHasDate_OtherPhasesStayEmpty() throws IOException {
        WorkItem item = makePlainItem(1, 0);
        item.setDate(BACKLOG, new LocalDate(2013, 3, 4));

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.getDate(BACKLOG)).isEqualTo(new LocalDate(2013, 3, 4));
        assertThat(result.hasDate(IN_PROGRESS)).isFalse();
        assertThat(result.hasDate(COMPLETED)).isFalse();
    }

    @Test
    void roundTrip_LeapDayDate_DateSurvives() throws IOException {
        WorkItem item = makePlainItem(1, 0);
        item.setDate(BACKLOG, new LocalDate(2012, 2, 29));

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.getDate(BACKLOG)).isEqualTo(new LocalDate(2012, 2, 29));
    }

    @ParameterizedTest(name = "text \"{0}\"")
    @ValueSource(
            strings = {
                "has, comma",
                "has \"quotes\"",
                "say \"hi\", then leave",
                "semi;colon",
                "line one\nline two",
                "ünïcode ☕"
            })
    void roundTrip_SpecialCharactersInNameAndNotes_AreKept(String text) throws IOException {
        WorkItem item = makeFullItem(1, 0);
        item.setName(text);
        item.setNotes(text);

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.getName()).isEqualTo(text);
        assertThat(result.getNotes()).isEqualTo(text);
    }

    @Disabled("documents bug KC-01")
    @Test
    void roundTrip_BackslashInNotes_NotesAreKept() throws IOException {
        WorkItem item = makeFullItem(1, 0);
        item.setNotes("see C:\\temp\\notes.txt");

        WorkItem result = roundTrip(item).get(0);

        assertThat(result.getNotes()).isEqualTo("see C:\\temp\\notes.txt");
    }

    @Test
    void roundTrip_SeveralItems_ReturnsEveryItemInOrder() throws IOException {
        WorkItem first = makeFullItem(1, 0);
        WorkItem second = makePlainItem(2, 1);
        second.setName("Task two");
        second.setDate(BACKLOG, new LocalDate(2012, 2, 29));
        WorkItem third = makeFullItem(3, 1);
        third.setName("Task three");

        List<WorkItem> result = roundTrip(first, second, third);

        assertThat(result.stream().map(WorkItem::getId).toList()).containsExactly(1, 2, 3);
        assertRoundTripped(result.get(0), first);
        assertRoundTripped(result.get(1), second);
        assertRoundTripped(result.get(2), third);
    }

    @Test
    void roundTrip_NoItems_ReturnsEmptyList() throws IOException {
        assertThat(roundTrip()).isEmpty();
    }

    @Test
    void roundTrip_LegacyRowWithSizeOnly_KeepsSizeAsAverageCaseEstimate() throws IOException {
        String legacyCsv = ID_COLUMN_NAME + "," + SIZE_COLUMN_NAME + "\n1,5\n";

        WorkItem legacy = readCsv(legacyCsv).get(0);
        String rewritten = writeCsv(legacy);

        assertThat(legacy.getAverageCaseEstimate()).isEqualTo(5);
        assertThat(parseCsv(rewritten).get(0)).doesNotContain(SIZE_COLUMN_NAME);
        assertThat(readCsv(rewritten).get(0).getAverageCaseEstimate()).isEqualTo(5);
    }

    @Test
    void read_EmptyInput_ReturnsEmptyList() throws IOException {
        assertThat(readCsv("")).isEmpty();
    }

    @ParameterizedTest(name = "bad row {0}")
    @ValueSource(ints = {0, 1, 2})
    void read_BadRowAtIndex_ErrorNamesThatRowNumber(int badIndex) throws IOException {
        String csv = writeCsv(makePlainItem(701, 0), makePlainItem(702, 0), makePlainItem(703, 0))
                .replace(Integer.toString(701 + badIndex), "abc");

        assertThatThrownBy(() -> readCsv(csv))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("failed to create work item from row " + badIndex)
                .hasCauseInstanceOf(NumberFormatException.class);
    }

    @Test
    void read_BadPhaseDate_ErrorNamesThatRowNumber() throws IOException {
        WorkItem bad = makePlainItem(2, 0);
        bad.setDate(BACKLOG, new LocalDate(2014, 5, 6));
        String csv = writeCsv(makePlainItem(1, 0), bad, makePlainItem(3, 0)).replace("2014-05-06", "not a date");

        assertThatThrownBy(() -> readCsv(csv))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("failed to create work item from row 1")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void read_ParserThrows_ErrorWrapsCauseAndNamesRow() {
        IllegalStateException cause = new IllegalStateException("boom");
        WorkItemParser failingOnSecondRow = (columnNames, row) -> {
            if (row[0].equals("2")) {
                throw cause;
            }
            return new WorkItem(Integer.parseInt(row[0]), 0, type);
        };
        KanbanCsvReader reader = new KanbanCsvReader(new StringReader("id\n1\n2\n3\n"), failingOnSecondRow);

        assertThatThrownBy(reader::read)
                .isInstanceOf(RuntimeException.class)
                .hasMessage("failed to create work item from row 1")
                .hasCause(cause);
    }

    @Test
    void write_NoItems_WritesOnlyHeaderWithMetadataThenPhaseColumns() throws IOException {
        List<String[]> rows = parseCsv(writeCsv());

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0))
                .containsExactly(
                        ID_COLUMN_NAME,
                        PARENT_ID_COLUMN_NAME,
                        NAME_COLUMN_NAME,
                        AVERAGE_CASE_ESIMATE,
                        WORST_CASE_ESIMATE,
                        IMPORTANCE_COLUMN_NAME,
                        NOTES_COLUMN_NAME,
                        EXCLUDED_COLUMN_NAME,
                        STOPPED_COLUMN_NAME,
                        COLOR_COLUMN_NAME,
                        MUST_HAVE,
                        WORK_STREAMS,
                        BACKLOG,
                        IN_PROGRESS,
                        COMPLETED);
    }

    @Test
    void write_TwoItems_WritesHeaderThenOneRowPerItem() throws IOException {
        List<String[]> rows = parseCsv(writeCsv(makeFullItem(1, 0), makeFullItem(2, 1)));

        assertThat(rows).hasSize(3);
        assertThat(cell(rows, 1, ID_COLUMN_NAME)).isEqualTo("1");
        assertThat(cell(rows, 2, ID_COLUMN_NAME)).isEqualTo("2");
        assertThat(cell(rows, 2, PARENT_ID_COLUMN_NAME)).isEqualTo("1");
    }

    @Test
    void write_Colour_WritesHexWithoutHash() throws IOException {
        List<String[]> rows = parseCsv(writeCsv(makeFullItem(1, 0)));

        assertThat(cell(rows, 1, COLOR_COLUMN_NAME)).isEqualTo("00FF00");
    }

    @Test
    void write_PhaseWithoutDate_LeavesCellEmpty() throws IOException {
        WorkItem item = makePlainItem(1, 0);
        item.setDate(BACKLOG, new LocalDate(2012, 2, 29));

        List<String[]> rows = parseCsv(writeCsv(item));

        assertThat(cell(rows, 1, BACKLOG)).isEqualTo("2012-02-29");
        assertThat(cell(rows, 1, IN_PROGRESS)).isEmpty();
        assertThat(cell(rows, 1, COMPLETED)).isEmpty();
    }

    @Test
    void close_Reader_ClosesUnderlyingReader() throws IOException {
        StringReader source = new StringReader("id\n1\n");
        KanbanCsvReader reader = new KanbanCsvReader(source, type);

        reader.close();

        assertThatThrownBy(source::read).isInstanceOf(IOException.class);
    }

    @Test
    void close_Writer_ClosesUnderlyingWriter() throws IOException {
        TrackingWriter sink = new TrackingWriter();
        KanbanCsvWriter writer = new KanbanCsvWriter(sink, type);

        writer.close();

        assertThat(sink.closed).isTrue();
    }

    @Test
    void closeQuietly_ReaderCloseFails_DoesNotThrow() {
        KanbanCsvReader reader = new KanbanCsvReader(new FailingCloseReader(), type);

        assertThatCode(reader::closeQuietly).doesNotThrowAnyException();
    }

    @Test
    void closeQuietly_WriterCloseFails_DoesNotThrow() {
        KanbanCsvWriter writer = new KanbanCsvWriter(new FailingCloseWriter(), type);

        assertThatCode(writer::closeQuietly).doesNotThrowAnyException();
    }
}
