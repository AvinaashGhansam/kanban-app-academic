package com.metservice.kanban.charts.burnup;

import static java.util.Arrays.asList;

import org.joda.time.LocalDate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProjectedDatasetPopulatorTest {

    @Test
    void getProjectedEndDate_WhenNoProgress_ReturnsNull() {

        BurnUpDataModel model = mock(BurnUpDataModel.class);

        LocalDate currentDate = new LocalDate(2023, 1, 10);

        when(model.getCurrentDate()).thenReturn(currentDate);

        when(model.getTotalSizeOnDate(currentDate)).thenReturn(100);

        when(model.getCompletedSizeOnDate(currentDate)).thenReturn(0);

        when(model.getWorkingDays()).thenReturn(asList(new LocalDate(2023, 1, 9), currentDate));

        ProjectedDatasetPopulator populator = new ProjectedDatasetPopulator(model);

        assertNull(populator.getProjectedEndDate());
    }

    @Test
    void getProjectedEndDate_WithSteadyProgress_ReturnsExpectedDate() {

        BurnUpDataModel model = mock(BurnUpDataModel.class);

        LocalDate currentDate = new LocalDate(2023, 1, 10);

        when(model.getCurrentDate()).thenReturn(currentDate);

        when(model.getTotalSizeOnDate(currentDate)).thenReturn(100);

        when(model.getCompletedSizeOnDate(currentDate)).thenReturn(50);

        when(model.getWorkingDays())
                .thenReturn(asList(
                        new LocalDate(2023, 1, 3),
                        new LocalDate(2023, 1, 4),
                        new LocalDate(2023, 1, 5),
                        new LocalDate(2023, 1, 6),
                        new LocalDate(2023, 1, 9),
                        currentDate));

        ProjectedDatasetPopulator populator = new ProjectedDatasetPopulator(model);

        LocalDate projectedEndDate = populator.getProjectedEndDate();

        assertEquals(new LocalDate(2023, 1, 17), projectedEndDate);
    }

    @Test
    @Disabled("Known Bug 4: 0.0 / 0 produces NaN which bypasses the <= 0 guard")
    void getProjectedEndDate_WhenOnlyOneWorkingDayAndNoProgress_ReturnsNull() {

        BurnUpDataModel model = mock(BurnUpDataModel.class);

        LocalDate currentDate = new LocalDate(2023, 1, 10);

        when(model.getCurrentDate()).thenReturn(currentDate);

        when(model.getTotalSizeOnDate(currentDate)).thenReturn(100);

        when(model.getCompletedSizeOnDate(currentDate)).thenReturn(0);

        /*
         * One working day => elapsedDays = 0.
         *
         * workingDays.size() - 1 = 0 -> 0.0 / 0 => NaN
         */

        when(model.getWorkingDays()).thenReturn(asList(currentDate));

        ProjectedDatasetPopulator populator = new ProjectedDatasetPopulator(model);

        assertNull(populator.getProjectedEndDate());
    }
}
