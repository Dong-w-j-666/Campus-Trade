package com.campustrade.admin;

import com.campustrade.common.ApiException;
import com.campustrade.common.PageResult;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AdminService {

    private static final Set<String> GOODS_STATUSES = Set.of(
            "ON_SALE", "LOCKED", "SOLD", "OFF_SHELF", "PENDING"
    );
    private static final Set<String> USER_STATUSES = Set.of("PENDING", "ACTIVE", "FROZEN");
    private static final Set<String> CATEGORY_STATUSES = Set.of("ENABLED", "DISABLED");

    private static final RowMapper<AdminGoodsView> GOODS_MAPPER = (resultSet, rowNum) ->
            new AdminGoodsView(
                    resultSet.getLong("goods_id"),
                    resultSet.getString("title"),
                    resultSet.getString("image_url"),
                    resultSet.getBigDecimal("price"),
                    resultSet.getString("condition_level"),
                    resultSet.getString("campus"),
                    resultSet.getString("status"),
                    resultSet.getInt("view_count"),
                    resultSet.getLong("seller_id"),
                    resultSet.getString("seller_name"),
                    resultSet.getLong("category_id"),
                    resultSet.getString("category_name"),
                    resultSet.getTimestamp("created_at").toLocalDateTime(),
                    resultSet.getTimestamp("updated_at").toLocalDateTime()
            );

    private static final String GOODS_SELECT = """
            SELECT g.goods_id, g.title, g.price, g.condition_level, g.campus, g.status,
                   g.view_count, g.category_id, g.created_at, g.updated_at,
                   g.seller_id, u.real_name AS seller_name,
                   c.category_name,
                   (SELECT gi.image_url
                    FROM t_goods_image gi
                    WHERE gi.goods_id = g.goods_id
                    ORDER BY gi.sort_no
                    LIMIT 1) AS image_url
            FROM t_goods g
            JOIN t_user u ON u.user_id = g.seller_id
            JOIN t_category c ON c.category_id = g.category_id
            """;

    private static final RowMapper<AdminUserView> USER_MAPPER = (resultSet, rowNum) ->
            new AdminUserView(
                    resultSet.getLong("user_id"),
                    resultSet.getString("student_no"),
                    resultSet.getString("real_name"),
                    resultSet.getString("phone"),
                    resultSet.getString("role_code"),
                    resultSet.getString("role_name"),
                    resultSet.getString("status"),
                    resultSet.getBoolean("certified"),
                    resultSet.getBigDecimal("credit_score"),
                    resultSet.getString("campus"),
                    resultSet.getLong("goods_count"),
                    resultSet.getTimestamp("created_at").toLocalDateTime()
            );

    private static final String USER_SELECT = """
            SELECT u.user_id, u.student_no, u.real_name, u.phone, u.role_code,
                   r.role_name, u.status, u.certified, u.credit_score, u.campus,
                   u.created_at,
                   (SELECT COUNT(*) FROM t_goods g WHERE g.seller_id = u.user_id) AS goods_count
            FROM t_user u
            JOIN t_role r ON r.role_code = u.role_code
            """;

    private static final RowMapper<AdminCategoryView> CATEGORY_MAPPER = (resultSet, rowNum) ->
            new AdminCategoryView(
                    resultSet.getLong("category_id"),
                    resultSet.getObject("parent_id", Long.class),
                    resultSet.getString("parent_name"),
                    resultSet.getString("category_name"),
                    resultSet.getInt("sort_no"),
                    resultSet.getString("status"),
                    resultSet.getLong("goods_count")
            );

    private static final String CATEGORY_SELECT = """
            SELECT c.category_id, c.parent_id, c.category_name, c.sort_no, c.status,
                   parent.category_name AS parent_name,
                   (SELECT COUNT(*) FROM t_goods g WHERE g.category_id = c.category_id) AS goods_count
            FROM t_category c
            LEFT JOIN t_category parent ON parent.category_id = c.parent_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public AdminService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AdminOverviewView overview(long operatorId) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "stat:view", "没有查看运营统计的权限");

        AdminStatsView stats = jdbcTemplate.queryForObject(
                """
                SELECT
                  (SELECT COUNT(*) FROM t_user) AS total_users,
                  (SELECT COUNT(*) FROM t_user WHERE status = 'ACTIVE') AS active_users,
                  (SELECT COUNT(*) FROM t_user WHERE status = 'FROZEN') AS frozen_users,
                  (SELECT COUNT(*) FROM t_user WHERE status = 'PENDING') AS pending_users,
                  (SELECT COUNT(*) FROM t_goods) AS total_goods,
                  (SELECT COUNT(*) FROM t_goods WHERE status = 'ON_SALE') AS on_sale_goods,
                  (SELECT COUNT(*) FROM t_goods WHERE status = 'LOCKED') AS locked_goods,
                  (SELECT COUNT(*) FROM t_goods WHERE status = 'SOLD') AS sold_goods,
                  (SELECT COUNT(*) FROM t_goods WHERE status = 'OFF_SHELF') AS off_shelf_goods,
                  (SELECT COUNT(*) FROM t_report WHERE status = 'PENDING') AS pending_reports,
                  (SELECT COUNT(*) FROM t_order) AS total_orders,
                  (SELECT COUNT(*) FROM t_order WHERE status = 'FINISHED') AS finished_orders,
                  (SELECT COUNT(*) FROM t_category WHERE status = 'ENABLED') AS enabled_categories,
                  COALESCE((SELECT SUM(amount) FROM t_order WHERE status = 'FINISHED'), 0)
                    AS finished_trade_amount,
                  COALESCE((SELECT SUM(refund_amount) FROM t_payment), 0) AS refund_amount,
                  COALESCE((SELECT SUM(settlement_amount)
                            FROM t_payment
                            WHERE status = 'SUCCESS' AND settlement_status = 'PENDING'), 0)
                    AS pending_settlement_amount
                """,
                (resultSet, rowNum) -> new AdminStatsView(
                        resultSet.getLong("total_users"),
                        resultSet.getLong("active_users"),
                        resultSet.getLong("frozen_users"),
                        resultSet.getLong("pending_users"),
                        resultSet.getLong("total_goods"),
                        resultSet.getLong("on_sale_goods"),
                        resultSet.getLong("locked_goods"),
                        resultSet.getLong("sold_goods"),
                        resultSet.getLong("off_shelf_goods"),
                        resultSet.getLong("pending_reports"),
                        resultSet.getLong("total_orders"),
                        resultSet.getLong("finished_orders"),
                        resultSet.getLong("enabled_categories"),
                        zeroIfNull(resultSet.getBigDecimal("finished_trade_amount")),
                        zeroIfNull(resultSet.getBigDecimal("refund_amount")),
                        zeroIfNull(resultSet.getBigDecimal("pending_settlement_amount"))
                )
        );
        return new AdminOverviewView(capabilities(operatorId), stats, recentOperations());
    }

    public PageResult<AdminGoodsView> goods(
            long operatorId,
            String keyword,
            String status,
            int page,
            int size
    ) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "goods:audit", "没有管理商品的权限");
        String normalizedStatus = normalizeFilterStatus(status, GOODS_STATUSES, "商品状态不正确");
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            String query = "%" + keyword.trim() + "%";
            where.append("""
                     AND (g.title LIKE ? OR g.description LIKE ?
                          OR u.real_name LIKE ? OR u.student_no LIKE ?)
                    """);
            parameters.add(query);
            parameters.add(query);
            parameters.add(query);
            parameters.add(query);
        }
        if (normalizedStatus != null) {
            where.append(" AND g.status = ?");
            parameters.add(normalizedStatus);
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_goods g
                JOIN t_user u ON u.user_id = g.seller_id
                """ + where,
                Long.class,
                parameters.toArray()
        );
        long totalItems = total == null ? 0 : total;
        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(safeSize);
        pageParameters.add(safePage * safeSize);
        List<AdminGoodsView> items = jdbcTemplate.query(
                GOODS_SELECT + where
                        + " ORDER BY g.updated_at DESC, g.goods_id DESC LIMIT ? OFFSET ?",
                GOODS_MAPPER,
                pageParameters.toArray()
        );
        return page(items, safePage, safeSize, totalItems);
    }

    @Transactional
    public AdminGoodsView takeOffShelf(long goodsId, long operatorId, String reason) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "goods:audit", "没有管理商品的权限");
        String normalizedReason = normalizeReason(reason, "处置原因");
        AdminGoodsTarget target = lockGoods(goodsId);
        if ("OFF_SHELF".equals(target.status())) {
            throw ApiException.conflict("该商品已经下架");
        }
        if (!"ON_SALE".equals(target.status()) && !"PENDING".equals(target.status())) {
            throw ApiException.conflict("商品已进入订单流程或完成交易，不能直接下架");
        }

        jdbcTemplate.update(
                "UPDATE t_goods SET status = 'OFF_SHELF' WHERE goods_id = ?",
                goodsId
        );
        insertLog(
                operatorId,
                "OFF_SHELF_GOODS",
                "GOODS",
                goodsId,
                "管理员下架商品：" + normalizedReason
        );
        insertSystemMessage(
                operatorId,
                target.sellerId(),
                truncate("你的商品“" + target.title() + "”已被平台管理员下架。原因：" + normalizedReason, 500)
        );
        return findGoods(goodsId);
    }

    public PageResult<AdminUserView> users(
            long operatorId,
            String keyword,
            String status,
            String roleCode,
            int page,
            int size
    ) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "user:manage", "没有用户管理权限");
        String normalizedStatus = normalizeFilterStatus(status, USER_STATUSES, "用户状态不正确");
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> parameters = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            String query = "%" + keyword.trim() + "%";
            where.append(" AND (u.student_no LIKE ? OR u.real_name LIKE ? OR u.phone LIKE ?)");
            parameters.add(query);
            parameters.add(query);
            parameters.add(query);
        }
        if (normalizedStatus != null) {
            where.append(" AND u.status = ?");
            parameters.add(normalizedStatus);
        }
        if (roleCode != null && !roleCode.isBlank() && !"ALL".equalsIgnoreCase(roleCode)) {
            where.append(" AND u.role_code = ?");
            parameters.add(roleCode.trim().toUpperCase(Locale.ROOT));
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_user u" + where,
                Long.class,
                parameters.toArray()
        );
        long totalItems = total == null ? 0 : total;
        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(safeSize);
        pageParameters.add(safePage * safeSize);
        List<AdminUserView> items = jdbcTemplate.query(
                USER_SELECT + where
                        + " ORDER BY u.created_at DESC, u.user_id DESC LIMIT ? OFFSET ?",
                USER_MAPPER,
                pageParameters.toArray()
        );
        return page(items, safePage, safeSize, totalItems);
    }

    @Transactional
    public AdminUserView changeUserStatus(
            long userId,
            long operatorId,
            String nextStatus,
            String reason
    ) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "user:manage", "没有用户管理权限");
        String normalizedStatus = nextStatus == null
                ? ""
                : nextStatus.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(normalizedStatus) && !"FROZEN".equals(normalizedStatus)) {
            throw ApiException.badRequest("只能将账号设为正常或冻结");
        }
        String normalizedReason = normalizeReason(reason, "处置原因");
        UserTarget target = lockUser(userId);
        if (target.id() == operatorId && "FROZEN".equals(normalizedStatus)) {
            throw ApiException.badRequest("不能冻结当前登录的管理员账号");
        }
        if (normalizedStatus.equals(target.status())) {
            throw ApiException.conflict("账号已经处于该状态");
        }
        if ("ADMIN".equals(target.roleCode())
                && "ACTIVE".equals(target.status())
                && "FROZEN".equals(normalizedStatus)
                && activeAdminCount() <= 1) {
            throw ApiException.conflict("至少需要保留一名正常状态的管理员");
        }

        jdbcTemplate.update(
                "UPDATE t_user SET status = ? WHERE user_id = ?",
                normalizedStatus,
                userId
        );
        insertLog(
                operatorId,
                "UPDATE_USER_STATUS",
                "USER",
                userId,
                "账号状态由 " + target.status() + " 调整为 " + normalizedStatus
                        + "。原因：" + normalizedReason
        );
        String action = "FROZEN".equals(normalizedStatus) ? "冻结" : "恢复";
        insertSystemMessage(
                operatorId,
                userId,
                truncate("你的校园集账号已被管理员" + action + "。原因：" + normalizedReason, 500)
        );
        return findUser(userId);
    }

    public List<AdminCategoryView> categories(long operatorId) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "category:manage", "没有分类维护权限");
        return jdbcTemplate.query(
                CATEGORY_SELECT + " ORDER BY c.sort_no, c.category_id",
                CATEGORY_MAPPER
        );
    }

    @Transactional
    public AdminCategoryView createCategory(
            long operatorId,
            SaveCategoryRequest request
    ) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "category:manage", "没有分类维护权限");
        CategoryInput input = validateCategoryInput(request);
        validateParent(null, input.parentId());
        jdbcTemplate.update(
                """
                INSERT INTO t_category (parent_id, category_name, sort_no, status)
                VALUES (?, ?, ?, ?)
                """,
                input.parentId(),
                input.name(),
                input.sortNo(),
                input.status()
        );
        Long categoryId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (categoryId == null) {
            throw new IllegalStateException("Unable to read generated category id");
        }
        insertLog(
                operatorId,
                "CREATE_CATEGORY",
                "CATEGORY",
                categoryId,
                "新增商品分类：" + input.name()
        );
        return findCategory(categoryId);
    }

    @Transactional
    public AdminCategoryView updateCategory(
            long categoryId,
            long operatorId,
            SaveCategoryRequest request
    ) {
        requireAdminArea(operatorId);
        requirePermission(operatorId, "category:manage", "没有分类维护权限");
        CategoryTarget current = lockCategory(categoryId);
        CategoryInput input = validateCategoryInput(request);
        validateParent(categoryId, input.parentId());
        jdbcTemplate.update(
                """
                UPDATE t_category
                SET parent_id = ?, category_name = ?, sort_no = ?, status = ?
                WHERE category_id = ?
                """,
                input.parentId(),
                input.name(),
                input.sortNo(),
                input.status(),
                categoryId
        );
        insertLog(
                operatorId,
                "UPDATE_CATEGORY",
                "CATEGORY",
                categoryId,
                "更新商品分类：" + current.name() + " → " + input.name()
                        + "，状态 " + input.status()
        );
        return findCategory(categoryId);
    }

    static String normalizeFilterStatus(String status, Set<String> allowed, String message) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(value)) {
            return null;
        }
        if (!allowed.contains(value)) {
            throw ApiException.badRequest(message);
        }
        return value;
    }

    static String normalizeReason(String reason, String fieldName) {
        String value = reason == null ? "" : reason.strip();
        if (value.length() < 4) {
            throw ApiException.badRequest(fieldName + "至少需要 4 个字");
        }
        if (value.length() > 300) {
            throw ApiException.badRequest(fieldName + "不能超过 300 个字");
        }
        return value;
    }

    private void requireAdminArea(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_user
                WHERE user_id = ?
                  AND status = 'ACTIVE'
                  AND role_code IN ('ADMIN', 'AUDITOR')
                """,
                Integer.class,
                userId
        );
        if (count == null || count == 0) {
            throw ApiException.forbidden("只有管理员或内容审核员可以进入管理中心");
        }
    }

    private void requirePermission(long userId, String permission, String message) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM t_user u
                JOIN t_role r ON r.role_code = u.role_code
                JOIN t_role_permission rp ON rp.role_id = r.role_id
                JOIN t_permission p ON p.permission_id = rp.permission_id
                WHERE u.user_id = ?
                  AND u.status = 'ACTIVE'
                  AND p.perm_code = ?
                """,
                Integer.class,
                userId,
                permission
        );
        if (count == null || count == 0) {
            throw ApiException.forbidden(message);
        }
    }

    private List<String> capabilities(long userId) {
        return jdbcTemplate.query(
                """
                SELECT DISTINCT p.perm_code
                FROM t_user u
                JOIN t_role r ON r.role_code = u.role_code
                JOIN t_role_permission rp ON rp.role_id = r.role_id
                JOIN t_permission p ON p.permission_id = rp.permission_id
                WHERE u.user_id = ? AND u.status = 'ACTIVE'
                ORDER BY p.perm_code
                """,
                (resultSet, rowNum) -> resultSet.getString("perm_code"),
                userId
        );
    }

    private List<AdminOperationView> recentOperations() {
        return jdbcTemplate.query(
                """
                SELECT l.log_id, l.op_type, l.target_type, l.target_id, l.detail,
                       l.ip, l.created_at, u.real_name AS operator_name
                FROM t_operation_log l
                LEFT JOIN t_user u ON u.user_id = l.operator_id
                ORDER BY l.created_at DESC, l.log_id DESC
                LIMIT 12
                """,
                (resultSet, rowNum) -> new AdminOperationView(
                        resultSet.getLong("log_id"),
                        resultSet.getString("operator_name"),
                        resultSet.getString("op_type"),
                        resultSet.getString("target_type"),
                        resultSet.getObject("target_id", Long.class),
                        resultSet.getString("detail"),
                        resultSet.getString("ip"),
                        resultSet.getTimestamp("created_at").toLocalDateTime()
                )
        );
    }

    private AdminGoodsTarget lockGoods(long goodsId) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT goods_id, title, seller_id, status
                    FROM t_goods
                    WHERE goods_id = ?
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new AdminGoodsTarget(
                            resultSet.getLong("goods_id"),
                            resultSet.getString("title"),
                            resultSet.getLong("seller_id"),
                            resultSet.getString("status")
                    ),
                    goodsId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw ApiException.notFound("商品不存在");
        }
    }

    private AdminGoodsView findGoods(long goodsId) {
        List<AdminGoodsView> goods = jdbcTemplate.query(
                GOODS_SELECT + " WHERE g.goods_id = ?",
                GOODS_MAPPER,
                goodsId
        );
        if (goods.isEmpty()) {
            throw ApiException.notFound("商品不存在");
        }
        return goods.getFirst();
    }

    private UserTarget lockUser(long userId) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT user_id, role_code, status
                    FROM t_user
                    WHERE user_id = ?
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new UserTarget(
                            resultSet.getLong("user_id"),
                            resultSet.getString("role_code"),
                            resultSet.getString("status")
                    ),
                    userId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw ApiException.notFound("用户不存在");
        }
    }

    private AdminUserView findUser(long userId) {
        List<AdminUserView> users = jdbcTemplate.query(
                USER_SELECT + " WHERE u.user_id = ?",
                USER_MAPPER,
                userId
        );
        if (users.isEmpty()) {
            throw ApiException.notFound("用户不存在");
        }
        return users.getFirst();
    }

    private long activeAdminCount() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_user WHERE role_code = 'ADMIN' AND status = 'ACTIVE'",
                Long.class
        );
        return count == null ? 0 : count;
    }

    private CategoryTarget lockCategory(long categoryId) {
        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT category_id, category_name
                    FROM t_category
                    WHERE category_id = ?
                    FOR UPDATE
                    """,
                    (resultSet, rowNum) -> new CategoryTarget(
                            resultSet.getLong("category_id"),
                            resultSet.getString("category_name")
                    ),
                    categoryId
            );
        } catch (EmptyResultDataAccessException exception) {
            throw ApiException.notFound("商品分类不存在");
        }
    }

    private AdminCategoryView findCategory(long categoryId) {
        List<AdminCategoryView> categories = jdbcTemplate.query(
                CATEGORY_SELECT + " WHERE c.category_id = ?",
                CATEGORY_MAPPER,
                categoryId
        );
        if (categories.isEmpty()) {
            throw ApiException.notFound("商品分类不存在");
        }
        return categories.getFirst();
    }

    private void validateParent(Long categoryId, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (categoryId != null && parentId.equals(categoryId)) {
            throw ApiException.badRequest("分类不能将自己设为上级分类");
        }
        List<Long> parentIds = jdbcTemplate.query(
                "SELECT parent_id FROM t_category WHERE category_id = ?",
                (resultSet, rowNum) -> resultSet.getObject("parent_id", Long.class),
                parentId
        );
        if (parentIds.isEmpty()) {
            throw ApiException.badRequest("所选上级分类不存在");
        }

        Set<Long> visited = new HashSet<>();
        Long cursor = parentId;
        while (cursor != null) {
            if (!visited.add(cursor) || cursor.equals(categoryId)) {
                throw ApiException.badRequest("分类层级不能形成循环");
            }
            List<Long> ancestors = jdbcTemplate.query(
                    "SELECT parent_id FROM t_category WHERE category_id = ?",
                    (resultSet, rowNum) -> resultSet.getObject("parent_id", Long.class),
                    cursor
            );
            cursor = ancestors.isEmpty() ? null : ancestors.getFirst();
        }
    }

    private CategoryInput validateCategoryInput(SaveCategoryRequest request) {
        String name = request.name() == null ? "" : request.name().strip();
        if (name.isBlank()) {
            throw ApiException.badRequest("请填写分类名称");
        }
        if (name.length() > 50) {
            throw ApiException.badRequest("分类名称不能超过 50 个字");
        }
        int sortNo = request.sortNo() == null ? 0 : request.sortNo();
        if (sortNo < 0 || sortNo > 9999) {
            throw ApiException.badRequest("排序号应在 0—9999 之间");
        }
        String status = normalizeFilterStatus(
                request.status(),
                CATEGORY_STATUSES,
                "分类状态不正确"
        );
        if (status == null) {
            throw ApiException.badRequest("请选择分类状态");
        }
        return new CategoryInput(request.parentId(), name, sortNo, status);
    }

    private void insertLog(
            long operatorId,
            String opType,
            String targetType,
            long targetId,
            String detail
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO t_operation_log
                  (operator_id, op_type, target_type, target_id, detail, ip)
                VALUES (?, ?, ?, ?, ?, 'server')
                """,
                operatorId,
                opType,
                targetType,
                targetId,
                truncate(detail, 500)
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

    private static <T> PageResult<T> page(
            List<T> items,
            int page,
            int size,
            long totalItems
    ) {
        int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / size);
        return new PageResult<>(items, page, size, totalItems, totalPages);
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private record AdminGoodsTarget(long id, String title, long sellerId, String status) {
    }

    private record UserTarget(long id, String roleCode, String status) {
    }

    private record CategoryTarget(long id, String name) {
    }

    private record CategoryInput(Long parentId, String name, int sortNo, String status) {
    }
}
