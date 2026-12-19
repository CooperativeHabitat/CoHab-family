package by.magofrays.security;

import by.magofrays.entity.Access;
import by.magofrays.exception.BusinessException;
import by.magofrays.service.AccessValidatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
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
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;
import java.util.function.BiConsumer;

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
            AccessValidatorService access, JsonMapper jsonMapper,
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
                            .access(familyAccess(access, Access.SHOW_MEMBERS))
                        .requestMatchers(GET, "/api/v1/family/{familyId}/accesses")
                            .access(verified((member, context) -> access.requireMembership(familyId(context), member)))
                        .requestMatchers(POST, "/api/v1/family/create-invitation")
                            .access(bodyAccess(access, Access.GENERATE_INVITE_LINK, jsonMapper))
                        .requestMatchers(PUT, "/api/v1/family")
                            .access(bodyAccess(access, Access.RENAME_FAMILY, jsonMapper))
                        .requestMatchers(DELETE, "/api/v1/family/{familyId}/members/me")
                            .access(verified((member, context) -> access.requireMembership(familyId(context), member)))
                        .requestMatchers(DELETE, "/api/v1/family/{familyId}")
                            .access(verified((member, context) -> access.requireFamilyOwner(familyId(context), member)))
                        .requestMatchers(GET, "/api/v1/role/{familyId}")
                            .access(familyAccess(access, Access.SHOW_ROLES))
                        .requestMatchers(POST, "/api/v1/role")
                            .access(bodyAccess(access, Access.MANAGE_ROLE, jsonMapper))
                        .requestMatchers(PUT, "/api/v1/role")
                            .access(bodyAccess(access, Access.MANAGE_ROLE, jsonMapper))
                        .requestMatchers(DELETE, "/api/v1/role")
                            .access(bodyAccess(access, Access.MANAGE_ROLE, jsonMapper))
                        .requestMatchers(POST, "/api/v1/role/attach", "/api/v1/role/detach")
                            .access(bodyAccess(access, Access.MANAGE_MEMBER_ROLES, jsonMapper))
                        .requestMatchers(GET, "/api/v1/task/{familyId}", "/api/v1/task/{familyId}/active")
                            .access(familyAccess(access, Access.SHOW_TASKS))
                        .requestMatchers(POST, "/api/v1/task/create").access(verified((member, context) -> {
                            var body = AuthorizationRequestFilter.json(context.getRequest(), jsonMapper);
                            access.requireTaskCreation(id(body, "familyId"), member, body.hasNonNull("issuedTo"));
                        }))
                        .requestMatchers(PUT, "/api/v1/task/update")
                            .access(taskChange(access, Access.UPDATE_TASK, jsonMapper))
                        .requestMatchers(DELETE, "/api/v1/task")
                            .access(taskChange(access, Access.DELETE_TASK, jsonMapper))
                        .requestMatchers(POST, "/api/v1/task/mark-check").access(verified((member, context) -> {
                            var body = AuthorizationRequestFilter.json(context.getRequest(), jsonMapper);
                            access.requireTaskProgress(id(body, "taskId"), member, body.hasNonNull("taskMarked"),
                                    body.hasNonNull("taskChecked"));
                        }))
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
                .build();
    }

    private static AuthorizationManager<RequestAuthorizationContext> familyAccess(
            AccessValidatorService access, Access permission) {
        return verified((member, context) -> access.requireAccess(familyId(context), member, permission));
    }

    private static AuthorizationManager<RequestAuthorizationContext> bodyAccess(
            AccessValidatorService access, Access permission, JsonMapper mapper) {
        return verified((member, context) -> {
            var body = AuthorizationRequestFilter.json(context.getRequest(), mapper);
            access.requireAccess(id(body, "familyId"), member, permission);
        });
    }

    private static AuthorizationManager<RequestAuthorizationContext> taskChange(
            AccessValidatorService access, Access permission, JsonMapper mapper) {
        return verified((member, context) -> {
            var body = AuthorizationRequestFilter.json(context.getRequest(), mapper);
            boolean assigning = permission == Access.UPDATE_TASK && body.hasNonNull("issuedTo");
            access.requireTaskChange(id(body, "familyId"), id(body, "taskId"), member, permission, assigning);
        });
    }

    private static AuthorizationManager<RequestAuthorizationContext> verified(
            BiConsumer<UUID, RequestAuthorizationContext> check) {
        return (authentication, context) -> {
            if (!(authentication.get() instanceof MemberAuthenticationToken token) || !token.isAuthenticated()
                    || token.getAuthorities().stream().noneMatch(role -> VERIFIED_USER.equals(role.getAuthority()))) {
                return new AuthorizationDecision(false);
            }
            check.accept(token.getPrincipal().getId(), context);
            return new AuthorizationDecision(true);
        };
    }

    private static UUID familyId(RequestAuthorizationContext context) {
        return id(context.getVariables().get("familyId"), "familyId");
    }

    private static UUID id(JsonNode body, String field) {
        return id(body.path(field).asString(null), field);
    }

    private static UUID id(String value, String field) {
        try {
            if (value != null && value.trim().length() == 36) {
                return UUID.fromString(value.trim());
            }
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Некорректный " + field);
        }
        throw new BusinessException(HttpStatus.BAD_REQUEST, "Некорректный " + field);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthService authService, PasswordEncoder passwordEncoder) {
        var provider = new DaoAuthenticationProvider(authService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
