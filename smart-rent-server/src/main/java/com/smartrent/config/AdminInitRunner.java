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
        seedUser(adminUsername, adminPassword, "系统管理员", "ADMIN");
        seedUser("landlord", "123456", "演示房东", "LANDLORD");
        seedUser("tenant", "123456", "演示租客", "TENANT");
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
