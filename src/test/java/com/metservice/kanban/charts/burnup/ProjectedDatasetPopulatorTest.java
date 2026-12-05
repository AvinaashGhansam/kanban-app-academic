package com.metservice.kanban.charts.burnup;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.jfree.data.category.DefaultCategoryDataset;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Test;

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
    void populateDataset_WhenNoProgress_AddsNoValues() {
        BurnUpDataModel model = mock(BurnUpDataModel.class);

        LocalDate currentDate = new LocalDate(2023, 1, 10);

        when(model.getCurrentDate()).thenReturn(currentDate);
        when(model.getTotalSizeOnDate(currentDate)).thenReturn(100);
        when(model.getCompletedSizeOnDate(currentDate)).thenReturn(0);
        when(model.getWorkingDays()).thenReturn(asList(new LocalDate(2023, 1, 9), currentDate));

        DefaultCategoryDataset dataset = new DefaultCategoryDataset();

        ProjectedDatasetPopulator populator = new ProjectedDatasetPopulator(model);

        populator.populateDataset(dataset);

        assertEquals(0, dataset.getRowCount());
    }

    @Test
    void populateDataset_WithSteadyProgress_AddsProjectedValues() {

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

        DefaultCategoryDataset dataset = new DefaultCategoryDataset();

        ProjectedDatasetPopulator populator = new ProjectedDatasetPopulator(model);

        populator.populateDataset(dataset);

        assertEquals(
                100.0,
                dataset.getValue(BurnUpChartSeriesNames.COMPLETE, new LocalDate(2023, 1, 17))
                        .doubleValue(),
                0.001);

        assertEquals(
                0.0,
                dataset.getValue(BurnUpChartSeriesNames.BACKLOG, new LocalDate(2023, 1, 17))
                        .doubleValue(),
                0.001);
    }
}
