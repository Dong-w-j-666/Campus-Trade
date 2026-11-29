package com.campustrade.report;

import java.util.List;

public record ReportQueueView(
        List<ReportView> items,
        long pendingCount,
        long highPriorityCount,
        long todayPassedCount,
        long todayRejectedCount
) {
}
