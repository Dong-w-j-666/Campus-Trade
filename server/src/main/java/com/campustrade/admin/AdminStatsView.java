package com.campustrade.admin;

import java.math.BigDecimal;

public record AdminStatsView(
        long totalUsers,
        long activeUsers,
        long frozenUsers,
        long pendingUsers,
        long totalGoods,
        long onSaleGoods,
        long lockedGoods,
        long soldGoods,
        long offShelfGoods,
        long pendingReports,
        long totalOrders,
        long finishedOrders,
        long enabledCategories,
        BigDecimal finishedTradeAmount,
        BigDecimal refundAmount,
        BigDecimal pendingSettlementAmount
) {
}
