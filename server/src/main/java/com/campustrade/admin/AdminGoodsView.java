package com.campustrade.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminGoodsView(
        long id,
        String title,
        String imageUrl,
        BigDecimal price,
        String conditionLevel,
        String campus,
        String status,
        int viewCount,
        long sellerId,
        String sellerName,
        long categoryId,
        String categoryName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
