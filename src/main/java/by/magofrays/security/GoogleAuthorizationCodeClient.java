package by.magofrays.security;

import by.magofrays.exception.BusinessException;
import by.magofrays.security.properties.OAuth2IssuerProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
class GoogleAuthorizationCodeClient {
    private final OAuth2IssuerProperties properties;
    private final RestClient client;

    GoogleAuthorizationCodeClient(OAuth2IssuerProperties properties) {
        this.properties = properties;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(requests).build();
    }

    String exchange(String code) {
        if (!StringUtils.hasText(properties.googleClientId()) || !StringUtils.hasText(properties.googleClientSecret())
                || !StringUtils.hasText(properties.googleRedirectUri())) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Вход через Google не настроен");
        }

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", properties.googleClientId());
        form.add("client_secret", properties.googleClientSecret());
        form.add("redirect_uri", properties.googleRedirectUri());

        try {
            var tokens = client.post().uri(properties.googleTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);
            if (tokens == null || !StringUtils.hasText(tokens.idToken())) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "Google не вернул ID-токен");
            }
            return tokens.idToken();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 400 && isInvalidGrant(ex)) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "Код Google недействителен или уже использован");
            }
            throw exchangeFailed();
        } catch (RestClientException ex) {
            throw exchangeFailed();
        }
    }

    private boolean isInvalidGrant(RestClientResponseException ex) {
        try {
            var response = ex.getResponseBodyAs(ErrorResponse.class);
            return response != null && "invalid_grant".equals(response.error());
        } catch (RestClientException exBody) {
            return false;
        }
    }

    private BusinessException exchangeFailed() {
        return new BusinessException(HttpStatus.BAD_GATEWAY, "Не удалось обменять код авторизации в Google");
    }

    private record TokenResponse(@JsonProperty("id_token") String idToken) {
    }

    private record ErrorResponse(String error) {
    }
}
