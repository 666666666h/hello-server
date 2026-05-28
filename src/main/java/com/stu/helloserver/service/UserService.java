package com.stu.helloserver.service;

import com.stu.helloserver.common.Result;
import com.stu.helloserver.dto.UserDTO;
import com.stu.helloserver.vo.UserDetailVO;
import com.stu.helloserver.entity.UserInfo;

public interface UserService {
    Result<String> register(UserDTO userDTO);
    Result<String> login(UserDTO userDTO);
    Result<String> getUserById(Long id);
    Result<Object> getUserPage(Integer pageNum, Integer pageSize);// 新增
    Result<UserDetailVO> getUserDetail(Long userId);           // 多表联查 + 缓存
    Result<String> updateUserInfo(Long userId, UserInfo userInfo);  // 更新扩展信息
    Result<String> deleteUser(Long userId);                    // 删除用户（含缓存清理）
}