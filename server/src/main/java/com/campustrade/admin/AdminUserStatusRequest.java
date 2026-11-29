package com.campustrade.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminUserStatusRequest(
        @NotBlank(message = "请选择账号状态")
        String status,
        @NotBlank(message = "请填写处置原因")
        @Size(min = 4, max = 300, message = "处置原因应为 4—300 个字")
        String reason
) {
}
