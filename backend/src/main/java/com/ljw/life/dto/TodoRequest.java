package com.ljw.life.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TodoRequest {

    @NotBlank(message = "标题不能为空")
    private String title;

    /** 0低 1中 2高 */
    private Integer priority;

    private LocalDate dueDate;

    private Integer sortOrder;
}
