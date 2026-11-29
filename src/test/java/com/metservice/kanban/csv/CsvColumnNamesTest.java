package com.metservice.kanban.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for CsvColumnNames.
 *
 * CsvColumnNames is a lookup from a column name to its position in a header row. The input space is partitioned
 * along two axes, and the tests take values from each block:
 *
 *   the header: no columns, several columns, duplicate names, and a blank name;
 *   the name looked up: present (first, middle and last position), absent, a near miss (different case, padded
 *   with a space, a prefix or an extension of a real name), empty, and null.
 *
 * getColumnIndex and hasColumn are tested against the same names so that they agree: a name that
 * hasColumn accepts has a position, and a name it rejects makes getColumnIndex throw.
 *
 * The disabled test documents bug CN-01: the constructor keeps the caller's array instead of copying it, so the
 * header can change after the object is built.
 */
class CsvColumnNamesTest {

    private static final CsvColumnNames COLUMNS = new CsvColumnNames("id", "name", "date", "done");

    @ParameterizedTest(name = "\"{0}\" is column {1}")
    @CsvSource({"id,0", "name,1", "date,2", "done,3"})
    void getColumnIndex_ExistingColumn_ReturnsItsPosition(String columnName, int expected) {
        assertThat(COLUMNS.getColumnIndex(columnName)).isEqualTo(expected);
    }

    @Test
    void getColumnIndex_DuplicateName_ReturnsFirstPosition() {
        assertThat(new CsvColumnNames("a", "b", "a").getColumnIndex("a")).isEqualTo(0);
    }

    @Test
    void getColumnIndex_BlankHeaderName_FindsEmptyName() {
        assertThat(new CsvColumnNames("id", "").getColumnIndex("")).isEqualTo(1);
    }

    @Test
    void getColumnIndex_UnknownColumn_ThrowsIllegalArgumentException() {
        assertThatThrownBy(() -> COLUMNS.getColumnIndex("missing")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getColumnIndex_UnknownColumn_MessageNamesTheColumn() {
        assertThatThrownBy(() -> COLUMNS.getColumnIndex("missing"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing");
    }

    @ParameterizedTest(name = "name \"{0}\"")
    @ValueSource(strings = {"Name", "NAME", " name", "name ", "nam", "names", ""})
    void getColumnIndex_NearMissName_ThrowsIllegalArgumentException(String columnName) {
        assertThatThrownBy(() -> COLUMNS.getColumnIndex(columnName)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getColumnIndex_NoColumns_ThrowsIllegalArgumentException() {
        CsvColumnNames noColumns = new CsvColumnNames();

        assertThatThrownBy(() -> noColumns.getColumnIndex("id")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getColumnIndex_NullName_ThrowsNullPointerException() {
        assertThatThrownBy(() -> COLUMNS.getColumnIndex(null)).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest(name = "name \"{0}\"")
    @ValueSource(strings = {"id", "name", "date", "done"})
    void hasColumn_ExistingColumn_ReturnsTrue(String columnName) {
        assertThat(COLUMNS.hasColumn(columnName)).isTrue();
    }

    @Test
    void hasColumn_BlankHeaderName_FindsEmptyName() {
        assertThat(new CsvColumnNames("id", "").hasColumn("")).isTrue();
    }

    @Test
    void hasColumn_UnknownColumn_ReturnsFalse() {
        assertThat(COLUMNS.hasColumn("missing")).isFalse();
    }

    @ParameterizedTest(name = "name \"{0}\"")
    @ValueSource(strings = {"Name", "NAME", " name", "name ", "nam", "names", ""})
    void hasColumn_NearMissName_ReturnsFalse(String columnName) {
        assertThat(COLUMNS.hasColumn(columnName)).isFalse();
    }

    @Test
    void hasColumn_NoColumns_ReturnsFalse() {
        assertThat(new CsvColumnNames().hasColumn("id")).isFalse();
    }

    @Test
    void hasColumn_NullName_ThrowsNullPointerException() {
        assertThatThrownBy(() -> COLUMNS.hasColumn(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void size_SeveralColumns_ReturnsCount() {
        assertThat(COLUMNS.size()).isEqualTo(4);
    }

    @Test
    void size_NoColumns_ReturnsZero() {
        assertThat(new CsvColumnNames().size()).isZero();
    }

    @Test
    void size_DuplicateNames_CountsEveryColumn() {
        assertThat(new CsvColumnNames("a", "b", "a").size()).isEqualTo(3);
    }

    @Test
    void toString_SeveralColumns_ReturnsBracketedList() {
        assertThat(COLUMNS.toString()).isEqualTo("[id, name, date, done]");
    }

    @Test
    void toString_NoColumns_ReturnsEmptyBrackets() {
        assertThat(new CsvColumnNames().toString()).isEqualTo("[]");
    }

    @Disabled("documents bug CN-01")
    @Test
    void hasColumn_ArrayChangedAfterConstruction_KeepsOriginalColumns() {
        String[] names = {"id", "name"};
        CsvColumnNames columns = new CsvColumnNames(names);

        names[0] = "changed";

        assertThat(columns.hasColumn("id")).isTrue();
    }
}
