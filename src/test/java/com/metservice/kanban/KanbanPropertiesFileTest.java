package com.metservice.kanban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.metservice.kanban.model.WorkItemType;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for KanbanPropertiesFile.
 *
 * KanbanPropertiesFile reads a project's properties and rewrites two of its settings (the WIP limits and the
 * phase names). Most tests build it from a Reader over a small properties text, so the input is visible in
 * the test; the tests that must see the file on disk build it from a file in a JUnit @TempDir. The tests are
 * selected as follows:
 *
 *   construction: from a reader (loaded and closed, also when the text is malformed) and from a file (loaded, or
 *   a missing file);
 *   the getters: the property is present, absent or malformed, and for the comma-separated ones the shape of the
 *   value (one token, empty tokens, a trailing or leading comma, a space after a comma, an empty value);
 *   isChildWorkItemType: a real child, a different parent, and a type with no parent;
 *   setColumnWipLimit: the limits are missing, shorter than, as long as, or longer than the phases; the
 *   limit is set or cleared; the column is known or unknown; the instance is backed by a file or only by a reader;
 *   renameColumn: the column is known or unknown, is on the wall or not, only part of a name matches, and
 *   the wall is missing; the instance is backed by a file or only by a reader;
 *   getContentAsString: Windows line endings, an empty file, and an instance with no file.
 *
 * getPhaseSequence is not covered because it needs a board identifier.
 *
 * The disabled tests document bugs KP-01 (a type with no WIP limits gives null instead of an empty array), KP-02
 * (isChildWorkItemType throws for a type with no parent) and KP-03 (renameColumn} throws when the
 * project has no wall board).
 */
class KanbanPropertiesFileTest {

    private static final String PROPERTIES = """
            workItemTypes=feature,story
            workItemTypes.feature.phases=Backlog,Analysis,Dev,Done
            workItemTypes.story.parent=feature
            workItemTypes.story.phases=Backlog,Dev,Done
            workItemTypes.story.wipLimit=2,3,4
            workItemTypes.story.cardColour=FF0000
            workItemTypes.story.backgroundColour=00FF00
            boards.wall=Backlog,Analysis,Dev,Done
            """;

    @TempDir
    Path tempDir;

    private final WorkItemType story = typeNamed("story", "Backlog", "Dev", "Done");

    private static class TrackingReader extends StringReader {
        private boolean closed;

        TrackingReader(String text) {
            super(text);
        }

        @Override
        public void close() {
            closed = true;
            super.close();
        }
    }

    private static WorkItemType typeNamed(String name, String... phases) {
        return new WorkItemType(phases) {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public String toString() {
                return name;
            }
        };
    }

    private static KanbanPropertiesFile propertiesFrom(String text) throws IOException {
        return new KanbanPropertiesFile(new StringReader(text));
    }

    private static String withWipLimit(String limits) {
        return PROPERTIES.replace("workItemTypes.story.wipLimit=2,3,4", "workItemTypes.story.wipLimit=" + limits);
    }

    private File fileWith(String text) throws IOException {
        return Files.writeString(tempDir.resolve("project.properties"), text).toFile();
    }

    static Stream<Arguments> phaseValues() {
        return Stream.of(
                Arguments.of("Backlog,Dev,Done", List.of("Backlog", "Dev", "Done")),
                Arguments.of("Backlog", List.of("Backlog")),
                Arguments.of("a,,c", List.of("a", "", "c")),
                Arguments.of("a,b,", List.of("a", "b", "")),
                Arguments.of(",a", List.of("", "a")),
                Arguments.of("a, b", List.of("a", " b")),
                Arguments.of("", List.of()));
    }

