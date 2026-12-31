package com.smartrent.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartrent.entity.User;
import com.smartrent.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 首次启动时创建演示账号；生产环境通过环境变量覆盖账号和密码。
 * 同时负责把旧版三角色（LANDLORD/TENANT）数据迁移为两角色（USER/ADMIN）。
 */
@Component
public class AdminInitRunner implements CommandLineRunner {

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final String adminUsername;
    private final String adminPassword;

    public AdminInitRunner(UserMapper userMapper,
                           @Value("${security.admin.username}") String adminUsername,
                           @Value("${security.admin.password}") String adminPassword) {
        this.userMapper = userMapper;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        validatePassword(adminPassword, "ADMIN_PASSWORD");
        migrateLegacyRoles();
        seedUser(adminUsername, adminPassword, "系统管理员", "ADMIN");
        seedUser("user", "123456", "演示用户", "USER");
        seedUser("user2", "123456", "演示用户二", "USER");
    }

    /** 旧版角色（房东/租客分离）统一迁移为 USER，原账号可直接登录 */
    private void migrateLegacyRoles() {
        User legacy = new User();
        legacy.setRole("USER");
        userMapper.update(legacy, new LambdaQueryWrapper<User>()
                .in(User::getRole, "LANDLORD", "TENANT"));
    }

    private void seedUser(String username, String password, String nickname, String role) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (count != null && count > 0) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        userMapper.insert(user);
    }

    private void validatePassword(String password, String variableName) {
        if (password == null || password.length() < 6) {
            throw new IllegalStateException(variableName + " 长度至少为 6 位");
        }
    }
}
