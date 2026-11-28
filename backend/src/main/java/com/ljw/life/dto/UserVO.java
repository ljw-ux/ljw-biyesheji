package com.ljw.life.dto;

import lombok.Data;

/**
 * 返回给前端的用户视图对象（不含密码）
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String email;
    private String avatar;

    public static UserVO from(com.ljw.life.entity.User u) {
        UserVO vo = new UserVO();
        vo.setId(u.getId());
        vo.setUsername(u.getUsername());
        vo.setNickname(u.getNickname());
        vo.setEmail(u.getEmail());
        vo.setAvatar(u.getAvatar());
        return vo;
    }
}