    @Test
    void constructor_Reader_LoadsProperties() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getString("workItemTypes")).isEqualTo("feature,story");
    }

    @Test
    void constructor_Reader_ClosesReader() throws IOException {
        TrackingReader reader = new TrackingReader(PROPERTIES);

        new KanbanPropertiesFile(reader);

        assertThat(reader.closed).isTrue();
    }

    @Test
    void constructor_MalformedUnicodeEscape_ThrowsIllegalArgumentExceptionAndClosesReader() {
        TrackingReader reader = new TrackingReader("key=\\u12G4");

        assertThatThrownBy(() -> new KanbanPropertiesFile(reader)).isInstanceOf(IllegalArgumentException.class);

        assertThat(reader.closed).isTrue();
    }

    @Test
    void constructor_File_LoadsProperties() throws IOException {
        KanbanPropertiesFile properties = new KanbanPropertiesFile(fileWith(PROPERTIES));

        assertThat(properties.getString("workItemTypes")).isEqualTo("feature,story");
    }

    @Test
    void constructor_MissingFile_ThrowsFileNotFoundException() {
        File missing = tempDir.resolve("missing.properties").toFile();

        assertThatThrownBy(() -> new KanbanPropertiesFile(missing)).isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void getString_PropertyPresent_ReturnsValue() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getString("workItemTypes.story.parent"))
                .isEqualTo("feature");
    }

    @Test
    void getString_PropertyMissing_ReturnsNull() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getString("workItemTypes.story.missing"))
                .isNull();
    }

    @Test
    void getWorkItemTypes_CommaSeparatedValue_ReturnsEachType() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getWorkItemTypes()).containsExactly("feature", "story");
    }

    @Test
    void getWorkItemTypes_SingleValue_ReturnsOneType() throws IOException {
        assertThat(propertiesFrom("workItemTypes=feature").getWorkItemTypes()).containsExactly("feature");
    }

    @Test
    void getWorkItemTypes_PropertyMissing_ReturnsNull() throws IOException {
        assertThat(propertiesFrom("boards.wall=Backlog").getWorkItemTypes()).isNull();
    }

    @Test
    void getPhases_TypeWithPhases_ReturnsThem() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getPhases("story")).containsExactly("Backlog", "Dev", "Done");
    }

    @Test
    void getPhases_OtherType_ReturnsPhasesOfThatType() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getPhases("feature"))
                .containsExactly("Backlog", "Analysis", "Dev", "Done");
    }

    @Test
    void getPhases_TypeNotConfigured_ReturnsNull() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getPhases("epic")).isNull();
    }

    @ParameterizedTest(name = "value \"{0}\"")
    @MethodSource("phaseValues")
    void getPhases_Value_SplitsOnCommasKeepingEveryToken(String value, List<String> expected) throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("workItemTypes.story.phases=" + value);

        assertThat(properties.getPhases("story")).containsExactlyElementsOf(expected);
    }

    @Test
    void getParentWorkItemType_TypeWithParent_ReturnsParent() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getParentWorkItemType("story")).isEqualTo("feature");
    }

    @Test
    void getParentWorkItemType_TypeWithoutParent_ReturnsNull() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getParentWorkItemType("feature")).isNull();
    }

    @Test
    void isChildWorkItemType_ChildOfName_ReturnsTrue() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).isChildWorkItemType("feature", "story"))
                .isTrue();
    }

    @Test
    void isChildWorkItemType_DifferentParent_ReturnsFalse() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).isChildWorkItemType("epic", "story"))
                .isFalse();
    }

    @Disabled("documents bug KP-02")
    @Test
    void isChildWorkItemType_TypeWithoutParent_ReturnsFalse() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).isChildWorkItemType("story", "feature"))
                .isFalse();
    }

    @Test
    void getPhaseWIPLimit_PropertyPresent_ReturnsLimits() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getPhaseWIPLimit("story")).containsExactly("2", "3", "4");
    }

    @Test
    void getPhaseWIPLimit_EmptyEntry_KeepsEmptyEntry() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("workItemTypes.story.wipLimit=2,,4");

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "", "4");
    }

    @Disabled("documents bug KP-01")
    @Test
    void getPhaseWIPLimit_PropertyMissing_ReturnsEmptyArray() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getPhaseWIPLimit("feature")).isEmpty();
    }

    @Test
    void getWorkItemTypeCardColour_ValidValue_ReturnsColour() throws IOException {
        assertThat(propertiesFrom(PROPERTIES).getWorkItemTypeCardColour("story").toString())
                .isEqualTo("#FF0000");
    }

    @Test
    void getWorkItemTypeCardColour_ValueWithHash_ReturnsColour() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("workItemTypes.story.cardColour=#FF0000");

        assertThat(properties.getWorkItemTypeCardColour("story").toString()).isEqualTo("#FF0000");
    }

    @ParameterizedTest(name = "value \"{0}\"")
    @ValueSource(strings = {"red", "12345", "GGGGGG"})
    void getWorkItemTypeCardColour_InvalidValue_ThrowsIllegalArgumentException(String value) throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("workItemTypes.story.cardColour=" + value);

        assertThatThrownBy(() -> properties.getWorkItemTypeCardColour("story"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getWorkItemTypeCardColour_PropertyMissing_ThrowsNullPointerException() throws IOException {
        assertThatThrownBy(() -> propertiesFrom(PROPERTIES).getWorkItemTypeCardColour("feature"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void getWorkItemTypeBackgroundColour_ValidValue_ReturnsColour() throws IOException {
        assertThat(propertiesFrom(PROPERTIES)
                        .getWorkItemTypeBackgroundColour("story")
                        .toString())
                .isEqualTo("#00FF00");
    }

    @Test
    void getWorkItemTypeBackgroundColour_InvalidValue_ThrowsIllegalArgumentException() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("workItemTypes.story.backgroundColour=red");

        assertThatThrownBy(() -> properties.getWorkItemTypeBackgroundColour("story"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getWorkItemTypeBackgroundColour_PropertyMissing_ThrowsNullPointerException() throws IOException {
        assertThatThrownBy(() -> propertiesFrom(PROPERTIES).getWorkItemTypeBackgroundColour("feature"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void getContentAsString_FileWithWindowsLineEndings_UsesNewlinesAndEndsWithNewline() throws IOException {
        KanbanPropertiesFile properties = new KanbanPropertiesFile(fileWith("a=1\r\nb=2"));

        assertThat(properties.getContentAsString()).isEqualTo("a=1\nb=2\n");
    }

    @Test
    void getContentAsString_EmptyFile_ReturnsEmptyString() throws IOException {
        KanbanPropertiesFile properties = new KanbanPropertiesFile(fileWith(""));

        assertThat(properties.getContentAsString()).isEmpty();
    }

    @Test
    void getContentAsString_CreatedFromReader_ThrowsNullPointerException() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        assertThatThrownBy(properties::getContentAsString).isInstanceOf(NullPointerException.class);
    }

    @Test
    void setColumnWipLimit_ExistingLimits_ReplacesLimitOfThatColumn() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.setColumnWipLimit(story, "Dev", 7);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "7", "4");
    }

    @Test
    void setColumnWipLimit_NoLimitsYet_SetsLimitAndLeavesOthersEmpty() throws IOException {
        KanbanPropertiesFile properties =
                propertiesFrom(PROPERTIES.replace("workItemTypes.story.wipLimit=2,3,4\n", ""));

        properties.setColumnWipLimit(story, "Done", 5);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("", "", "5");
    }

    @Test
    void setColumnWipLimit_NullLimit_ClearsLimitOfThatColumn() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.setColumnWipLimit(story, "Dev", null);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "", "4");
    }

    @Test
    void setColumnWipLimit_FewerLimitsThanPhases_PadsWithEmptyLimits() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(withWipLimit("2"));

        properties.setColumnWipLimit(story, "Done", 5);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "", "5");
    }

    @Test
    void setColumnWipLimit_MoreLimitsThanPhases_KeepsTheExtraLimits() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(withWipLimit("2,3,4,9"));

        properties.setColumnWipLimit(story, "Dev", 7);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "7", "4", "9");
    }

    @Test
    void setColumnWipLimit_UnknownColumn_LeavesLimitsUnchanged() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.setColumnWipLimit(story, "Nope", 7);

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "3", "4");
    }

    @Test
    void setColumnWipLimit_FileBacked_WritesLimitsToFile() throws IOException {
        File file = fileWith(PROPERTIES);
        KanbanPropertiesFile properties = new KanbanPropertiesFile(file);

        properties.setColumnWipLimit(story, "Dev", 7);

        assertThat(properties.getContentAsString()).contains("workItemTypes.story.wipLimit=2,7,4");
        KanbanPropertiesFile reloaded = new KanbanPropertiesFile(file);
        assertThat(reloaded.getPhaseWIPLimit("story")).containsExactly("2", "7", "4");
        assertThat(reloaded.getPhases("story")).containsExactly("Backlog", "Dev", "Done");
        assertThat(reloaded.getString("boards.wall")).isEqualTo("Backlog,Analysis,Dev,Done");
    }

    @Test
    void setColumnWipLimit_ReaderBacked_ChangesOnlyTheInMemoryProperties() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        assertThatCode(() -> properties.setColumnWipLimit(story, "Dev", 7)).doesNotThrowAnyException();

        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "7", "4");
    }

    @Test
    void renameColumn_ExistingColumn_RenamesPhaseOfThatType() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.renameColumn(story, "Dev", "Build");

        assertThat(properties.getPhases("story")).containsExactly("Backlog", "Build", "Done");
    }

    @Test
    void renameColumn_ExistingColumn_RenamesColumnOnTheWall() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.renameColumn(story, "Dev", "Build");

        assertThat(properties.getString("boards.wall")).isEqualTo("Backlog,Analysis,Build,Done");
    }

    @Test
    void renameColumn_ExistingColumn_LeavesOtherTypesAndPropertiesAlone() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        properties.renameColumn(story, "Dev", "Build");

        assertThat(properties.getPhases("feature")).containsExactly("Backlog", "Analysis", "Dev", "Done");
        assertThat(properties.getPhaseWIPLimit("story")).containsExactly("2", "3", "4");
        assertThat(properties.getParentWorkItemType("story")).isEqualTo("feature");
    }

    @Test
    void renameColumn_NameThatOnlyStartsAnotherColumn_RenamesOnlyTheExactMatch() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("""
                workItemTypes.story.phases=Dev,Development
                boards.wall=Backlog,Dev,Development,Done
                """);

        properties.renameColumn(story, "Dev", "Build");

        assertThat(properties.getPhases("story")).containsExactly("Build", "Development");
        assertThat(properties.getString("boards.wall")).isEqualTo("Backlog,Build,Development,Done");
    }

    @Test
    void renameColumn_ColumnNotOnTheWall_LeavesTheWallUnchanged() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom("""
                workItemTypes.story.phases=Backlog,Review,Done
                boards.wall=Backlog,Dev,Done
                """);

        properties.renameColumn(story, "Review", "Check");

        assertThat(properties.getPhases("story")).containsExactly("Backlog", "Check", "Done");
        assertThat(properties.getString("boards.wall")).isEqualTo("Backlog,Dev,Done");
    }

    @Test
    void renameColumn_FileBacked_WritesBothPropertiesToFile() throws IOException {
        File file = fileWith(PROPERTIES);
        KanbanPropertiesFile properties = new KanbanPropertiesFile(file);

        properties.renameColumn(story, "Dev", "Build");

        KanbanPropertiesFile reloaded = new KanbanPropertiesFile(file);
        assertThat(reloaded.getPhases("story")).containsExactly("Backlog", "Build", "Done");
        assertThat(reloaded.getString("boards.wall")).isEqualTo("Backlog,Analysis,Build,Done");
        assertThat(reloaded.getPhaseWIPLimit("story")).containsExactly("2", "3", "4");
    }

    @Test
    void renameColumn_UnknownColumn_ThrowsIllegalArgumentExceptionNamingColumn() throws IOException {
        KanbanPropertiesFile properties = propertiesFrom(PROPERTIES);

        assertThatThrownBy(() -> properties.renameColumn(story, "Nope", "Build"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Column Nope cannot be found in properties file");
    }

    @Test
    void renameColumn_UnknownColumn_ChangesNothing() throws IOException {
        File file = fileWith(PROPERTIES);
        KanbanPropertiesFile properties = new KanbanPropertiesFile(file);
        String before = Files.readString(file.toPath());

        assertThatThrownBy(() -> properties.renameColumn(story, "Nope", "Build"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(properties.getPhases("story")).containsExactly("Backlog", "Dev", "Done");
        assertThat(properties.getString("boards.wall")).isEqualTo("Backlog,Analysis,Dev,Done");
        assertThat(Files.readString(file.toPath())).isEqualTo(before);
    }

    @Disabled("documents bug KP-03")
    @Test
    void renameColumn_NoWallBoard_RenamesPhaseOfThatType() throws IOException {
        KanbanPropertiesFile properties =
                propertiesFrom(PROPERTIES.replace("boards.wall=Backlog,Analysis,Dev,Done\n", ""));

        properties.renameColumn(story, "Dev", "Build");

        assertThat(properties.getPhases("story")).containsExactly("Backlog", "Build", "Done");
    }
}
