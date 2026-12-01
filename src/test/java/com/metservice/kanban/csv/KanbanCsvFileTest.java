package com.metservice.kanban.csv;

import static com.metservice.kanban.csv.CsvConstants.ID_COLUMN_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Unit tests for KanbanCsvFile.
 *
 * KanbanCsvFile keeps a list of work items in one CSV file and, on every write, leaves a timestamped copy next to it
 * named <file>.<millis>.temp, keeping only the newest 25. Every test works in a JUnit @TempDir, so no
 * file outside the test directory is touched (except in the disabled test for bug KF-01). The tests are selected as
 * follows:
 *
 *   read: the file is missing, empty, valid, has a bad row, or is a directory; and the file is closed
 *   afterwards on success and on failure;
 *   write: a new file, an existing file, no items, a missing directory, and an item that fails halfway,
 *   where the old file must survive; a write followed by a read must give back equal items;
 *   the 25-file limit, by boundary values on the number of temp files (0, 1, 24, 25, 26, 30), by checking that the
 *   oldest are the ones deleted, and through write itself;
 *   which files cleanup may delete: only .temp copies of this file, never the file itself, near-miss names
 *   or the copies of another file.
 *
 * The disabled tests document bugs KF-01 (a file with no parent directory makes write throw after writing)
 * and KF-02 (the file name is used as a regular expression without being quoted, so the cleanup misses the copies of
 * "board (1).csv" and deletes the copies of "boardXcsv").
 */
class KanbanCsvFileTest {

    private static final String BACKLOG = "Backlog";
    private static final String IN_PROGRESS = "In Progress";
    private static final String COMPLETED = "Completed";

    private static final String FILE_NAME = "board.csv";
    private static final int MAX_TEMP_FILES = 25;
    private static final long OLD_TIMESTAMP = 1_700_000_000_000L;

    private final WorkItemType type = new WorkItemType(BACKLOG, IN_PROGRESS, COMPLETED);

    @TempDir
    Path tempDir;

    private File file;
    private KanbanCsvFile csvFile;

    @BeforeEach
    void createFileUnderTest() {
        file = tempDir.resolve(FILE_NAME).toFile();
        csvFile = new KanbanCsvFile(file, type);
    }

