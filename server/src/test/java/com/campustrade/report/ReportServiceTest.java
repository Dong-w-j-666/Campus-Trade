package com.campustrade.report;

import com.campustrade.common.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportServiceTest {

    @Test
    void raisesPriorityOnlyAfterThreePendingReporters() {
        assertThat(ReportService.needsPriorityRaise(0)).isFalse();
        assertThat(ReportService.needsPriorityRaise(2)).isFalse();
        assertThat(ReportService.needsPriorityRaise(3)).isTrue();
        assertThat(ReportService.needsPriorityRaise(5)).isTrue();
    }

    @Test
    void normalizesEvidenceAndRejectsUnsupportedTypes() {
        assertThat(ReportService.normalizeEvidence(" \r\n 虚假图片 \r\n"))
                .isEqualTo("虚假图片");
        assertThat(ReportService.normalizeEvidence("   ")).isNull();
        assertThat(ReportService.normalizeReportType(" 虚假描述 "))
                .isEqualTo("虚假描述");
        assertThatThrownBy(() -> ReportService.normalizeReportType("随意填写"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("举报类型");
    }

    @Test
    void buildsAuditLogForBothDecisions() {
        assertThat(ReportService.buildLogDetail("PASSED", "商品含违规内容"))
                .contains("商品已下架", "商品含违规内容");
        assertThat(ReportService.buildLogDetail("REJECTED", "证据不足"))
                .contains("商品保持原状态", "证据不足");
    }
}
