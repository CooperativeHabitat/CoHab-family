package by.magofrays.security;

import by.magofrays.exception.BusinessException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.WebUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class AuthorizationRequestFilter extends OncePerRequestFilter {
    private final HandlerExceptionResolver exceptions;

    AuthorizationRequestFilter(HandlerExceptionResolver exceptions) {
        this.exceptions = exceptions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var replayable = new AuthorizationRequest(request);
        try {
            chain.doFilter(replayable, response);
        } catch (BusinessException ex) {
            exceptions.resolveException(replayable, response, null, ex);
        }
    }

    public static JsonNode json(HttpServletRequest request, JsonMapper mapper) {
        var wrapped = WebUtils.getNativeRequest(request, AuthorizationRequest.class);
        if (wrapped == null) {
            throw new IllegalStateException("Отсутствует обёртка запроса авторизации");
        }
        return wrapped.json(mapper);
    }

    private static final class AuthorizationRequest extends HttpServletRequestWrapper {
        private static final int MAX_BODY_BYTES = 1024 * 1024;
        private static final MediaType JSON_SUBTYPE = MediaType.valueOf("application/*+json");
        private byte[] body;

        AuthorizationRequest(HttpServletRequest request) {
            super(request);
        }

        JsonNode json(JsonMapper mapper) {
            try {
                String type = getContentType();
                var mediaType = type == null ? null : MediaType.parseMediaType(type);
                if (!MediaType.APPLICATION_JSON.isCompatibleWith(mediaType) && !JSON_SUBTYPE.isCompatibleWith(mediaType)) {
                    throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Ожидается application/json");
                }
                body = super.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
                if (body.length > MAX_BODY_BYTES) {
                    throw new BusinessException(HttpStatus.CONTENT_TOO_LARGE, "Слишком большой запрос");
                }
                var json = mapper.reader().with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).readTree(body);
                if (json == null || !json.isObject()) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "Ожидается объект JSON");
                }
                return json;
            } catch (IOException | JacksonException | IllegalArgumentException ex) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "Некорректное тело запроса");
            }
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (body == null) {
                return super.getInputStream();
            }
            var replay = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return replay.read();
                }

                @Override
                public int read(byte[] bytes, int offset, int length) {
                    return replay.read(bytes, offset, length);
                }

                @Override
                public boolean isFinished() {
                    return replay.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Асинхронное чтение тела запроса авторизации не поддерживается");
                }
            };
        }

        @Override
        public BufferedReader getReader() throws IOException {
            if (body == null) {
                return super.getReader();
            }
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
