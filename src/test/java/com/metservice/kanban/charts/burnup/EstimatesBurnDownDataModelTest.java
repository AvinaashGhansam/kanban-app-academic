package com.metservice.kanban.charts.burnup;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.internal.Pair;
import com.metservice.kanban.model.EstimatesProject;
import com.metservice.kanban.model.WorkItem;
import com.metservice.kanban.model.WorkItemType;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.Test;

class EstimatesBurnDownDataModelTest {

    private WorkItem completedWorkItem(int id, int estimate, LocalDate completeDate) {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem item = new WorkItem(id, type);

        item.setAverageCaseEstimate(estimate);

        item.setDate("Backlog", completeDate.minusDays(1));

        item.setDate("Done", completeDate);

        return item;
    }

    private WorkItem unfinishedWorkItem(int id, int estimate) {

        WorkItemType type = new WorkItemType("Backlog", "Done");

        WorkItem item = new WorkItem(id, type);

        item.setAverageCaseEstimate(estimate);

        item.setDate("Backlog", new LocalDate(2023, 1, 1));

        return item;
    }

    @Test
    void budget_getBudgetEntries_ReturnsCumulativeBudgetValues() {

        EstimatesProject project = new EstimatesProject();

        Map<LocalDate, Integer> dayCosts = new TreeMap<LocalDate, Integer>();

        dayCosts.put(new LocalDate(2023, 1, 1), 100);

        dayCosts.put(new LocalDate(2023, 1, 2), 150);

        dayCosts.put(new LocalDate(2023, 1, 3), 50);

        project.setDayCosts(dayCosts);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(), project);

        List<Pair<Integer, LocalDate>> entries = model.getBudgetEntries();

        assertAll(
                () -> assertEquals(100, entries.get(0).first.intValue()),
                () -> assertEquals(250, entries.get(1).first.intValue()),
                () -> assertEquals(300, entries.get(2).first.intValue()));
    }

    @Test
    void budget_getRemainingFeaturePointForBudget_SubtractsOnlyFeaturesCompletedByBudgetDate() {

        WorkItem completedEarly = completedWorkItem(1, 10, new LocalDate(2023, 1, 10));

        WorkItem completedLate = completedWorkItem(2, 20, new LocalDate(2023, 1, 20));

        WorkItem unfinished = unfinishedWorkItem(3, 30);

        EstimatesProject project = new EstimatesProject();

        EstimatesBurnDownDataModel model =
                new EstimatesBurnDownDataModel(asList(completedEarly, completedLate, unfinished), project);

        Pair<Integer, LocalDate> budgetEntry = new Pair<Integer, LocalDate>(100, new LocalDate(2023, 1, 15));

        assertEquals(50, model.getRemainingFeaturePointForBudget(budgetEntry));
    }

    @Test
    void budget_getProjectedBudgetConsumedWithNoBudgetEntries_ReturnsBudgetTimesFive() {

        EstimatesProject project = new EstimatesProject();

        project.setBudget(1000);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(), project);

        assertEquals(5000, model.getProjectedBudgetConsumed());
    }

    @Test
    void budget_getProjectedBudgetConsumedWithNoCompletedWork_ReturnsBudgetTimesFive() {

        WorkItem unfinished = unfinishedWorkItem(1, 100);

        EstimatesProject project = new EstimatesProject();

        project.setBudget(1000);

        Map<LocalDate, Integer> dayCosts = new TreeMap<LocalDate, Integer>();

        dayCosts.put(new LocalDate(2023, 1, 10), 500);

        project.setDayCosts(dayCosts);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(unfinished), project);

        assertEquals(5000, model.getProjectedBudgetConsumed());
    }

    @Test
    void budget_getProjectedBudgetConsumed_CalculatesProjectionFromCompletedWork() {

        WorkItem completed = completedWorkItem(1, 20, new LocalDate(2023, 1, 10));

        WorkItem unfinished = unfinishedWorkItem(2, 80);

        EstimatesProject project = new EstimatesProject();

        project.setBudget(1000);

        Map<LocalDate, Integer> dayCosts = new TreeMap<LocalDate, Integer>();

        dayCosts.put(new LocalDate(2023, 1, 10), 400);

        project.setDayCosts(dayCosts);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(completed, unfinished), project);

        assertEquals(2000, model.getProjectedBudgetConsumed());
    }

    @Test
    void workItems_excludedItems_AreIgnoredInAllFeaturePointCalculations() {

        WorkItem included = completedWorkItem(1, 10, new LocalDate(2023, 1, 10));

        WorkItem excluded = completedWorkItem(2, 100, new LocalDate(2023, 1, 10));

        excluded.setExcluded(true);

        EstimatesProject project = new EstimatesProject();

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(included, excluded), project);

        assertEquals(10, model.getAllFeaturePoints());
    }

    @Test
    void featurePoints_getAllFeaturePoints_ReturnsSumOfEstimates() {

        WorkItem item1 = unfinishedWorkItem(1, 10);
        WorkItem item2 = unfinishedWorkItem(2, 20);

        EstimatesProject project = new EstimatesProject();

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(asList(item1, item2), project);

        assertEquals(30, model.getAllFeaturePoints());
    }

    @Test
    void budget_getLastBudgetEntry_ReturnsMostRecentEntry() {

        EstimatesProject project = new EstimatesProject();

        Map<LocalDate, Integer> costs = new TreeMap<>();

        costs.put(new LocalDate(2023, 1, 1), 100);
        costs.put(new LocalDate(2023, 1, 2), 200);

        project.setDayCosts(costs);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(List.of(), project);

        Pair<Integer, LocalDate> entry = model.getLastBudgedEntry();

        assertEquals(300, entry.first.intValue());
        assertEquals(new LocalDate(2023, 1, 2), entry.second);
    }

    @Test
    void budget_getBudget_ReturnsEstimateProjectBudget() {

        EstimatesProject project = new EstimatesProject();
        project.setBudget(1234);

        EstimatesBurnDownDataModel model = new EstimatesBurnDownDataModel(List.of(), project);

        assertEquals(1234, model.getBudget());
    }
}
