package by.magofrays.controller;

import by.magofrays.dto.request.GoogleLoginRequest;
import by.magofrays.dto.request.LoginRequest;
import by.magofrays.dto.request.RefreshTokenRequest;
import by.magofrays.dto.request.RegistrationRequest;
import by.magofrays.dto.response.LoginResponse;
import by.magofrays.security.AuthTokenService;
import by.magofrays.security.GoogleSignIn;
import by.magofrays.security.MemberAuthenticationToken;
import by.magofrays.service.MemberService;
import by.magofrays.validation.LoginGroup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthTokenService tokens;
    private final AuthenticationManager authenticationManager;
    private final MemberService memberService;
    private final GoogleSignIn googleSignIn;

    @Operation(summary = "Получить access- и refresh-токены по логину и паролю")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Validated(LoginGroup.class) LoginRequest request) {
        var auth = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
        return tokenResponse(HttpStatus.OK, tokens.issue(MemberAuthenticationToken.requirePrincipal(auth)));
    }

    @Operation(summary = "Зарегистрировать пользователя и получить пару токенов")
    @PostMapping("/registration")
    public ResponseEntity<LoginResponse> registration(@RequestBody @Validated RegistrationRequest request) {
        return tokenResponse(HttpStatus.CREATED, tokens.issue(memberService.register(request)));
    }

    @Operation(summary = "Обменять код авторизации Google на пару токенов CoHab",
            description = "Клиент передаёт одноразовый код Google. Сервер получает и проверяет ID-токен Google.")
    @ApiResponse(responseCode = "200", description = "Access- и refresh-токены CoHab")
    @ApiResponse(responseCode = "400", description = "Отсутствует код или заголовок X-Requested-With")
    @ApiResponse(responseCode = "401", description = "Google отклонил код или ID-токен не прошёл проверку")
    @ApiResponse(responseCode = "502", description = "Ошибка при обращении к Google")
    @ApiResponse(responseCode = "503", description = "Вход через Google не настроен")
    @PostMapping(value = "/google", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<LoginResponse> google(
            @Parameter(example = "XMLHttpRequest") @RequestHeader("X-Requested-With")
            @Pattern(regexp = "(?i)XMLHttpRequest") String requestedWith,
            @RequestBody @Validated GoogleLoginRequest request) {
        return tokenResponse(HttpStatus.OK, tokens.issue(googleSignIn.authenticate(request.code())));
    }

    @Operation(summary = "Обновить access-токен CoHab",
            description = "Передайте refresh-токен в теле запроса. Ответ содержит новую пару токенов.")
    @ApiResponse(responseCode = "200", description = "Новые access- и refresh-токены")
    @ApiResponse(responseCode = "400", description = "Отсутствует refresh-токен")
    @ApiResponse(responseCode = "401", description = "Refresh-токен недействителен, просрочен или уже использован")
    @PostMapping(value = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<LoginResponse> refresh(@RequestBody @Validated RefreshTokenRequest request) {
        return tokenResponse(HttpStatus.OK, tokens.refresh(request.refreshToken()));
    }

    @PostMapping("/isAuthenticated")
    public void isAuthenticated() {
    }

    @PostMapping("/isUser")
    public void isUser() {
    }

    private ResponseEntity<LoginResponse> tokenResponse(HttpStatus status, LoginResponse response) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(response);
    }
}
