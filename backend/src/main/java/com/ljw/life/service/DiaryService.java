package com.ljw.life.service;

import com.ljw.life.common.BizException;
import com.ljw.life.entity.Diary;
import com.ljw.life.mapper.DiaryMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DiaryService {

    private final DiaryMapper diaryMapper;

    public DiaryService(DiaryMapper diaryMapper) {
        this.diaryMapper = diaryMapper;
    }

    public Diary create(Long userId, String title, String contentHtml) {
        Diary d = new Diary();
        d.setUserId(userId);
        d.setTitle(title);
        d.setContentHtml(contentHtml);
        d.setContentText(htmlToText(contentHtml));
        diaryMapper.insert(d);
        return diaryMapper.findById(d.getId(), userId);
    }

    public Diary update(Long userId, Long id, String title, String contentHtml) {
        Diary old = require(userId, id);
        old.setTitle(title);
        old.setContentHtml(contentHtml);
        old.setContentText(htmlToText(contentHtml));
        diaryMapper.update(old);
        return diaryMapper.findById(id, userId);
    }

    public void delete(Long userId, Long id) {
        require(userId, id);
        diaryMapper.delete(id, userId);
    }

    public Diary findById(Long userId, Long id) {
        return require(userId, id);
    }

    public List<Diary> search(Long userId, String keyword) {
        return diaryMapper.search(userId, keyword);
    }

    /** HTML 转纯文本：去标签与空白，供关键词检索 */
    static String htmlToText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("(?i)<br\\s*/?>", " ")
                .replaceAll("(?i)</(p|div|h[1-6]|li|tr)>", " ")
                .replaceAll("<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private Diary require(Long userId, Long id) {
        Diary d = diaryMapper.findById(id, userId);
        if (d == null) {
            throw new BizException("日记不存在");
        }
        return d;
    }
}
