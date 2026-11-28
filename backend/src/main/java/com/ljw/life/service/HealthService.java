package com.ljw.life.service;

import com.ljw.life.entity.HealthRecord;
import com.ljw.life.mapper.HealthRecordMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 健康打卡：四维（运动/睡眠/心情/饮食）每日打卡
 */
@Service
public class HealthService {

    private final HealthRecordMapper healthRecordMapper;

    public HealthService(HealthRecordMapper healthRecordMapper) {
        this.healthRecordMapper = healthRecordMapper;
    }

    public HealthRecord checkIn(Long userId, HealthRecord r) {
        r.setUserId(userId);
        if (r.getRecordDate() == null) {
            r.setRecordDate(LocalDate.now());
        }
        if (r.getExerciseMinutes() == null || r.getExerciseMinutes() < 0) {
            r.setExerciseMinutes(0);
        }
        if (r.getSleepHours() != null && (r.getSleepHours().signum() < 0
                || r.getSleepHours().compareTo(new BigDecimal("24")) > 0)) {
            r.setSleepHours(null);
        }
        if (r.getMoodLevel() != null && (r.getMoodLevel() < 1 || r.getMoodLevel() > 5)) {
            r.setMoodLevel(null);
        }
        healthRecordMapper.upsert(r);
        return healthRecordMapper.findByDate(userId, r.getRecordDate());
    }

    public HealthRecord getToday(Long userId) {
        return healthRecordMapper.findByDate(userId, LocalDate.now());
    }

    /** 月度打卡列表（日历热力用） */
    public List<HealthRecord> listMonth(Long userId, String month) {
        YearMonth ym = YearMonth.parse(month, DateTimeFormatter.ofPattern("yyyy-MM"));
        return healthRecordMapper.listRange(userId, ym.atDay(1), ym.plusMonths(1).atDay(1));
    }

    /** 指定天数范围记录（规则判定/管家查询用） */
    public List<HealthRecord> listRecent(Long userId, int days) {
        return healthRecordMapper.listRange(userId, LocalDate.now().minusDays(days - 1), LocalDate.now().plusDays(1));
    }

    /** 完成度概览：今日四维是否已记录 */
    public Map<String, Object> todayStatus(Long userId) {
        HealthRecord today = getToday(userId);
        Map<String, Object> data = new HashMap<>();
        data.put("checked", today != null);
        data.put("record", today);
        return data;
    }
}
