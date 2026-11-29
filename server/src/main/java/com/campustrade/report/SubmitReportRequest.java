package com.campustrade.report;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitReportRequest(
        @NotNull(message = "请选择要举报的商品")
        Long goodsId,

        @NotBlank(message = "请选择举报类型")
        @Size(max = 30, message = "举报类型过长")
        String reportType,

        @Size(max = 500, message = "补充说明不能超过 500 字")
        String evidence
) {
}
