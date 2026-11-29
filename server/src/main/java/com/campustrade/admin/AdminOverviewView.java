package com.campustrade.admin;

import java.util.List;

public record AdminOverviewView(
        List<String> capabilities,
        AdminStatsView stats,
        List<AdminOperationView> recentOperations
) {
}
