package com.neutec.blogadmin.security;

import com.neutec.blogadmin.entity.UserRole;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 標註於 Controller 類別或方法，用以宣告允許存取此 API 的使用者角色。
 * 方法層級的設定將覆寫類別層級的設定。
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Role {
    UserRole[] value();
}
