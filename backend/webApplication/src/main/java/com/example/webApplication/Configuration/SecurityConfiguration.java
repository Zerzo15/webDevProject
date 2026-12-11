package com.example.webApplication.Configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;

import com.example.webApplication.Filter.CrsfCookieFilter;
import com.example.webApplication.Filter.JWTFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {

    private final UserDetailsService userDetailsService;

    private final JWTFilter jwtFilter;


    public SecurityConfiguration(UserDetailsService userDetailsService, JWTFilter jwtFilter) {
        this.userDetailsService = userDetailsService;
        this.jwtFilter = jwtFilter;       
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {

        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        requestHandler.setCsrfRequestAttributeName(null);  

        httpSecurity.csrf(csrf -> csrf
            .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            .csrfTokenRequestHandler(requestHandler)

            //ignoring these api because it required no session xsrf-token
            .ignoringRequestMatchers(
                "/api/user/login",
                "/api/user/register",
                "/api/user/verify-email",
                "/api/user/resend-verification",
                "/api/user/refresh-token",
                "/api/payments/sepay-webhook",
                "/api/payments/sepay-ipn"
            )
        );

        httpSecurity.sessionManagement(session -> session
            .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        );

        httpSecurity.exceptionHandling(ex -> ex
            .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
        );

        httpSecurity.headers(headers -> headers
            .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                new NegatedRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher("/api/**")),
                new ContentSecurityPolicyHeaderWriter(
                    "default-src 'self'; img-src 'self' data: https:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; frame-ancestors 'none'"
                )
            ))
            .referrerPolicy(referrer -> referrer
                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)
            )
        );

        httpSecurity.authorizeHttpRequests(request -> request
            //public auth & health
            .requestMatchers(
                "/api/health",
                "/api/user/register",
                "/api/user/login",
                "/api/user/refresh-token",
                "/api/user/logout",
                "/api/user/verify-email",
                "/api/user/resend-verification",
                "/api/payments/sepay-webhook",
                "/api/payments/sepay-ipn"
            ).permitAll()

            //public catalog read
            .requestMatchers(HttpMethod.GET,
                "/api/products/**",
                "/api/categories/**",
                "/api/tags/**",
                "/api/checkout/shipping-policy"
            ).permitAll()

            //order & inventory management (staff & admin)
            .requestMatchers("/api/admin/orders/**", "/api/admin/inventory/**").hasAnyRole("ADMIN", "STAFF")

            //admin endpoints & catalog writes
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers("/api/products/**", "/api/categories/**", "/api/tags/**").hasRole("ADMIN")

            //authenticated API endpoints
            .requestMatchers("/api/**").authenticated()

            //SPA static assets & client-side routes
            .requestMatchers(HttpMethod.GET, "/**").permitAll()

            .anyRequest().authenticated()
        );

        httpSecurity.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        httpSecurity.addFilterAfter(new CrsfCookieFilter(), CsrfFilter.class);

        return httpSecurity.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean 
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean 
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception{
        return config.getAuthenticationManager();
    }
}