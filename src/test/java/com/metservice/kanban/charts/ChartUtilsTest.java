package com.metservice.kanban.charts;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.util.Collections;
import java.util.List;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Test;

class ChartUtilsTest {

    @Test
    void firstDate_getFirstDate_ReturnsNullWhenNoItemsExist() {

        LocalDate firstDate = ChartUtils.getFirstDate(Collections.<WorkItem>emptyList());

        assertNull(firstDate);
    }

    @Test
    void firstDate_getFirstDate_ReturnsEarliestDateAcrossAllItems() {

        WorkItemType type = new WorkItemType("Todo", "Doing", "Done");

        WorkItem item1 = new WorkItem(1, type);
        item1.setDateAsString("Todo", "2023-01-10");

        WorkItem item2 = new WorkItem(2, type);
        item2.setDateAsString("Todo", "2023-01-05");

        LocalDate firstDate = ChartUtils.getFirstDate(asList(item1, item2));

        assertEquals(new LocalDate(2023, 1, 5), firstDate);
    }

    @Test
    void localDate_getWorkingDays_SkipsWeekend() {

        LocalDate friday = new LocalDate(2023, 1, 6);

        LocalDate tuesday = new LocalDate(2023, 1, 10);

        List<LocalDate> days = ChartUtils.getWorkingDays(friday, tuesday);

        assertEquals(asList(new LocalDate(2023, 1, 6), new LocalDate(2023, 1, 9), new LocalDate(2023, 1, 10)), days);
    }

    @Test
    void localDate_nextWorkingDayAfter_FridayReturnsMonday() {

        LocalDate friday = new LocalDate(2023, 1, 6);

        LocalDate next = ChartUtils.nextWorkingDayAfter(friday);

        assertEquals(new LocalDate(2023, 1, 9), next);
    }

    @Test
    void localDate_nextWorkingDayAfter_WeekdayReturnsFollowingDay() {

        LocalDate monday = new LocalDate(2023, 1, 9);

        LocalDate next = ChartUtils.nextWorkingDayAfter(monday);

        assertEquals(new LocalDate(2023, 1, 10), next);
    }

    @Test
    void workItems_getWorkingDaysForWorkItems_UsesEarliestWorkItemDateWhenStartDateIsNull() {
        WorkItemType type = new WorkItemType("Todo");

        WorkItem item = new WorkItem(1, type);
        item.setDateAsString("Todo", "2023-01-05");

        LocalDate endDate = new LocalDate(2023, 1, 6);

        List<LocalDate> result = ChartUtils.getWorkingDaysForWorkItems(asList(item), null, endDate);

        assertEquals(asList(new LocalDate(2023, 1, 5), new LocalDate(2023, 1, 6)), result);
    }

    @Test
    void workItems_getWorkingDaysForWorkItems_UsesEndDateWhenNoWorkItemDatesExist() {
        WorkItemType type = new WorkItemType("Todo");

        WorkItem item = new WorkItem(1, type);

        LocalDate endDate = new LocalDate(2023, 1, 10);

        List<LocalDate> result = ChartUtils.getWorkingDaysForWorkItems(asList(item), null, endDate);

        assertEquals(asList(endDate), result);
    }

    @Test
    void firstDate_getFirstDate_UsesDatesFromAllPhases() {
        WorkItemType type = new WorkItemType("Todo", "Doing", "Done");

        WorkItem item = new WorkItem(1, type);

        item.setDateAsString("Doing", "2023-01-03");
        item.setDateAsString("Done", "2023-01-01");

        assertEquals(new LocalDate(2023, 1, 1), ChartUtils.getFirstDate(asList(item)));
    }
}
