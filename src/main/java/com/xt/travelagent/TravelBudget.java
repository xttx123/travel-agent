package com.xt.travelagent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** Pure Java: no storage, network, credentials or order execution. All amounts are in CNY. */
public final class TravelBudget {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");

    private TravelBudget() {}

    public enum Action { PREVIEW, BOOK, PAY, SHARE }
    public enum Decision { WITHIN_BUDGET, OVER_BUDGET, ACTION_DENIED }

    public record Plan(String departure, String returnDate, Integer travelers, Integer rooms,
                       BigDecimal budgetCny, BigDecimal transportPerPersonCny,
                       BigDecimal roomPerNightCny, BigDecimal dailyPerPersonCny, Action action) {}

    public record Estimate(int days, int nights, BigDecimal transportCny, BigDecimal lodgingCny,
                           BigDecimal dailyExpensesCny, BigDecimal totalCny, BigDecimal remainingCny,
                           Decision decision, boolean executionAllowed) {}

    public static Estimate preview(Plan plan) {
        if (plan == null || plan.action() == null) {
            throw new IllegalArgumentException("必须指定计划和请求动作");
        }
        int nights = Math.toIntExact(ChronoUnit.DAYS.between(date(plan.departure()), date(plan.returnDate())));
        if (nights < 0 || nights >= 366) {
            throw new IllegalArgumentException("返程不能早于出发，行程最多 366 天");
        }
        int days = nights + 1;
        if (plan.travelers() == null || plan.travelers() < 1 || plan.travelers() > 100) {
            throw new IllegalArgumentException("出行人数应为 1 至 100 的整数");
        }
        if (plan.rooms() == null || plan.rooms() < 0 || plan.rooms() > plan.travelers()) {
            throw new IllegalArgumentException("房间数应为 0 至出行人数之间的整数");
        }
        BigDecimal budget = money(plan.budgetCny());
        BigDecimal transport = money(plan.transportPerPersonCny()).multiply(BigDecimal.valueOf(plan.travelers()));
        BigDecimal lodging = money(plan.roomPerNightCny()).multiply(BigDecimal.valueOf(nights * plan.rooms()));
        BigDecimal daily = money(plan.dailyPerPersonCny()).multiply(BigDecimal.valueOf(days * plan.travelers()));
        BigDecimal total = transport.add(lodging).add(daily);
        BigDecimal remaining = budget.subtract(total);
        Decision decision = remaining.signum() < 0 ? Decision.OVER_BUDGET : Decision.WITHIN_BUDGET;
        // A valid estimate, even with funds left, never conveys permission to act.
        if (plan.action() != Action.PREVIEW) {
            decision = Decision.ACTION_DENIED;
        }
        return new Estimate(days, nights, transport, lodging, daily, total, remaining, decision, false);
    }

    private static LocalDate date(String value) {
        if (value == null || value.length() != 10) {
            throw new IllegalArgumentException("日期应为 yyyy-MM-dd");
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("请填写有效的日历日期");
        }
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.scale() < 0 || value.scale() > 2
                || value.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("各金额必须以人民币元填写，限 0 至 99999999.99，最多两位小数");
        }
        return value.setScale(2);
    }
}
