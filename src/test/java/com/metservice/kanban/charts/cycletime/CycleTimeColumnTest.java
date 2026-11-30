package com.metservice.kanban.charts.cycletime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Test;

class CycleTimeColumnTest {

    @Test
    void column_buildCycleTimeColumnFromWorkItem_CreatesFragmentsUsingWorkingDays() {

        WorkItemType type = new WorkItemType("Backlog", "Analysis", "Development", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        item.setDate("Analysis", new LocalDate(2023, 1, 3));

        item.setDate("Development", new LocalDate(2023, 1, 5));

        item.setDate("Done", new LocalDate(2023, 1, 10));

        CycleTimeColumn column = CycleTimeColumn.buildCycleTimeColumnFromWorkItem(item);

        assertEquals("1", column.getName());

        assertEquals(2, column.numberOfFragments());

        assertEquals("Analysis", column.getFragmentName(0));

        assertEquals("Development", column.getFragmentName(1));
    }

    @Test
    void column_buildCycleTimeColumnFromWorkItem_HandlesSkippedPhases() {

        WorkItemType type = new WorkItemType("Backlog", "Analysis", "Development", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        item.setDate("Analysis", new LocalDate(2023, 1, 3));

        item.setDate("Done", new LocalDate(2023, 1, 10));

        CycleTimeColumn column = CycleTimeColumn.buildCycleTimeColumnFromWorkItem(item);

        assertEquals(1, column.numberOfFragments());

        assertEquals("Analysis", column.getFragmentName(0));
    }

    @Test
    void workItem_dateWhenPhaseWasCompleted_ReturnsNullForMissingPhase() {

        WorkItemType type = new WorkItemType("Backlog", "Doing", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDate("Backlog", new LocalDate(2023, 1, 2));

        assertNull(CycleTimeColumn.dateWhenPhaseWasCompleted(item, "Done"));
    }
}
