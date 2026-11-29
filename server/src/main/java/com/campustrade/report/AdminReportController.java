package com.campustrade.report;

import com.campustrade.auth.CurrentUser;
import com.campustrade.auth.LoginRequired;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@LoginRequired
public class AdminReportController {

    private final ReportService reportService;

    public AdminReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public ReportQueueView queue(
            @RequestParam(defaultValue = "PENDING") String status,
            HttpServletRequest request
    ) {
        return reportService.queue(CurrentUser.id(request), status);
    }

    @PostMapping("/{reportId}/review")
    public ReportView review(
            @PathVariable long reportId,
            @Valid @RequestBody ReviewReportRequest body,
            HttpServletRequest request
    ) {
        return reportService.review(reportId, CurrentUser.id(request), body);
    }
}
