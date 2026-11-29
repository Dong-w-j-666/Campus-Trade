package com.campustrade.admin;

import java.time.LocalDateTime;

public record AdminOperationView(
        long id,
        String operatorName,
        String opType,
        String targetType,
        Long targetId,
        String detail,
        String ip,
        LocalDateTime createdAt
) {
}
