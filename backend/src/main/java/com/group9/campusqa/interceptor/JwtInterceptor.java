package com.group9.campusqa.interceptor;

import com.group9.campusqa.common.ResultCode;
import com.group9.campusqa.context.UserContext;
import com.group9.campusqa.exception.BizException;
import com.group9.campusqa.entity.User;
import com.group9.campusqa.mapper.UserMapper;
import com.group9.campusqa.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JwtInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    public JwtInterceptor(JwtUtil jwtUtil, UserMapper userMapper) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BizException(ResultCode.UNAUTHORIZED, "缺少有效的登录令牌");
        }
        try {
            Claims claims = jwtUtil.parse(authorization.substring(7));
            Long userId = Long.valueOf(claims.getSubject());
            User user = userMapper.selectById(userId);
            if (user == null) {
                throw new BizException(ResultCode.UNAUTHORIZED, "用户不存在或登录已失效");
            }
            if (user.getStatus() == null || user.getStatus() != 1) {
                throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用");
            }
            UserContext.set(new UserContext.CurrentUser(
                    user.getId(), user.getUsername(), user.getRole()));
            return true;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录令牌无效或已过期");
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
