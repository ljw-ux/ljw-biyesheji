package com.ljw.life.controller;

import com.ljw.life.common.Result;
import com.ljw.life.service.StatisticsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    /** 总览 + 全部图表数据：start/end 为含当天日期（yyyy-MM-dd） */
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestAttribute("userId") Long userId,
                                               @RequestParam String start,
                                               @RequestParam String end) {
        return Result.ok(statisticsService.summary(userId, LocalDate.parse(start), LocalDate.parse(end)));
    }

    /** Excel 导出（明细 + 汇总 Sheet），供浏览器带 query token 直接下载 */
    @GetMapping("/export")
    public void export(@RequestAttribute("userId") Long userId,
                       @RequestParam String start,
                       @RequestParam String end,
                       HttpServletResponse response) throws IOException {
        LocalDate s = LocalDate.parse(start);
        LocalDate e = LocalDate.parse(end);
        byte[] data = statisticsService.exportExcel(userId, s, e);
        String fileName = URLEncoder.encode("统计报表_" + s + "_" + e + ".xlsx", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + fileName);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }
}
