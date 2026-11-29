package com.campustrade.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminUserView(
        long id,
        String studentNo,
        String realName,
        String phone,
        String roleCode,
        String roleName,
        String status,
        boolean certified,
        BigDecimal creditScore,
        String campus,
        long goodsCount,
        LocalDateTime createdAt
) {
}
