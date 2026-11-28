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
        s.setUserId(userId);
        if (s.getRemindMinutes() == null) {
            s.setRemindMinutes(15);
        }
        scheduleMapper.insert(s);
        return scheduleMapper.findById(s.getId(), userId);
    }

    public Schedule update(Long userId, Long id, Schedule s) {
        Schedule old = require(userId, id);
        s.setId(old.getId());
        s.setUserId(userId);
        scheduleMapper.update(s);
        return scheduleMapper.findById(id, userId);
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

    private Schedule require(Long userId, Long id) {
        Schedule s = scheduleMapper.findById(id, userId);
        if (s == null) {
            throw new BizException("日程不存在");
        }
        return s;
    }
}
