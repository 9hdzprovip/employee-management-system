package com.example.Employee_management_system.security;

import com.example.Employee_management_system.repository.AccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final AccountRepository accountRepo;
    private final ObjectMapper objectMapper;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // null: gửi cookie XSRF-TOKEN ở mọi response, để frontend có token trước khi đăng nhập
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);

        return http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Dùng khi chưa đăng nhập được
                        .requestMatchers("/auth/mail", "/auth/forgot-password", "/auth/reset-password").permitAll()
                        .requestMatchers("/auth/**", "/me/**").authenticated()
                        // Ai đăng nhập cũng gọi được, TeamAccessService kiểm tra có phải trưởng phòng không
                        .requestMatchers("/team/**").authenticated()
                        .requestMatchers("/accounts/**", "/salary/reopen").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/audit-logs").hasRole("ADMIN")
                        .requestMatchers("/employees/**", "/departments/**", "/holidays/**", "/contracts/**",
                                        "/attendance/**", "/leave/**", "/overtime/**", "/profile-requests/**", "/salary/**", "/stats/**")
                                .hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.GET, "/payroll-settings/**").hasAnyRole("ADMIN", "HR")
                        .requestMatchers("/payroll-settings/**").hasRole("ADMIN")
                        // Đường dẫn mới phải được khai báo quyền ở trên thì mới dùng được
                        .anyRequest().denyAll())
                .formLogin(form -> form
                        .loginProcessingUrl("/auth/login")
                        .successHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value()))
                        // Cùng một thông báo cho mọi lý do, để không lộ tài khoản nào tồn tại
                        .failureHandler((req, res, ex) -> writeError(res, HttpStatus.UNAUTHORIZED,
                                "Tên đăng nhập hoặc mật khẩu không đúng")))
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .logoutSuccessHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value())))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeError(res, HttpStatus.UNAUTHORIZED,
                                "Bạn cần đăng nhập để tiếp tục"))
                        .accessDeniedHandler((req, res, e) -> writeError(res, HttpStatus.FORBIDDEN,
                                e instanceof CsrfException
                                        ? "Phiên làm việc đã thay đổi, vui lòng tải lại trang"
                                        : "Bạn không có quyền thực hiện thao tác này")))
                .addFilterBefore(new AccountCheckFilter(accountRepo), AuthorizationFilter.class)
                .build();
    }

    @Bean
    UserDetailsService userDetailsService() {
        return username -> accountRepo.findByUsername(username.trim().toLowerCase(Locale.ROOT))
                .map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException(username));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private void writeError(HttpServletResponse res, HttpStatus status, String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(res.getWriter(), Map.of("status", status.value(), "error", message));
    }
}
