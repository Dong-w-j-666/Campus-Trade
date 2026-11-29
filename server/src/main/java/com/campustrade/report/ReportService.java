package com.campustrade.report;

import com.campustrade.common.ApiException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ReportService {

    static final Set<String> ALLOWED_TYPES = Set.of(
            "违禁品",
            "虚假描述",
            "交易欺诈",
            "侵权盗图",
            "恶意定价",
            "其他"
    );

    private static final Set<String> STATUSES = Set.of("PENDING", "PASSED", "REJECTED");

    private static final String REPORT_SELECT = """
            SELECT r.report_id, r.goods_id, r.reporter_id, r.report_type, r.evidence,
                   r.status, r.priority, r.handled_at, r.created_at,
                   g.title AS goods_title, g.status AS goods_status,
                   seller.real_name AS seller_name,
                   reporter.real_name AS reporter_name,
                   handler.real_name AS handler_name,
                   (SELECT gi.image_url
                    FROM t_goods_image gi
                    WHERE gi.goods_id = g.goods_id
                    ORDER BY gi.sort_no
                    LIMIT 1) AS goods_image,
                   (SELECT ol.detail
                    FROM t_operation_log ol
                    WHERE ol.target_type = 'REPORT'
                      AND ol.target_id = r.report_id
                      AND ol.op_type = 'AUDIT_REPORT'
                    ORDER BY ol.log_id DESC
                    LIMIT 1) AS resolution
            FROM t_report r
            JOIN t_goods g ON g.goods_id = r.goods_id
            JOIN t_user seller ON seller.user_id = g.seller_id
            JOIN t_user reporter ON reporter.user_id = r.reporter_id
            LEFT JOIN t_user handler ON handler.user_id = r.handled_by
            """;

    private final RowMapper<ReportView> reportMapper = (resultSet, rowNum) -> new ReportView(
            resultSet.getLong("report_id"),
            resultSet.getLong("goods_id"),
            resultSet.getString("goods_title"),
            resultSet.getString("goods_image"),
            resultSet.getString("goods_status"),
            resultSet.getString("seller_name"),
            resultSet.getString("reporter_name"),
            false,
            resultSet.getString("report_type"),
            resultSet.getString("evidence"),
            resultSet.getString("status"),
            resultSet.getInt("priority"),
            resultSet.getString("handler_name"),
            resultSet.getTimestamp("handled_at") == null
                    ? null
                    : resultSet.getTimestamp("handled_at").toLocalDateTime(),
            resultSet.getString("resolution"),
            resultSet.getTimestamp("created_at").toLocalDateTime()
    );

    private final JdbcTemplate jdbcTemplate;

    public ReportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public ReportView submit(long reporterId, SubmitReportRequest request) {
        String reportType = normalizeReportType(request.reportType());
        String evidence = normalizeEvidence(request.evidence());
        ReportGoods goods = lockGoods(request.goodsId());

        if (goods.sellerId() == reporterId) {
            throw ApiException.badRequest("不能举报自己发布的商品");
        }
        if (!"ON_SALE".equals(goods.status())) {
            throw ApiException.conflict("只有仍在出售的商品可以举报");
        }

        Integer duplicateCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_report
                WHERE goods_id = ? AND reporter_id = ?
                """,
                Integer.class,
                request.goodsId(),
                reporterId
        );
        if (duplicateCount != null && duplicateCount > 0) {
            throw ApiException.conflict("你已举报过该商品，请勿重复提交");
        }

        jdbcTemplate.update(
                """
                INSERT INTO t_report
                  (goods_id, reporter_id, report_type, evidence, status, priority)
                VALUES (?, ?, ?, ?, 'PENDING', 1)
                """,
                request.goodsId(),
                reporterId,
                reportType,
                evidence
        );
        Long reportId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (reportId == null) {
            throw new IllegalStateException("Unable to read generated report id");
        }

        Long pendingReporters = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(DISTINCT reporter_id)
                FROM t_report
                WHERE goods_id = ? AND status = 'PENDING'
                """,
                Long.class,
                request.goodsId()
        );
        if (needsPriorityRaise(pendingReporters == null ? 0 : pendingReporters)) {
            jdbcTemplate.update(
                """
                UPDATE t_report
                SET priority = 2
                WHERE goods_id = ? AND status = 'PENDING'
                """,
                request.goodsId()
            );
        }
        return findReport(reportId, reporterId);
    }

    public List<ReportView> mine(long reporterId) {
        return jdbcTemplate.query(
                REPORT_SELECT + """
                 WHERE r.reporter_id = ?
                 ORDER BY r.created_at DESC, r.report_id DESC
                 LIMIT 100
                 """,
                reportMapper,
                reporterId
        ).stream().map(report -> withMine(report, true)).toList();
    }

    public ReportQueueView queue(long moderatorId, String status) {
        requireModerator(moderatorId);
        String normalizedStatus = normalizeStatus(status);
        String condition = normalizedStatus == null
                ? " ORDER BY r.priority DESC, r.created_at DESC, r.report_id DESC LIMIT 200"
                : " WHERE r.status = ? ORDER BY r.priority DESC, r.created_at ASC, r.report_id ASC LIMIT 200";
        List<Object> parameters = normalizedStatus == null
                ? List.of()
                : List.of(normalizedStatus);
        List<ReportView> reports = jdbcTemplate.query(
                REPORT_SELECT + condition,
                reportMapper,
                parameters.toArray()
        );

        Long pending = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_report WHERE status = 'PENDING'",
                Long.class
        );
        Long highPriority = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_report WHERE status = 'PENDING' AND priority = 2",
                Long.class
        );
        Long passedToday = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_report
                WHERE status = 'PASSED' AND handled_at >= CURRENT_DATE()
                """,
                Long.class
        );
        Long rejectedToday = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_report
                WHERE status = 'REJECTED' AND handled_at >= CURRENT_DATE()
                """,
                Long.class
        );
        return new ReportQueueView(
                reports,
                valueOrZero(pending),
                valueOrZero(highPriority),
                valueOrZero(passedToday),
                valueOrZero(rejectedToday)
        );
    }

    @Transactional
    public ReportView review(long reportId, long moderatorId, ReviewReportRequest request) {
        requireModerator(moderatorId);
        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        if (!"PASSED".equals(decision) && !"REJECTED".equals(decision)) {
            throw ApiException.badRequest("审核结果不正确");
        }
        String resolution = normalizeResolution(request.resolution());
        ReportTarget target = lockReport(reportId);
        if (!"PENDING".equals(target.reportStatus())) {
            throw ApiException.conflict("该举报已经处理，请刷新列表");
        }
        if ("PASSED".equals(decision)
                && ("LOCKED".equals(target.goodsStatus()) || "SOLD".equals(target.goodsStatus()))) {
            throw ApiException.conflict("商品已进入订单流程，请先处理订单纠纷后再下架");
        }

        jdbcTemplate.update(
                """
                UPDATE t_report
                SET status = ?, handled_by = ?, handled_at = CURRENT_TIMESTAMP
                WHERE report_id = ? AND status = 'PENDING'
                """,
                decision,
                moderatorId,
                reportId
        );

        List<RelatedReport> relatedReports = List.of();
        if ("PASSED".equals(decision)) {
            relatedReports = jdbcTemplate.query(
                    """
                    SELECT report_id, reporter_id
                    FROM t_report
                    WHERE goods_id = ? AND status = 'PENDING'
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new RelatedReport(
                            resultSet.getLong("report_id"),
                            resultSet.getLong("reporter_id")
                    ),
                    target.goodsId()
            );
            for (RelatedReport related : relatedReports) {
                jdbcTemplate.update(
                        """
                        UPDATE t_report
                        SET status = 'PASSED', handled_by = ?, handled_at = CURRENT_TIMESTAMP
                        WHERE report_id = ? AND status = 'PENDING'
                        """,
                        moderatorId,
                        related.reportId()
                );
            }
            jdbcTemplate.update(
                """
                UPDATE t_goods
                SET status = 'OFF_SHELF'
                WHERE goods_id = ? AND status IN ('ON_SALE', 'PENDING')
                """,
                target.goodsId()
            );
        }

        String detail = buildLogDetail(decision, resolution);
        insertAuditLog(moderatorId, reportId, detail);
        for (RelatedReport related : relatedReports) {
            insertAuditLog(moderatorId, related.reportId(), detail);
        }
        notifyParticipants(
                moderatorId,
                target,
                decision,
                resolution,
                relatedReports
        );
        return findReport(reportId, moderatorId);
    }

    static String normalizeReportType(String reportType) {
        String value = reportType == null ? "" : reportType.trim();
        if (!ALLOWED_TYPES.contains(value)) {
            throw ApiException.badRequest("请选择支持的举报类型");
        }
        return value;
    }

    static String normalizeEvidence(String evidence) {
        if (evidence == null || evidence.isBlank()) {
            return null;
        }
        String value = evidence.replace("\r\n", "\n").replace('\r', '\n').strip();
        if (value.length() > 500) {
            throw ApiException.badRequest("补充说明不能超过 500 字");
        }
        return value;
    }

    static boolean needsPriorityRaise(long pendingReporterCount) {
        return pendingReporterCount >= 3;
    }

    static String buildLogDetail(String decision, String resolution) {
        String prefix = "PASSED".equals(decision)
                ? "举报审核成立，商品已下架。"
                : "举报审核不成立，商品保持原状态。";
        return truncate(prefix + "处理说明：" + resolution, 500);
    }

    private void notifyParticipants(
            long moderatorId,
            ReportTarget target,
            String decision,
            String resolution,
            List<RelatedReport> relatedReports
    ) {
        String result = "PASSED".equals(decision) ? "审核成立，商品已下架" : "审核不成立，商品保持原状态";
        String reporterContent = truncate(
                "你对商品“" + target.goodsTitle() + "”的举报已处理：" + result
                        + "。处理说明：" + resolution,
                500
        );
        List<Long> reporterIds = new ArrayList<>();
        reporterIds.add(target.reporterId());
        for (RelatedReport related : relatedReports) {
            if (!reporterIds.contains(related.reporterId())) {
                reporterIds.add(related.reporterId());
            }
        }
        for (long reporterId : reporterIds) {
            insertSystemMessage(moderatorId, reporterId, reporterContent);
        }

        if ("PASSED".equals(decision)) {
            String sellerContent = truncate(
                    "你的商品“" + target.goodsTitle() + "”因举报审核成立已下架。处理说明：" + resolution,
                    500
            );
            insertSystemMessage(moderatorId, target.sellerId(), sellerContent);
        }
    }

    private void insertAuditLog(long moderatorId, long reportId, String detail) {
        jdbcTemplate.update(
                """
                INSERT INTO t_operation_log
                  (operator_id, op_type, target_type, target_id, detail, ip)
                VALUES (?, 'AUDIT_REPORT', 'REPORT', ?, ?, ?)
                """,
                moderatorId,
                reportId,
                detail,
                "server"
        );
    }

    private void insertSystemMessage(long senderId, long receiverId, String content) {
        jdbcTemplate.update(
                """
                INSERT INTO t_message
                  (sender_id, receiver_id, order_id, msg_type, content, is_read)
                VALUES (?, ?, NULL, 'SYSTEM', ?, 0)
                """,
                senderId,
                receiverId,
                content
        );
    }

    private void requireModerator(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_user u
                JOIN t_role r ON r.role_code = u.role_code
                JOIN t_role_permission rp ON rp.role_id = r.role_id
                JOIN t_permission p ON p.permission_id = rp.permission_id
                WHERE u.user_id = ?
                  AND u.status = 'ACTIVE'
                  AND p.perm_code = 'report:handle'
                """,
                Integer.class,
                userId
        );
        if (count == null || count == 0) {
            throw ApiException.forbidden("只有管理员或内容审核员可以处理举报");
        }
    }

    private ReportGoods lockGoods(long goodsId) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT goods_id, seller_id, status
                    FROM t_goods
                    WHERE goods_id = ?
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new ReportGoods(
                            resultSet.getLong("goods_id"),
                            resultSet.getLong("seller_id"),
                            resultSet.getString("status")
                    ),
                    goodsId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw ApiException.notFound("被举报商品不存在");
        }
    }

    private ReportTarget lockReport(long reportId) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT r.report_id, r.reporter_id, r.status AS report_status,
                           g.goods_id, g.title AS goods_title, g.status AS goods_status,
                           g.seller_id
                    FROM t_report r
                    JOIN t_goods g ON g.goods_id = r.goods_id
                    WHERE r.report_id = ?
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new ReportTarget(
                            resultSet.getLong("report_id"),
                            resultSet.getLong("reporter_id"),
                            resultSet.getString("report_status"),
                            resultSet.getString("goods_title"),
                            resultSet.getString("goods_status"),
                            resultSet.getLong("goods_id"),
                            resultSet.getLong("seller_id")
                    ),
                    reportId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw ApiException.notFound("举报记录不存在");
        }
    }

    private ReportView findReport(long reportId, long requesterId) {
        List<ReportView> reports = jdbcTemplate.query(
                REPORT_SELECT + " WHERE r.report_id = ?",
                reportMapper,
                reportId
        );
        if (reports.isEmpty()) {
            throw ApiException.notFound("举报记录不存在");
        }
        boolean mine = Boolean.TRUE.equals(
                jdbcTemplate.queryForObject(
                        "SELECT reporter_id = ? FROM t_report WHERE report_id = ?",
                        Boolean.class,
                        requesterId,
                        reportId
                )
        );
        return withMine(reports.getFirst(), mine);
    }

    private ReportView withMine(ReportView report, boolean mine) {
        return new ReportView(
                report.id(),
                report.goodsId(),
                report.goodsTitle(),
                report.goodsImage(),
                report.goodsStatus(),
                report.sellerName(),
                report.reporterName(),
                mine,
                report.reportType(),
                report.evidence(),
                report.status(),
                report.priority(),
                report.handledByName(),
                report.handledAt(),
                report.resolution(),
                report.createdAt()
        );
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        if (!STATUSES.contains(value)) {
            throw ApiException.badRequest("举报状态不正确");
        }
        return value;
    }

    private String normalizeResolution(String resolution) {
        String value = resolution == null ? "" : resolution.strip();
        if (value.isBlank()) {
            throw ApiException.badRequest("请填写处理说明");
        }
        if (value.length() > 400) {
            throw ApiException.badRequest("处理说明不能超过 400 字");
        }
        return value;
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static long valueOrZero(Long value) {
        return value == null ? 0 : value;
    }

    private record ReportGoods(long goodsId, long sellerId, String status) {
    }

    private record ReportTarget(
            long reportId,
            long reporterId,
            String reportStatus,
            String goodsTitle,
            String goodsStatus,
            long goodsId,
            long sellerId
    ) {
    }

    private record RelatedReport(long reportId, long reporterId) {
    }
}
