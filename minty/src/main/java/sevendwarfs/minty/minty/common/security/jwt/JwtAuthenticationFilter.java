package sevendwarfs.minty.minty.common.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import sevendwarfs.minty.minty.member.entity.MemberStatus;
import sevendwarfs.minty.minty.member.repository.MemberRepository;

@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final MemberRepository memberRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String bearerToken = request.getHeader(HttpHeaders.AUTHORIZATION);
        String accessToken = jwtTokenProvider.resolveToken(bearerToken);

        if (accessToken != null
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Claims claims = jwtTokenProvider.parseClaims(accessToken);
                jwtTokenProvider.validateClaims(claims);
                Long memberId = jwtTokenProvider.getMemberId(claims);
                if (memberId == null || !memberRepository.existsByIdAndStatusAndWithdrawnAtIsNull(
                        memberId, MemberStatus.ACTIVE)) {
                    JwtSecurityErrorResponse.write(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
                    return;
                }
                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        memberId,
                        null,
                        Collections.emptyList()
                );

                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ExpiredJwtException exception) {
                log.debug("JWT 인증에 실패했습니다. exception={}", exception.getClass().getSimpleName());
                JwtSecurityErrorResponse.write(response, HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED");
                return;
            } catch (JwtException | IllegalArgumentException exception) {
                log.debug("JWT 인증에 실패했습니다. exception={}", exception.getClass().getSimpleName());
                JwtSecurityErrorResponse.write(response, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
