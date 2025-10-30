package com.projects.chatapp.filter;

import com.projects.chatapp.repository.UserRepository;
import com.projects.chatapp.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@RequiredArgsConstructor
@Component
public class JwtFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        log.info("JwtFilter invoked for request: {}", request.getRequestURI());

        String path = String.valueOf(request.getRequestURL());

        // ✅ 1. Skip filter for public endpoints (login/register/refresh)
        if(path.contains("/public")){
            filterChain.doFilter(request, response);
            return;
        }

        // ✅ 2. Check for Authorization header
        String authHeader = request.getHeader("Authorization");
        if(authHeader == null || !authHeader.startsWith("Bearer ")){
            filterChain.doFilter(request, response);
            return;
        }
        // ✅ 3. Extract JWT token
        String jwtToken = authHeader.substring(7);

        String username = null;;

        try{
            username = jwtUtil.extractUsername(jwtToken);
        }catch(io.jsonwebtoken.ExpiredJwtException e){
            log.warn("⚠️ JWT expired: {}", e.getMessage());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 401 instead of 403 since token has expired
            response.getWriter().write("Access Token Expired");
            return;
        }
        catch(Exception e){
            log.error("⚠️ Invalid JWT: {}", e.getMessage());
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("Invalid token");
            return;
        }

        // ✅ 4. Authenticate user if token is valid
        if(username != null && SecurityContextHolder.getContext().getAuthentication() == null){
            var userDetails = userRepository.findByUsername(username);

            if(userDetails.isPresent() && jwtUtil.validateToken(jwtToken)){
                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(userDetails.get().getUsername(),null, userDetails.get().getAuthorities());

                SecurityContextHolder.getContext().setAuthentication(authToken);

            }
        }
        filterChain.doFilter(request, response);
    }
}
