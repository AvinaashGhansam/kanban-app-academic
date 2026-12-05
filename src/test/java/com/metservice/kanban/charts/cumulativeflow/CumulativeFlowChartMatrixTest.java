package com.metservice.kanban.charts.cumulativeflow;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.util.List;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Test;

class CumulativeFlowChartMatrixTest {

    @Test
    void matrix_registerWorkItem_CountsItemsByDateAndPhase() {

        WorkItemType type = new WorkItemType("Backlog", "Doing", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        item.setDate("Doing", new LocalDate(2023, 1, 4));

        item.setDate("Done", new LocalDate(2023, 1, 6));

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Doing", "Done"), new LocalDate(2023, 1, 1), new LocalDate(2023, 1, 10));

        matrix.registerWorkItem(item);

        assertEquals(1, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 3), "Backlog"));

        assertEquals(1, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 5), "Doing"));

        assertEquals(1, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 6), "Done"));
    }

    @Test
    void matrix_registerWorkItem_IgnoresExcludedItems() {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setExcluded(true);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Done"), new LocalDate(2023, 1, 1), new LocalDate(2023, 1, 10));

        matrix.registerWorkItem(item);

        assertEquals(0, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 2), "Backlog"));
    }

    @Test
    void matrix_getOrderedListOfDates_LimitsDatesToConfiguredRange() {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        item.setDate("Done", new LocalDate(2023, 1, 20));

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Done"), new LocalDate(2023, 1, 5), new LocalDate(2023, 1, 10));

        matrix.registerWorkItem(item);

        List<LocalDate> dates = matrix.getOrderedListOfDates();

        assertFalse(dates.isEmpty());

        assertTrue(!dates.get(0).isBefore(new LocalDate(2023, 1, 5)));

        assertTrue(!dates.get(dates.size() - 1).isAfter(new LocalDate(2023, 1, 10)));
    }

    @Test
    void matrix_getData_ReturnsMatrixContainingRegisteredValues() {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        item.setDate("Done", new LocalDate(2023, 1, 4));

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Done"), new LocalDate(2023, 1, 1), new LocalDate(2023, 1, 10));

        matrix.registerWorkItem(item);

        double[][] data = matrix.getData();

        assertEquals(2, data.length);
        assertTrue(data[0].length > 0);
    }

    @Test
    void matrix_getQuantityOfItemsOnDateAndPhase_ReturnsZeroWhenNoDataExists() {

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Done"), new LocalDate(2023, 1, 1), new LocalDate(2023, 1, 10));

        assertEquals(0, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 5), "Backlog"));
    }

    @Test
    void matrix_registerWorkItem_MultipleItemsInSamePhaseAreCounted() {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem first = new WorkItem(1, type);
        first.setDate("Backlog", new LocalDate(2023, 1, 2));

        WorkItem second = new WorkItem(2, type);
        second.setDate("Backlog", new LocalDate(2023, 1, 2));

        CumulativeFlowChartMatrix matrix = new CumulativeFlowChartMatrix(
                asList("Backlog", "Done"), new LocalDate(2023, 1, 1), new LocalDate(2023, 1, 10));

        matrix.registerWorkItem(first);
        matrix.registerWorkItem(second);

        assertEquals(2, matrix.getQuantityOfItemsOnDateAndPhase(new LocalDate(2023, 1, 3), "Backlog"));
    }
}
