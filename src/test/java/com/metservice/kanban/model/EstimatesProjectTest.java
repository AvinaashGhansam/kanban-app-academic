package com.metservice.kanban.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.joda.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Unit tests for EstimatesProject.
 *
 * EstimatesProject turns a list of planned features, the cost so far and a cost per point into a cumulative cost
 * for each feature, and flags the features that go over budget. The fixture used by most tests is three planned
 * features with average-case estimates of 3, 5 and 2 points, a cost per point of 100 and a cost so far of 400 (150 on
 * 29 February 2012 and 250 on 1 March 2012), which gives cumulative average-case costs of 700, 1200 and 1400. The
 * tests are selected as follows:
 *
 *   the accessors: the defaults of a new project and what each setter stores;
 *   getCostSoFar: no days, one day and several days, and a replaced map;
 *   getCostPerPointSoFar: by boundary values on the cost and the completed points, including no completed
 *   points (no division by zero) and rounding at one half;
 *   getFeature: a planned feature at the first, middle and last position, an unknown id, a completed
 *   feature, and no features;
 *   getBudgetEntries: no planned features, completed features only, one entry per planned feature in
 *   order, the average-case arithmetic, a missing cost so far or cost per point, and the worst-case buffer, whose
 *   variances are added before the square root is taken;
 *   the over-budget flags: a budget just below, equal to and just above each cumulative cost, because a cost equal
 *   to the budget is not an overrun, and the average-case and worst-case flags are checked separately;
 *   setKanbanProject(null): clears the planned and completed features.
 *
 * Planned features can only be added through setKanbanProject, which needs a whole project, so the tests
 * add them to the private list by reflection. Completed features are added through the public
 * getCompletedFeatures list. setKanbanProject with a real project is not covered.
 */
class EstimatesProjectTest {

    private static final String BACKLOG = "Backlog";
    private static final String IN_PROGRESS = "In Progress";
    private static final String COMPLETED = "Completed";

    private final WorkItemType type = new WorkItemType(BACKLOG, IN_PROGRESS, COMPLETED);

    private EstimatesProject project;

    @BeforeEach
    void createProject() {
        project = new EstimatesProject();
    }

    private WorkItem makeFeature(int id, int averageCase, int worstCase) {
        WorkItem feature = new WorkItem(id, WorkItem.ROOT_WORK_ITEM_ID, type);
        feature.setAverageCaseEstimate(averageCase);
        feature.setWorstCaseEstimate(worstCase);
        return feature;
    }