    private WorkItem makeItem(int id, int parentId) {
        WorkItem item = new WorkItem(id, parentId, type);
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

    private void assertSameItem(WorkItem actual, WorkItem expected) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getParentId()).isEqualTo(expected.getParentId());
        assertThat(actual.getName()).isEqualTo(expected.getName());
        assertThat(actual.getAverageCaseEstimate()).isEqualTo(expected.getAverageCaseEstimate());
        assertThat(actual.getWorstCaseEstimate()).isEqualTo(expected.getWorstCaseEstimate());
        assertThat(actual.getImportance()).isEqualTo(expected.getImportance());
        assertThat(actual.getNotes()).isEqualTo(expected.getNotes());
        assertThat(actual.isExcluded()).isEqualTo(expected.isExcluded());
        assertThat(actual.isBlocked()).isEqualTo(expected.isBlocked());
        assertThat(actual.getColour().toString()).isEqualTo(expected.getColour().toString());
        assertThat(actual.isMustHave()).isEqualTo(expected.isMustHave());
        assertThat(actual.getWorkStreamsAsString()).isEqualTo(expected.getWorkStreamsAsString());
        assertThat(actual.getType()).isSameAs(expected.getType());
        for (String phase : type.getPhases()) {
            assertThat(actual.getDate(phase)).as("date in " + phase).isEqualTo(expected.getDate(phase));
        }
    }

    private static String tempFileName(String fileName, int sequence) {
        return fileName + "." + (OLD_TIMESTAMP + sequence) + ".temp";
    }

    private void createTempFiles(String fileName, int count) throws IOException {
        for (int sequence = 1; sequence <= count; sequence++) {
            Files.createFile(tempDir.resolve(tempFileName(fileName, sequence)));
        }
    }

    private List<String> tempFilesOf(String fileName) throws IOException {
        try (Stream<Path> paths = Files.list(tempDir)) {
            return paths.map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith(fileName + ".") && name.endsWith(".temp"))
                    .sorted()
                    .toList();
        }
    }

    @Test
    void getWorkItemType_ReturnsTypeGivenToConstructor() {
        assertThat(csvFile.getWorkItemType()).isSameAs(type);
    }

    @Test
    void toString_ReturnsFilePath() {
        assertThat(csvFile.toString()).isEqualTo(file.toString());
    }

    @Test
    void read_MissingFile_ReturnsEmptyListAndDoesNotCreateFile() throws IOException {
        assertThat(csvFile.read()).isEmpty();
        assertThat(file).doesNotExist();
    }

    @Test
    void read_MissingFile_ReturnsListThatCanBeModified() throws IOException {
        List<WorkItem> workItems = csvFile.read();

        assertThatCode(() -> workItems.add(makeItem(1, 0))).doesNotThrowAnyException();
    }

    @Test
    void read_EmptyFile_ReturnsEmptyList() throws IOException {
        Files.createFile(file.toPath());

        assertThat(csvFile.read()).isEmpty();
    }

    @Test
    void read_BadRow_ThrowsRuntimeExceptionNamingFileAndRow() throws IOException {
        Files.writeString(file.toPath(), ID_COLUMN_NAME + "\nabc\n");

        assertThatThrownBy(() -> csvFile.read())
                .isInstanceOf(RuntimeException.class)
                .hasMessage("failure reading " + file)
                .hasStackTraceContaining("failed to create work item from row 0")
                .hasRootCauseInstanceOf(NumberFormatException.class);
    }

    @Test
    void read_ValidFile_ClosesFile() throws IOException {
        csvFile.write(List.of(makeItem(1, 0)));

        csvFile.read();

        assertThat(file.delete()).isTrue();
    }

    @Test
    void read_BadRow_ClosesFile() throws IOException {
        Files.writeString(file.toPath(), ID_COLUMN_NAME + "\nabc\n");

        assertThatThrownBy(() -> csvFile.read()).isInstanceOf(RuntimeException.class);

        assertThat(file.delete()).isTrue();
    }

    @Test
    void read_PathIsDirectory_ThrowsIOException() throws IOException {
        File directory = Files.createDirectory(tempDir.resolve("folder.csv")).toFile();

        assertThatThrownBy(() -> new KanbanCsvFile(directory, type).read()).isInstanceOf(IOException.class);
    }

    @Test
    void write_NewFile_CreatesFile() throws IOException {
        csvFile.write(List.of(makeItem(1, 0)));

        assertThat(file).exists();
    }

    @Test
    void write_ThenRead_ReturnsEqualItems() throws IOException {
        WorkItem first = makeItem(1, 0);
        WorkItem second = makeItem(2, 1);
        second.setName("Task two");

        csvFile.write(List.of(first, second));
        List<WorkItem> result = csvFile.read();

        assertThat(result).hasSize(2);
        assertSameItem(result.get(0), first);
        assertSameItem(result.get(1), second);
    }

    @Test
    void write_NoItems_ThenRead_ReturnsEmptyList() throws IOException {
        csvFile.write(Collections.emptyList());

        assertThat(file).exists();
        assertThat(csvFile.read()).isEmpty();
    }

    @Test
    void write_FileAlreadyExists_ReplacesContents() throws IOException {
        csvFile.write(List.of(makeItem(1, 0), makeItem(2, 0)));

        csvFile.write(List.of(makeItem(3, 0)));

        assertThat(csvFile.read().stream().map(WorkItem::getId).toList()).containsExactly(3);
    }

    @Test
    void write_OneWrite_LeavesCopyAsTempFile() throws IOException {
        csvFile.write(List.of(makeItem(1, 0)));

        List<String> tempFiles = tempFilesOf(FILE_NAME);

        assertThat(tempFiles).hasSize(1);
        assertThat(Files.readString(tempDir.resolve(tempFiles.get(0)))).isEqualTo(Files.readString(file.toPath()));
    }

    @Test
    void write_DirectoryDoesNotExist_ThrowsIOException() {
        File inMissingDirectory = tempDir.resolve("missing").resolve(FILE_NAME).toFile();
        KanbanCsvFile fileInMissingDirectory = new KanbanCsvFile(inMissingDirectory, type);

        assertThatThrownBy(() -> fileInMissingDirectory.write(List.of(makeItem(1, 0))))
                .isInstanceOf(IOException.class);
    }

    @Test
    void write_NullItemInList_ThrowsRuntimeExceptionNamingFile() {
        List<WorkItem> workItems = Collections.singletonList((WorkItem) null);

        assertThatThrownBy(() -> csvFile.write(workItems))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("failure writing " + file)
                .hasCauseInstanceOf(NullPointerException.class);
    }

    @Test
    void write_NullItemInList_LeavesExistingFileUntouched() throws IOException {
        csvFile.write(List.of(makeItem(1, 0)));
        String before = Files.readString(file.toPath());
        List<WorkItem> workItems = Collections.singletonList((WorkItem) null);

        assertThatThrownBy(() -> csvFile.write(workItems)).isInstanceOf(RuntimeException.class);

        assertThat(Files.readString(file.toPath())).isEqualTo(before);
    }

    @Test
    void write_ThirtyOldTempFilesPresent_KeepsTheNewestTwentyFive() throws IOException {
        createTempFiles(FILE_NAME, 30);

        csvFile.write(List.of(makeItem(1, 0)));

        List<String> tempFiles = tempFilesOf(FILE_NAME);
        assertThat(tempFiles).hasSize(MAX_TEMP_FILES);
        assertThat(tempFiles).contains(tempFileName(FILE_NAME, 30));
        assertThat(tempFiles).doesNotContain(tempFileName(FILE_NAME, 1), tempFileName(FILE_NAME, 6));
    }

    @Test
    void write_ManyTimes_NeverKeepsMoreThanTwentyFiveTempFiles() throws IOException {
        for (int id = 1; id <= 30; id++) {
            csvFile.write(List.of(makeItem(id, 0)));
        }

        assertThat(tempFilesOf(FILE_NAME)).hasSizeLessThanOrEqualTo(MAX_TEMP_FILES);
        assertThat(csvFile.read().stream().map(WorkItem::getId).toList()).containsExactly(30);
    }

    @ParameterizedTest(name = "{0} temp files leave {1}")
    @CsvSource({"0,0", "1,1", "24,24", "25,25", "26,25", "30,25"})
    void cleanUpTemproaryFiles_SeveralTempFiles_KeepsAtMostTwentyFive(int created, int expectedRemaining)
            throws IOException {
        createTempFiles(FILE_NAME, created);

        csvFile.cleanUpTemproaryFiles();

        assertThat(tempFilesOf(FILE_NAME)).hasSize(expectedRemaining);
    }

    @Test
    void cleanUpTemproaryFiles_MoreThanTwentyFive_DeletesTheOldestAndKeepsTheNewest() throws IOException {
        createTempFiles(FILE_NAME, 30);

        csvFile.cleanUpTemproaryFiles();

        List<String> newest = IntStream.rangeClosed(6, 30)
                .mapToObj(sequence -> tempFileName(FILE_NAME, sequence))
                .toList();
        assertThat(tempFilesOf(FILE_NAME)).containsExactlyElementsOf(newest);
    }

    @Test
    void cleanUpTemproaryFiles_OtherFilesInDirectory_AreNotDeleted() throws IOException {
        createTempFiles(FILE_NAME, 30);
        String[] others = {
            FILE_NAME,
            "board.csv.bak",
            "board.csv.abc.temp",
            "board.csv.1700000000001",
            "board.csv.temp",
            "other.csv.1700000000001.temp"
        };
        for (String other : others) {
            Files.createFile(tempDir.resolve(other));
        }

        csvFile.cleanUpTemproaryFiles();

        assertThat(tempDir.toFile().list()).contains(others);
    }

    @Test
    void cleanUpTemproaryFiles_TempFilesOfAnotherFile_AreNotDeleted() throws IOException {
        createTempFiles("other.csv", 30);

        csvFile.cleanUpTemproaryFiles();

        assertThat(tempFilesOf("other.csv")).hasSize(30);
    }

    @Disabled("documents bug KF-01")
    @Test
    void write_FileWithNoParentDirectory_WritesFile() {
        File relative = new File("kanban-file-test-relative.csv");
        KanbanCsvFile relativeFile = new KanbanCsvFile(relative, type);

        try {
            assertThatCode(() -> relativeFile.write(List.of(makeItem(1, 0)))).doesNotThrowAnyException();
        } finally {
            File[] leftovers = new File(".").listFiles((directory, name) -> name.startsWith(relative.getName()));
            if (leftovers != null) {
                for (File leftover : leftovers) {
                    leftover.delete();
                }
            }
        }
    }

    @Disabled("documents bug KF-02")
    @Test
    void cleanUpTemproaryFiles_FileNameWithParentheses_KeepsAtMostTwentyFive() throws IOException {
        String name = "board (1).csv";
        KanbanCsvFile copyOfBoard = new KanbanCsvFile(tempDir.resolve(name).toFile(), type);
        createTempFiles(name, 30);

        copyOfBoard.cleanUpTemproaryFiles();

        assertThat(tempFilesOf(name)).hasSize(MAX_TEMP_FILES);
    }

    @Disabled("documents bug KF-02")
    @Test
    void cleanUpTemproaryFiles_TempFilesOfFileDifferingOnlyAtADot_AreNotDeleted() throws IOException {
        createTempFiles("boardXcsv", 26);

        csvFile.cleanUpTemproaryFiles();

        assertThat(tempFilesOf("boardXcsv")).hasSize(26);
    }
}
