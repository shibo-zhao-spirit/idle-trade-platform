package com.campus.trade.security;

import com.campus.trade.common.ApiResponse; import com.campus.trade.common.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper; import jakarta.servlet.*; import jakarta.servlet.http.*;
import java.io.IOException; import org.springframework.http.MediaType; import org.springframework.security.authentication.UsernamePasswordAuthenticationToken; import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component; import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService; private final ObjectMapper mapper;
    public JwtAuthenticationFilter(JwtService jwtService,ObjectMapper mapper){this.jwtService=jwtService;this.mapper=mapper;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
        String header=request.getHeader("Authorization");
        if(header==null||!header.startsWith("Bearer ")) {
            if (isPublic(request)) { chain.doFilter(request,response); return; }
            unauthorized(response); return;
        }
        try { Long id=jwtService.parse(header.substring(7)); CurrentUser.set(id); SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(id,null,java.util.List.of())); chain.doFilter(request,response); }
        catch (Exception ex) { SecurityContextHolder.clearContext(); unauthorized(response); }
        finally { CurrentUser.clear(); }
    }
    private boolean isPublic(HttpServletRequest request) { return request.getRequestURI().startsWith("/api/auth/") || ("GET".equals(request.getMethod()) && request.getRequestURI().startsWith("/uploads/")) || request.getRequestURI().equals("/error"); }
    private void unauthorized(HttpServletResponse response)throws IOException { response.setStatus(401);response.setContentType(MediaType.APPLICATION_JSON_VALUE);response.setCharacterEncoding("UTF-8");mapper.writeValue(response.getWriter(),ApiResponse.failure("UNAUTHORIZED","Authentication required")); }
}
