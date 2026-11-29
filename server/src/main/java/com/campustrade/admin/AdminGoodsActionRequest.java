package com.campustrade.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminGoodsActionRequest(
        @NotBlank(message = "请填写处置原因")
        @Size(min = 4, max = 300, message = "处置原因应为 4—300 个字")
        String reason
) {
}
