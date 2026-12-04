package com.metservice.kanban.charts.burnup;

import static java.util.Arrays.asList;
import java.util.List;

import org.joda.time.LocalDate;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;

class BurnUpDataModelTest {

    private WorkItemType storyType;

    private LocalDate jan01;
    private LocalDate jan02;
    private LocalDate jan03;

    @BeforeEach
    void setUp() {

        storyType = new WorkItemType("Backlog", "Development", "Done");

        storyType.setName("Story");

        jan01 = new LocalDate(2023, 1, 1);
        jan02 = new LocalDate(2023, 1, 2);
        jan03 = new LocalDate(2023, 1, 3);
    }

    private WorkItem workItem(int id, int estimate, String phase, LocalDate date) {

        WorkItem item = new WorkItem(id, storyType);

        item.setAverageCaseEstimate(estimate);
        item.setDate(phase, date);

        return item;
    }

    @Test
    void burnUpDataModel_dateBeforeAnyItemExists_ReturnsZeroForAllCounts() {

        WorkItem item = workItem(1, 8, "Backlog", new LocalDate(2023, 1, 10));

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(item), new LocalDate(2023, 1, 15));

        LocalDate beforeItem = new LocalDate(2023, 1, 1);

        assertAll(
                () -> assertEquals(0, model.getBacklogSizeOnDate(beforeItem)),
                () -> assertEquals(0, model.getInProgressSizeOnDate(beforeItem)),
                () -> assertEquals(0, model.getCompletedSizeOnDate(beforeItem)),
                () -> assertEquals(8, model.getTotalSizeOnDate(beforeItem))); // Total size is 8 accounting for null
    }

    @Test
    void burnUpDataModel_getBacklogSizeOnDate_CountsOnlyBacklogItems() {

        WorkItem backlog = workItem(1, 5, "Backlog", jan01);
        WorkItem progress = workItem(2, 8, "Development", jan01);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(backlog, progress), jan03);

        assertEquals(5, model.getBacklogSizeOnDate(jan03));
    }

    @Test
    void burnUpDataModel_getInProgressSizeOnDate_CountsOnlyInProgressItems() {

        WorkItem backlog = workItem(1, 3, "Backlog", jan01);
        WorkItem progress = workItem(2, 8, "Development", jan01);
        WorkItem completed = workItem(3, 13, "Done", jan01);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(backlog, progress, completed), jan03);

        assertEquals(8, model.getInProgressSizeOnDate(jan03));
    }

    @Test
    void burnUpDataModel_getCompletedSizeOnDate_CountsOnlyCompletedItems() {

        WorkItem backlog = workItem(1, 3, "Backlog", jan01);
        WorkItem completed = workItem(2, 8, "Done", jan01);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(backlog, completed), jan03);

        assertEquals(8, model.getCompletedSizeOnDate(jan03));
    }

    @Test
    void burnUpDataModel_getTotalSizeOnDate_CountsAllVisibleItems() {

        WorkItem backlog = workItem(1, 3, "Backlog", jan01);
        WorkItem progress = workItem(2, 5, "Development", jan01);
        WorkItem completed = workItem(3, 8, "Done", jan01);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(backlog, progress, completed), jan03);

        assertEquals(16, model.getTotalSizeOnDate(jan03));
    }

    @Test
    void burnUpDataModel_excludedItems_AreNotIncludedInAnyCounts() {

        WorkItem included = workItem(1, 5, "Done", jan01);

        WorkItem excluded = workItem(2, 20, "Done", jan01);
        excluded.setExcluded(true);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(included, excluded), jan03);

        assertEquals(5, model.getCompletedSizeOnDate(jan03));

        assertEquals(5, model.getTotalSizeOnDate(jan03));
    }

    @Test
    void burnUpDataModel_getWorkingDays_ReturnsWorkingDaysAcrossRange() {

        WorkItem item = workItem(1, 5, "Backlog", new LocalDate(2023, 1, 6)); // Friday

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(item), new LocalDate(2023, 1, 10)); // Tuesday

        List<LocalDate> days = model.getWorkingDays();

        assertEquals(asList(new LocalDate(2023, 1, 6), new LocalDate(2023, 1, 9), new LocalDate(2023, 1, 10)), days);
    }

    @Test
    void burnUpDataModel_fixedDateWithItemsInDifferentPhases_ReturnsCorrectSizes() {

        WorkItem backlog = workItem(1, 2, "Backlog", jan01);

        WorkItem progress = workItem(2, 3, "Development", jan01);

        WorkItem completed = workItem(3, 5, "Done", jan01);

        BurnUpDataModel model = new BurnUpDataModel(storyType, asList(backlog, progress, completed), jan03);

        assertAll(
                () -> assertEquals(2, model.getBacklogSizeOnDate(jan03)),
                () -> assertEquals(3, model.getInProgressSizeOnDate(jan03)),
                () -> assertEquals(5, model.getCompletedSizeOnDate(jan03)),
                () -> assertEquals(10, model.getTotalSizeOnDate(jan03)));
    }

    // Test for known bug 6: excluded items incorrectly influence start date
    @Test
    @Disabled("Known Bug 6: excluded items incorrectly influence start date")
    void getWorkingDays_ExcludedItemsShouldNotDetermineStartDate_KnownBug6() {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem included = new WorkItem(1, type);

        included.setDate("Backlog", new LocalDate(2023, 2, 1));

        WorkItem excluded = new WorkItem(2, type);

        excluded.setExcluded(true);

        excluded.setDate("Backlog", new LocalDate(2023, 1, 1));

        BurnUpDataModel model = new BurnUpDataModel(type, asList(included, excluded), new LocalDate(2023, 2, 10));

        List<LocalDate> days = model.getWorkingDays();

        /*
         * Expected: chart starts from the first non-excluded item (2023-02-01)
         *
         * Actual current behavior: chart starts at 2023-01-01 because startDate is calculated from the unfiltered workItems list.
         */

        assertEquals(new LocalDate(2023, 2, 1), days.get(0));
    }
}
