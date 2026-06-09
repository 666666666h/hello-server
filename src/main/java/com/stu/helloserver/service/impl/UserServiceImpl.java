package com.stu.helloserver.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stu.helloserver.common.Result;
import com.stu.helloserver.common.ResultCode;
import com.stu.helloserver.dto.UserDTO;
import com.stu.helloserver.entity.User;
import com.stu.helloserver.entity.UserInfo;
import com.stu.helloserver.mapper.UserInfoMapper;
import com.stu.helloserver.mapper.UserMapper;
import com.stu.helloserver.security.JwtUtil;
import com.stu.helloserver.service.UserService;
import com.stu.helloserver.vo.UserDetailVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UserInfoMapper userInfoMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;   // Redis 操作模板

    @Autowired
    private JwtUtil jwtUtil;                     // JWT 工具类（新增）

    private static final String CACHE_KEY_PREFIX = "user:detail:";

    // ==================== 注册 ====================
    @Override
    public Result<String> register(UserDTO userDTO) {
        // 1. 检查用户名是否已存在
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, userDTO.getUsername());
        User existingUser = userMapper.selectOne(wrapper);
        if (existingUser != null) {
            return Result.error(ResultCode.USER_HAS_EXISTED);
        }

        // 2. 创建新用户实体
        User user = new User();
        user.setUsername(userDTO.getUsername());
        user.setPassword(userDTO.getPassword());   // 实际项目应加密存储

        // 3. 插入数据库
        userMapper.insert(user);

        return Result.success("注册成功");
    }

    // ==================== 登录 ====================
    @Override
    public Result<String> login(UserDTO userDTO) {
        // 1. 根据用户名查询
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, userDTO.getUsername());
        User user = userMapper.selectOne(wrapper);

        // 2. 用户不存在
        if (user == null) {
            return Result.error(ResultCode.USER_NOT_EXIST);
        }

        // 3. 密码错误
        if (!user.getPassword().equals(userDTO.getPassword())) {
            return Result.error(ResultCode.PASSWORD_ERROR);
        }

        // 4. 登录成功，生成 JWT 令牌
        String jwt = jwtUtil.generateToken(userDTO.getUsername());
        return Result.success(jwt);
    }

    // ==================== 根据ID查询用户（单表） ====================
    @Override
    public Result<String> getUserById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            return Result.error(ResultCode.USER_NOT_EXIST);
        }
        return Result.success("用户名：" + user.getUsername() + "，ID：" + user.getId());
    }

    // ==================== 分页查询用户列表 ====================
    @Override
    public Result<Object> getUserPage(Integer pageNum, Integer pageSize) {
        Page<User> pageParam = new Page<>(pageNum, pageSize);
        Page<User> resultPage = userMapper.selectPage(pageParam, null);
        return Result.success(resultPage);
    }

    // ==================== 多表联查用户详情（含缓存） ====================
    @Override
    public Result<UserDetailVO> getUserDetail(Long userId) {
        String cacheKey = CACHE_KEY_PREFIX + userId;
        // 1. 先查 Redis 缓存
        String cachedJson = redisTemplate.opsForValue().get(cacheKey);
        if (cachedJson != null && !cachedJson.isEmpty()) {
            try {
                UserDetailVO cachedVO = JSONUtil.toBean(cachedJson, UserDetailVO.class);
                return Result.success(cachedVO);
            } catch (Exception e) {
                // 缓存数据损坏，删除脏缓存
                redisTemplate.delete(cacheKey);
            }
        }

        // 2. 缓存未命中，查询数据库（多表联查）
        UserDetailVO detail = userInfoMapper.getUserDetail(userId);
        if (detail == null) {
            return Result.error(ResultCode.USER_NOT_EXIST);
        }

        // 3. 将结果写入 Redis，有效期 10 分钟
        String jsonStr = JSONUtil.toJsonStr(detail);
        redisTemplate.opsForValue().set(cacheKey, jsonStr, 10, TimeUnit.MINUTES);

        return Result.success(detail);
    }

    // ==================== 更新用户扩展信息（并清理缓存） ====================
    @Override
    @Transactional
    public Result<String> updateUserInfo(Long userId, UserInfo userInfo) {
        // 1. 检查用户是否存在
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Result.error(ResultCode.USER_NOT_EXIST);
        }

        // 2. 更新 user_info 表（存在则更新，否则插入）
        LambdaQueryWrapper<UserInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserInfo::getUserId, userId);
        UserInfo existingInfo = userInfoMapper.selectOne(wrapper);
        if (existingInfo == null) {
            userInfo.setUserId(userId);
            userInfoMapper.insert(userInfo);
        } else {
            existingInfo.setRealName(userInfo.getRealName());
            existingInfo.setPhone(userInfo.getPhone());
            existingInfo.setAddress(userInfo.getAddress());
            userInfoMapper.updateById(existingInfo);
        }

        // 3. 删除 Redis 缓存
        redisTemplate.delete(CACHE_KEY_PREFIX + userId);

        return Result.success("更新成功");
    }

    // ==================== 删除用户（并清理缓存） ====================
    @Override
    @Transactional
    public Result<String> deleteUser(Long userId) {
        // 1. 删除主表记录
        int deleted = userMapper.deleteById(userId);
        if (deleted == 0) {
            return Result.error(ResultCode.USER_NOT_EXIST);
        }

        // 2. 删除关联的扩展信息
        LambdaQueryWrapper<UserInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserInfo::getUserId, userId);
        userInfoMapper.delete(wrapper);

        // 3. 删除 Redis 缓存
        redisTemplate.delete(CACHE_KEY_PREFIX + userId);

        return Result.success("删除成功");
    }
}