package com.ljw.life.service;

import com.ljw.life.common.BizException;
import com.ljw.life.entity.Schedule;
import com.ljw.life.mapper.ScheduleMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ScheduleService {

    private final ScheduleMapper scheduleMapper;

    public ScheduleService(ScheduleMapper scheduleMapper) {
        this.scheduleMapper = scheduleMapper;
    }

    public Schedule create(Long userId, Schedule s) {
        validateTime(s);
        s.setUserId(userId);
        if (s.getRemindMinutes() == null) {
            s.setRemindMinutes(15);
        }
        scheduleMapper.insert(s);
        return scheduleMapper.findById(s.getId(), userId);
    }

    public Schedule update(Long userId, Long id, Schedule s) {
        Schedule old = require(userId, id);
        validateTime(s);
        s.setId(old.getId());
        s.setUserId(userId);
        scheduleMapper.update(s);
        return scheduleMapper.findById(id, userId);
    }

    /** 开始/结束时间校验：两者必填且结束晚于开始 */
    private void validateTime(Schedule s) {
        if (s.getStartTime() == null || s.getEndTime() == null) {
            throw new BizException("开始与结束时间不能为空");
        }
        if (!s.getEndTime().isAfter(s.getStartTime())) {
            throw new BizException("结束时间必须晚于开始时间");
        }
    }

    public void delete(Long userId, Long id) {
        require(userId, id);
        scheduleMapper.delete(id, userId);
    }

    public Schedule updateStatus(Long userId, Long id, Integer status) {
        require(userId, id);
        if (status == null || status < 0 || status > 3) {
            throw new BizException("状态值无效");
        }
        scheduleMapper.updateStatus(id, userId, status);
        return scheduleMapper.findById(id, userId);
    }

    /** 月视图数据：YYYY-MM */
    public List<Schedule> listMonth(Long userId, String month) {
        YearMonth ym = YearMonth.parse(month, DateTimeFormatter.ofPattern("yyyy-MM"));
        LocalDateTime start = ym.atDay(1).atStartOfDay();
        LocalDateTime end = ym.plusMonths(1).atDay(1).atStartOfDay();
        return scheduleMapper.listMonth(userId, start, end);
    }

    /** 当日数据：yyyy-MM-dd */
    public List<Schedule> listDay(Long userId, String date) {
        LocalDate d = LocalDate.parse(date, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        return scheduleMapper.listDay(userId, d.atStartOfDay(), d.plusDays(1).atStartOfDay());
    }

    /** 区间数据：start/end 均为 yyyy-MM-dd，end 为排他边界（复用 listDay 的区间 SQL） */
    public List<Schedule> listRange(Long userId, String start, String end) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDate s = LocalDate.parse(start, f);
        LocalDate e = LocalDate.parse(end, f);
        if (e.isBefore(s)) {
            throw new BizException("日期区间无效");
        }
        return scheduleMapper.listDay(userId, s.atStartOfDay(), e.atStartOfDay());
    }

    private Schedule require(Long userId, Long id) {
        Schedule s = scheduleMapper.findById(id, userId);
        if (s == null) {
            throw new BizException("日程不存在");
        }
        return s;
    }
}
