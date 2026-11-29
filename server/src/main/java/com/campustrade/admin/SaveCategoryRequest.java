package com.campustrade.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveCategoryRequest(
        Long parentId,
        @NotBlank(message = "请填写分类名称")
        @Size(max = 50, message = "分类名称不能超过 50 个字")
        String name,
        @NotNull(message = "请填写排序号")
        @Min(value = 0, message = "排序号不能小于 0")
        @Max(value = 9999, message = "排序号不能大于 9999")
        Integer sortNo,
        @NotBlank(message = "请选择分类状态")
        String status
) {
}
