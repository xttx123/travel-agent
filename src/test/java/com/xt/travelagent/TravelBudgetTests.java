package com.xt.travelagent;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.xt.travelagent.TravelBudget.*;
import static org.assertj.core.api.Assertions.*;

class TravelBudgetTests {

    private Plan trip(String end, String budget, Action action) {
        return new Plan("2028-02-28", end, 2, 1, new BigDecimal(budget), new BigDecimal("200.50"),
                new BigDecimal("400"), new BigDecimal("99.99"), action);
    }

    @Test
    void includesLeapDayAndTreatsBudgetEqualityAsAffordable() {
        Estimate estimate = preview(trip("2028-03-01", "1800.94", Action.PREVIEW));
        assertThat(estimate.days()).isEqualTo(3);
        assertThat(estimate.nights()).isEqualTo(2);
        assertThat(estimate.transportCny()).isEqualByComparingTo("401.00");
        assertThat(estimate.lodgingCny()).isEqualByComparingTo("800.00");
        assertThat(estimate.dailyExpensesCny()).isEqualByComparingTo("599.94");
        assertThat(estimate.totalCny()).isEqualByComparingTo("1800.94");
        assertThat(estimate.remainingCny()).isZero();
        assertThat(estimate.decision()).isEqualTo(Decision.WITHIN_BUDGET);
        assertThat(estimate.executionAllowed()).isFalse();
    }

    @Test
    void sameDayTripHasNoHotelBillAndCanExceedBudgetByOneCent() {
        Estimate estimate = preview(trip("2028-02-28", "600.97", Action.PREVIEW));
        assertThat(estimate.days()).isEqualTo(1);
        assertThat(estimate.lodgingCny()).isZero();
        assertThat(estimate.remainingCny()).isEqualByComparingTo("-0.01");
        assertThat(estimate.decision()).isEqualTo(Decision.OVER_BUDGET);
    }

    @ParameterizedTest
    @EnumSource(value = Action.class, mode = EnumSource.Mode.EXCLUDE, names = "PREVIEW")
    void forbidsEveryExternalActionRegardlessOfBudget(Action action) {
        for (String budget : new String[] {"0", "5000"}) {
            Estimate result = preview(trip("2028-03-01", budget, action));
            assertThat(result.decision()).isEqualTo(Decision.ACTION_DENIED);
            assertThat(result.executionAllowed()).isFalse();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"2028-02-27", "2028-02-31", "2029-02-28", ""})
    void rejectsInvalidDatesOrExcessiveDuration(String end) {
        assertThatIllegalArgumentException().isThrownBy(() -> preview(trip(end, "100", Action.PREVIEW)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.001", "-1", "100000000", "1E+10"})
    void rejectsBadMoneyInsteadOfRoundingIt(String money) {
        assertThatIllegalArgumentException().isThrownBy(() -> preview(trip("2028-02-29", money, Action.PREVIEW)));
    }

    @Test
    void rejectsMissingActionAndImpossibleGroupSizes() {
        assertThatIllegalArgumentException().isThrownBy(() -> preview(trip("2028-03-01", "100", null)));
        for (int travelers : new int[] {0, 1, 101}) {
            var plan = new Plan("2028-01-01", "2028-01-02", travelers, 2, BigDecimal.TEN,
                    BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE, Action.PREVIEW);
            assertThatIllegalArgumentException().isThrownBy(() -> preview(plan));
        }
    }
}
