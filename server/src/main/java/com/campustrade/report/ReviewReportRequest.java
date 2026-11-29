package com.campustrade.report;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReviewReportRequest(
        @NotBlank(message = "请选择审核结果")
        @Pattern(regexp = "PASSED|REJECTED", message = "审核结果不正确")
        String decision,

        @NotBlank(message = "请填写处理说明")
        @Size(max = 400, message = "处理说明不能超过 400 字")
        String resolution
) {
}
