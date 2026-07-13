package com.dms.auth.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class AppConfig {

    @Component
    class GatewayHeaderAuthFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest req,
                                        HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String src = req.getHeader("X-Gateway-Source");
            if (!"dms-gateway".equals(src)) {
                res.setStatus(403);
                res.setContentType("application/json");
                res.getWriter().write("{\"success\":false,\"error\":{\"code\":\"UNAUTHORIZED\"}}");
                return;
            }
            String userId = req.getHeader("X-User-Id");
            String role   = req.getHeader("X-User-Role");
            if (userId != null && !userId.isBlank()) {
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(userId, null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
            }
            chain.doFilter(req, res);
        }
    }

}
