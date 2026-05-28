package com.stu.helloserver.vo;

import lombok.Data;

@Data   // 使用 Lombok 自动生成 getter/setter（也可手动生成）
public class UserDetailVO {
    private Long userId;      // 来自 sys_user.id
    private String username;  // 来自 sys_user.username
    private String realName;  // 来自 user_info.real_name
    private String phone;     // 来自 user_info.phone
    private String address;   // 来自 user_info.address
}