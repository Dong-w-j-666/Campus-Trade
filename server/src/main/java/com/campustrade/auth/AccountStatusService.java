package com.campustrade.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AccountStatusService {

    private final JdbcTemplate jdbcTemplate;

    public AccountStatusService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isActive(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_user WHERE user_id = ? AND status = 'ACTIVE'",
                Integer.class,
                userId
        );
        return count != null && count > 0;
    }
}