    @SuppressWarnings("unchecked")
    private void plan(WorkItem... features) {
        try {
            Field field = EstimatesProject.class.getDeclaredField("plannedFeatures");
            field.setAccessible(true);
            ((List<WorkItem>) field.get(project)).addAll(Arrays.asList(features));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<WorkItem> planThreeFeatures() {
        List<WorkItem> features = List.of(makeFeature(1, 3, 9), makeFeature(2, 5, 11), makeFeature(3, 2, 5));
        plan(features.toArray(new WorkItem[0]));
        project.setEstimatedCostPerPoint(100);
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), 150, new LocalDate(2012, 3, 1), 250));
        return features;
    }

    private static boolean overBudgetInAverageCase(EstimatesBudgetEntry entry) {
        return entry.isOverBudgetInAverageCase();
    }

    private static boolean overBudgetInWorstCase(EstimatesBudgetEntry entry) {
        return entry.isOverBudgetInWorstCase();
    }

    @Test
    void newProject_HasEmptyDefaults() {
        assertThat(project.getBudget()).isZero();
        assertThat(project.getEstimatedCostPerPoint()).isZero();
        assertThat(project.getProjectName()).isNull();
        assertThat(project.getKanbanProject()).isNull();
        assertThat(project.getDayCosts()).isEmpty();
        assertThat(project.getCompletedFeatures()).isEmpty();
        assertThat(project.getCostSoFar()).isZero();
        assertThat(project.getCostPerPointSoFar()).isZero();
        assertThat(project.getBudgetEntries()).isEmpty();
    }

    @Test
    void setBudget_Value_IsReturnedByGetBudget() {
        project.setBudget(1000);

        assertThat(project.getBudget()).isEqualTo(1000);
    }

    @Test
    void setEstimatedCostPerPoint_Value_IsReturnedByGetEstimatedCostPerPoint() {
        project.setEstimatedCostPerPoint(100);

        assertThat(project.getEstimatedCostPerPoint()).isEqualTo(100);
    }

    @Test
    void setProjectName_Value_IsReturnedByGetProjectName() {
        project.setProjectName("Kanban");

        assertThat(project.getProjectName()).isEqualTo("Kanban");
    }

    @Test
    void setDayCosts_Map_IsReturnedByGetDayCosts() {
        Map<LocalDate, Integer> dayCosts = Map.of(new LocalDate(2012, 2, 29), 150);

        project.setDayCosts(dayCosts);

        assertThat(project.getDayCosts()).isSameAs(dayCosts);
    }

    @Test
    void getCostSoFar_OneDay_ReturnsThatCost() {
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), 150));

        assertThat(project.getCostSoFar()).isEqualTo(150);
    }

    @Test
    void getCostSoFar_SeveralDays_ReturnsSum() {
        project.setDayCosts(Map.of(
                new LocalDate(2012, 2, 29), 150,
                new LocalDate(2012, 3, 1), 250,
                new LocalDate(2013, 3, 4), 100));

        assertThat(project.getCostSoFar()).isEqualTo(500);
    }

    @Test
    void getCostSoFar_DayCostsReplaced_UsesTheNewMap() {
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), 150));

        project.setDayCosts(Map.of(new LocalDate(2013, 3, 4), 70));

        assertThat(project.getCostSoFar()).isEqualTo(70);
    }

    @ParameterizedTest(name = "cost {0} over {1} points is {2}")
    @CsvSource({"1000,7,143", "5,2,3", "4,2,2", "0,5,0", "100,0,0", "1,3,0", "2,3,1"})
    void getCostPerPointSoFar_CostAndCompletedPoints_ReturnsRoundedCostPerPoint(int cost, int points, int expected) {
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), cost));
        project.getCompletedFeatures().add(makeFeature(1, points, points));

        assertThat(project.getCostPerPointSoFar()).isEqualTo(expected);
    }

    @Test
    void getCostPerPointSoFar_NoCompletedFeatures_ReturnsZero() {
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), 150));

        assertThat(project.getCostPerPointSoFar()).isZero();
    }

    @Test
    void getCostPerPointSoFar_SeveralCompletedFeatures_DividesBySumOfTheirPoints() {
        project.setDayCosts(Map.of(new LocalDate(2012, 2, 29), 700));
        project.getCompletedFeatures().add(makeFeature(1, 3, 3));
        project.getCompletedFeatures().add(makeFeature(2, 4, 4));

        assertThat(project.getCostPerPointSoFar()).isEqualTo(100);
    }

    @Test
    void getFeature_PlannedFeature_ReturnsIt() {
        List<WorkItem> features = planThreeFeatures();

        assertThat(project.getFeature(1)).isSameAs(features.get(0));
        assertThat(project.getFeature(2)).isSameAs(features.get(1));
        assertThat(project.getFeature(3)).isSameAs(features.get(2));
    }

    @Test
    void getFeature_UnknownId_ThrowsNoSuchElementExceptionNamingId() {
        planThreeFeatures();

        assertThatThrownBy(() -> project.getFeature(99))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("feature id = 99");
    }

    @Test
    void getFeature_CompletedFeature_ThrowsNoSuchElementException() {
        project.getCompletedFeatures().add(makeFeature(7, 3, 3));

        assertThatThrownBy(() -> project.getFeature(7)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void getFeature_NoFeatures_ThrowsNoSuchElementException() {
        assertThatThrownBy(() -> project.getFeature(1)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void getBudgetEntries_NoPlannedFeatures_ReturnsEmptyList() {
        project.setEstimatedCostPerPoint(100);

        assertThat(project.getBudgetEntries()).isEmpty();
    }

    @Test
    void getBudgetEntries_CompletedFeaturesOnly_ReturnsEmptyList() {
        project.getCompletedFeatures().add(makeFeature(1, 3, 3));

        assertThat(project.getBudgetEntries()).isEmpty();
    }

    @Test
    void getBudgetEntries_PlannedFeatures_ReturnsOneEntryPerFeatureInOrder() {
        planThreeFeatures();

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        assertThat(entries.stream().map(entry -> entry.getFeature().getId()).toList())
                .containsExactly(1, 2, 3);
    }

    @Test
    void getBudgetEntries_AverageCase_AddsCostSoFarToCumulativePointsTimesCostPerPoint() {
        planThreeFeatures();

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        assertThat(entries.stream()
                        .map(EstimatesBudgetEntry::getAverageCaseCumulativeCost)
                        .toList())
                .containsExactly(700, 1200, 1400);
    }

    @Test
    void getBudgetEntries_NoCostSoFar_AverageCaseStartsFromZero() {
        planThreeFeatures();
        project.setDayCosts(Map.of());

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        assertThat(entries.stream()
                        .map(EstimatesBudgetEntry::getAverageCaseCumulativeCost)
                        .toList())
                .containsExactly(300, 800, 1000);
    }

    @Test
    void getBudgetEntries_CostPerPointZero_EveryCostEqualsCostSoFar() {
        planThreeFeatures();
        project.setEstimatedCostPerPoint(0);

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        assertThat(entries.stream()
                        .map(EstimatesBudgetEntry::getAverageCaseCumulativeCost)
                        .toList())
                .containsExactly(400, 400, 400);
        assertThat(entries.stream()
                        .map(EstimatesBudgetEntry::getWorstCaseCumulativeCost)
                        .toList())
                .containsExactly(400, 400, 400);
    }

    @Test
    void getBudgetEntries_WorstCase_AddsVariancesBeforeTakingTheSquareRoot() {
        List<WorkItem> features = planThreeFeatures();

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        int cumulativeVariance = 0;
        for (int i = 0; i < features.size(); i++) {
            cumulativeVariance += features.get(i).getVariance();
            int buffer = (int) Math.round(Math.sqrt(cumulativeVariance) * 100);
            EstimatesBudgetEntry entry = entries.get(i);
            assertThat(entry.getWorstCaseCumulativeCost() - entry.getAverageCaseCumulativeCost())
                    .as("buffer of feature " + features.get(i).getId())
                    .isEqualTo(buffer);
        }
    }

    @Test
    void getBudgetEntries_WorstCase_IsNeverBelowAverageCase() {
        planThreeFeatures();

        for (EstimatesBudgetEntry entry : project.getBudgetEntries()) {
            assertThat(entry.getWorstCaseCumulativeCost()).isGreaterThanOrEqualTo(entry.getAverageCaseCumulativeCost());
        }
    }

    @ParameterizedTest(name = "budget {0}: over {1}, {2}, {3}")
    @CsvSource({
        "0,true,true,true",
        "699,true,true,true",
        "700,false,true,true",
        "1199,false,true,true",
        "1200,false,false,true",
        "1399,false,false,true",
        "1400,false,false,false",
        "5000,false,false,false"
    })
    void getBudgetEntries_Budget_FlagsEntriesWhoseAverageCaseCostIsAboveIt(
            int budget, boolean first, boolean second, boolean third) {
        planThreeFeatures();
        project.setBudget(budget);

        List<EstimatesBudgetEntry> entries = project.getBudgetEntries();

        assertThat(entries.stream()
                        .map(EstimatesProjectTest::overBudgetInAverageCase)
                        .toList())
                .containsExactly(first, second, third);
    }

    @Test
    void getBudgetEntries_WorstCaseCostEqualToBudget_IsNotOverBudget() {
        planThreeFeatures();
        int worstCaseCost = project.getBudgetEntries().get(0).getWorstCaseCumulativeCost();

        project.setBudget(worstCaseCost);

        assertThat(overBudgetInWorstCase(project.getBudgetEntries().get(0))).isFalse();
    }

    @Test
    void getBudgetEntries_WorstCaseCostOneAboveBudget_IsOverBudget() {
        planThreeFeatures();
        int worstCaseCost = project.getBudgetEntries().get(0).getWorstCaseCumulativeCost();

        project.setBudget(worstCaseCost - 1);

        assertThat(overBudgetInWorstCase(project.getBudgetEntries().get(0))).isTrue();
    }

    @Test
    void getBudgetEntries_AverageCaseCostEqualToBudget_WorstCaseFlagFollowsItsOwnCost() {
        planThreeFeatures();
        project.setBudget(700);

        EstimatesBudgetEntry first = project.getBudgetEntries().get(0);

        assertThat(overBudgetInAverageCase(first)).isFalse();
        assertThat(overBudgetInWorstCase(first)).isEqualTo(first.getWorstCaseCumulativeCost() > 700);
    }

    @Test
    void getBudgetEntries_CalledTwice_ReturnsTheSameCostsAndFlags() {
        planThreeFeatures();
        project.setBudget(1200);

        List<EstimatesBudgetEntry> first = project.getBudgetEntries();
        List<EstimatesBudgetEntry> second = project.getBudgetEntries();

        assertThat(second).isNotSameAs(first);
        for (int i = 0; i < first.size(); i++) {
            assertThat(second.get(i).getAverageCaseCumulativeCost())
                    .isEqualTo(first.get(i).getAverageCaseCumulativeCost());
            assertThat(second.get(i).getWorstCaseCumulativeCost())
                    .isEqualTo(first.get(i).getWorstCaseCumulativeCost());
            assertThat(overBudgetInAverageCase(second.get(i))).isEqualTo(overBudgetInAverageCase(first.get(i)));
            assertThat(overBudgetInWorstCase(second.get(i))).isEqualTo(overBudgetInWorstCase(first.get(i)));
        }
    }

    @Test
    void setKanbanProject_Null_ClearsPlannedAndCompletedFeatures() {
        planThreeFeatures();
        project.getCompletedFeatures().add(makeFeature(9, 4, 4));

        project.setKanbanProject(null);

        assertThat(project.getKanbanProject()).isNull();
        assertThat(project.getCompletedFeatures()).isEmpty();
        assertThat(project.getBudgetEntries()).isEmpty();
        assertThatThrownBy(() -> project.getFeature(1)).isInstanceOf(NoSuchElementException.class);
    }
}
