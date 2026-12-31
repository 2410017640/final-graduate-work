package com.smartrent.common;

/**
 * 角色常量：统一管理，避免代码里到处写字符串。
 * 角色体系只有两种：USER（使用用户，既可找房也可发布房源/咨询/预约）、ADMIN（管理员）。
 */
public class Role {

    /** 使用用户 */
    public static final String USER = "USER";

    /** 管理员 */
    public static final String ADMIN = "ADMIN";

    private Role() {
    }
}
