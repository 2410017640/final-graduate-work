package com.smartrent.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartrent.entity.User;
import com.smartrent.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 首次启动时创建演示账号；生产环境通过环境变量覆盖账号和密码。
 * 同时负责把旧版三角色（LANDLORD/TENANT）数据迁移为两角色（USER/ADMIN），
 * 以及确保自定义分组表存在并把已有标签/知识的分类回填成分组。
 */
@Component
public class AdminInitRunner implements CommandLineRunner {

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final String adminUsername;
    private final String adminPassword;

    public AdminInitRunner(UserMapper userMapper,
                           JdbcTemplate jdbcTemplate,
                           @Value("${security.admin.username}") String adminUsername,
                           @Value("${security.admin.password}") String adminPassword) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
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
        ensureCategoryTable();
    }

    /**
     * 自定义分组表：不存在则建表，并把 tag/knowledge 表里已有的分类名回填成分组。
     * 幂等：重复启动只会补建缺失的分组，不会重复插入。
     */
    private void ensureCategoryTable() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS category (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    name VARCHAR(50) NOT NULL,
                    type VARCHAR(20) NOT NULL,
                    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
                    UNIQUE KEY uk_type_name (type, name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                """);
        seedCategories("TAG", "SELECT DISTINCT category FROM tag WHERE category IS NOT NULL AND category <> ''");
        seedCategories("KNOWLEDGE", "SELECT DISTINCT category FROM knowledge WHERE house_id IS NULL AND category IS NOT NULL AND category <> ''");
    }

    private void seedCategories(String type, String sql) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        for (Map<String, Object> row : rows) {
            String name = String.valueOf(row.get("category")).trim();
            if (name.isEmpty() || "未分类".equals(name)) {
                continue;
            }
            jdbcTemplate.update(
                    "INSERT IGNORE INTO category (name, type) VALUES (?, ?)", name, type);
        }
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
