package by.magofrays.security;

import by.magofrays.entity.Access;
import by.magofrays.service.AccessValidatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static by.magofrays.security.GlobalAuthorities.VERIFIED_USER;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfiguration {
    private final CorsProperties corsProperties;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfiguration() {
        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsProperties.getAllowedOrigins());
        configuration.setAllowedMethods(corsProperties.getAllowedMethods());
        configuration.setAllowedHeaders(corsProperties.getAllowedHeaders());
        configuration.setAllowCredentials(corsProperties.getAllowCredentials());
        configuration.setMaxAge(corsProperties.getMaxAge());
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity security, JwtToPrincipalMapper converter,
            AccessValidatorService access,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptions) throws Exception {
        return security
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfiguration()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new AuthorizationRequestFilter(exceptions), AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers(POST, "/api/v1/auth/login", "/api/v1/auth/registration",
                                "/api/v1/auth/google").anonymous()
                        .requestMatchers(POST, "/api/v1/auth/refresh").permitAll()
                        .requestMatchers(POST, "/api/v1/auth/isAuthenticated").authenticated()
                        .requestMatchers(POST, "/api/v1/auth/isUser", "/api/v1/family/create",
                                "/api/v1/family/use-invitation").hasAuthority(VERIFIED_USER)
                        .requestMatchers(GET, "/api/v1/member/", "/api/v1/member/families", "/api/v1/member/hasFamily",
                                "/api/v1/task", "/api/v1/role/accesses").hasAuthority(VERIFIED_USER)
                        .requestMatchers(PUT, "/api/v1/member").hasAuthority(VERIFIED_USER)
                        .requestMatchers(GET, "/api/v1/family/{familyId}/members")
                            .access(access.familyAccess(Access.SHOW_MEMBERS))
                        .requestMatchers(GET, "/api/v1/family/{familyId}/accesses")
                            .access(access.familyMembership())
                        .requestMatchers(POST, "/api/v1/family/create-invitation")
                            .access(access.bodyAccess(Access.GENERATE_INVITE_LINK))
                        .requestMatchers(PUT, "/api/v1/family")
                            .access(access.bodyAccess(Access.RENAME_FAMILY))
                        .requestMatchers(DELETE, "/api/v1/family/{familyId}/members/me")
                            .access(access.familyMembership())
                        .requestMatchers(DELETE, "/api/v1/family/{familyId}", "/api/v1/family/{familyId}/members/{membershipId}")
                            .access(access.familyOwner())
                        .requestMatchers(GET, "/api/v1/role/{familyId}")
                            .access(access.familyAccess(Access.SHOW_ROLES))
                        .requestMatchers(POST, "/api/v1/role")
                            .access(access.bodyAccess(Access.MANAGE_ROLE))
                        .requestMatchers(PUT, "/api/v1/role")
                            .access(access.bodyAccess(Access.MANAGE_ROLE))
                        .requestMatchers(DELETE, "/api/v1/role")
                            .access(access.bodyAccess(Access.MANAGE_ROLE))
                        .requestMatchers(POST, "/api/v1/role/attach", "/api/v1/role/detach")
                            .access(access.bodyAccess(Access.MANAGE_MEMBER_ROLES))
                        .requestMatchers(GET, "/api/v1/task/{familyId}", "/api/v1/task/{familyId}/active")
                            .access(access.familyAccess(Access.SHOW_TASKS))
                        .requestMatchers(POST, "/api/v1/task/create")
                            .access(access.taskCreation())
                        .requestMatchers(PUT, "/api/v1/task/update")
                            .access(access.taskChange(Access.UPDATE_TASK))
                        .requestMatchers(DELETE, "/api/v1/task")
                            .access(access.taskChange(Access.DELETE_TASK))
                        .requestMatchers(POST, "/api/v1/task/mark-check")
                            .access(access.taskProgress())
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthService authService, PasswordEncoder passwordEncoder) {
        var provider = new DaoAuthenticationProvider(authService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
