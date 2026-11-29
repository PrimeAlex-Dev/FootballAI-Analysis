package com.alexstudio.ai.user.config;

import java.io.IOException;
import com.alexstudio.ai.user.service.RegistrationRateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RegistrationRateLimitFilter extends OncePerRequestFilter {
    public static final String IP_KEY_ATTRIBUTE = "registrationIpKey";
    private final RegistrationRateLimitService limits;
    private final boolean trustProxyHeader;

    public RegistrationRateLimitFilter(RegistrationRateLimitService limits,
            @Value("${app.registration.trust-proxy-header:false}") boolean trustProxyHeader) {
        this.limits = limits;
        this.trustProxyHeader = trustProxyHeader;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !"/api/auth/register".equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ip = request.getRemoteAddr();
        if (trustProxyHeader) {
            String forwarded = request.getHeader("X-Real-IP");
            if (forwarded != null && forwarded.matches("[0-9a-fA-F:.]{2,45}")) {
                ip = forwarded;
            }
        }
        String key = limits.keyFor(ip);
        long retryAfter = limits.recordAttempt(key);
        if (retryAfter > 0) {
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(retryAfter));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"status\":429,\"detail\":\"Registration limit exceeded\"}");
            return;
        }
        request.setAttribute(IP_KEY_ATTRIBUTE, key);
        chain.doFilter(request, response);
    }
}
