package com.campustrade.admin;

public record AdminCategoryView(
        long id,
        Long parentId,
        String parentName,
        String name,
        int sortNo,
        String status,
        long goodsCount
) {
}
