package com.campustrade.report;

import com.campustrade.auth.CurrentUser;
import com.campustrade.auth.LoginRequired;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@LoginRequired
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/mine")
    public List<ReportView> mine(HttpServletRequest request) {
        return reportService.mine(CurrentUser.id(request));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportView submit(
            @Valid @RequestBody SubmitReportRequest body,
            HttpServletRequest request
    ) {
        return reportService.submit(CurrentUser.id(request), body);
    }
}
