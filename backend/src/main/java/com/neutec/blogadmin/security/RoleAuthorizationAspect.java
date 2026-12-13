package com.neutec.blogadmin.security;

import com.neutec.blogadmin.entity.UserRole;
import com.neutec.blogadmin.exception.UnauthorizedException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 攔截標註 @Role 的 Controller 類別或方法，依當前登入使用者的角色進行權限檢核。
 */
@Aspect
@Component
public class RoleAuthorizationAspect {

    @Before("@within(com.neutec.blogadmin.security.Role) || @annotation(com.neutec.blogadmin.security.Role)")
    public void checkRole(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Class<?> targetClass = joinPoint.getTarget().getClass();
        Method specificMethod = AopUtils.getMostSpecificMethod(signature.getMethod(), targetClass);

        Role roleAnnotation = AnnotationUtils.findAnnotation(specificMethod, Role.class);
        if (roleAnnotation == null) {
            roleAnnotation = AnnotationUtils.findAnnotation(targetClass, Role.class);
        }
        if (roleAnnotation == null) {
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new UnauthorizedException("尚未登入或登入憑證已過期，請重新登入");
        }

        UserRole currentRole = userDetails.getRole();
        boolean permitted = Arrays.asList(roleAnnotation.value()).contains(currentRole);
        if (!permitted) {
            throw new AccessDeniedException("權限不足，僅限 " + Arrays.toString(roleAnnotation.value()) + " 角色存取");
        }
    }
}
