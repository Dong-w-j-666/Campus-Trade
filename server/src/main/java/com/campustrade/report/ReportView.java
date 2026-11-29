package com.campustrade.report;

import java.time.LocalDateTime;

public record ReportView(
        long id,
        long goodsId,
        String goodsTitle,
        String goodsImage,
        String goodsStatus,
        String sellerName,
        String reporterName,
        boolean mine,
        String reportType,
        String evidence,
        String status,
        int priority,
        String handledByName,
        LocalDateTime handledAt,
        String resolution,
        LocalDateTime createdAt
) {
}
