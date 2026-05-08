package ru.mephi.lottery.web.controller;

import io.javalin.http.Context;
import ru.mephi.lottery.service.ReportService;
import ru.mephi.lottery.web.dto.Dtos.DrawReportRowResponse;

public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) { this.reports = reports; }

    public void drawsJson(Context ctx) {
        ctx.json(reports.drawsReport().stream().map(DrawReportRowResponse::of).toList());
    }

    public void drawsCsv(Context ctx) {
        ctx.contentType("text/csv; charset=utf-8");
        ctx.header("Content-Disposition", "attachment; filename=\"draws-report.csv\"");
        ctx.result(reports.drawsReportCsv());
    }
}
