package com.campustrade.admin;

import com.campustrade.common.ApiException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminServiceTest {

    @Test
    void normalizesOptionalStatusFilters() {
        Set<String> statuses = Set.of("ACTIVE", "FROZEN");

        assertThat(AdminService.normalizeFilterStatus(null, statuses, "状态错误")).isNull();
        assertThat(AdminService.normalizeFilterStatus(" all ", statuses, "状态错误")).isNull();
        assertThat(AdminService.normalizeFilterStatus(" active ", statuses, "状态错误"))
                .isEqualTo("ACTIVE");
        assertThatThrownBy(
                () -> AdminService.normalizeFilterStatus("UNKNOWN", statuses, "状态错误")
        )
                .isInstanceOf(ApiException.class)
                .hasMessage("状态错误");
    }

    @Test
    void trimsAndValidatesAdministrativeReasons() {
        assertThat(AdminService.normalizeReason("  商品描述与实际不符  ", "处置原因"))
                .isEqualTo("商品描述与实际不符");
        assertThatThrownBy(() -> AdminService.normalizeReason("太短", "处置原因"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("至少需要 4 个字");
        assertThatThrownBy(() -> AdminService.normalizeReason("A".repeat(301), "处置原因"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("不能超过 300");
    }
}
