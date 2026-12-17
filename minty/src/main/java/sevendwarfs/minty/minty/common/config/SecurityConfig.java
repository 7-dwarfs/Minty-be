package sevendwarfs.minty.minty.common.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import sevendwarfs.minty.minty.auth.service.AuthService;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalCallbackFilter;
import sevendwarfs.minty.minty.auth.service.GitHubWithdrawalService;
import sevendwarfs.minty.minty.common.security.jwt.JwtAuthenticationFilter;
import sevendwarfs.minty.minty.common.security.jwt.JwtOAuthFailureHandler;
import sevendwarfs.minty.minty.common.security.jwt.JwtOAuthSuccessHandler;
import sevendwarfs.minty.minty.common.security.jwt.JwtSecurityErrorResponse;
import sevendwarfs.minty.minty.common.security.jwt.JwtTokenProvider;
import sevendwarfs.minty.minty.common.security.jwt.OAuthPopupPage;
import sevendwarfs.minty.minty.member.repository.MemberRepository;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;
    private final MemberRepository memberRepository;
    private final GitHubWithdrawalService withdrawalService;

    @Value("${frontend.origin:}")
    private String frontendOrigin;

    @Bean
    @Order(1)
    public SecurityFilterChain oauthSecurityFilterChain(HttpSecurity http) throws Exception {
        OAuthPopupPage popupPage = new OAuthPopupPage(frontendOrigin);
        http
            .securityMatcher("/login", "/oauth2/authorization/**", "/login/oauth2/code/**")
            .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
            .oauth2Login(oauth -> oauth
                .userInfoEndpoint(userInfo -> userInfo.userService(authService))
                .successHandler(new JwtOAuthSuccessHandler(jwtTokenProvider, popupPage))
                .failureHandler(new JwtOAuthFailureHandler(popupPage)))
            .addFilterBefore(new GitHubWithdrawalCallbackFilter(withdrawalService, popupPage),
                OAuth2LoginAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        CorsConfiguration cors = new CorsConfiguration();
        if (frontendOrigin != null && !frontendOrigin.isBlank()) {
            cors.setAllowedOrigins(List.of(frontendOrigin));
        }
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", cors);

        http
            .cors(configurer -> configurer.configurationSource(corsSource))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/token/refresh").permitAll()
                .requestMatchers("/error", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/ws")
                .permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, exception) ->
                    JwtSecurityErrorResponse.write(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED"))
                .accessDeniedHandler((request, response, exception) ->
                    JwtSecurityErrorResponse.write(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED")))
            .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, memberRepository),
                UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
