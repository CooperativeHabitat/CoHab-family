package by.magofrays.security;


import by.magofrays.entity.SuperRole;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AbstractAuthenticationToken;

import java.util.List;
import java.util.UUID;

@Builder
public class MemberPrincipal extends AbstractAuthenticationToken {
    @Getter
    private UUID id;
    private String username;
    @JsonIgnore
    private String password;
    private SuperRole superRole;

    @Override
    public @Nullable Object getCredentials() {
        return List.of(superRole);
    }

    @Override
    public @Nullable Object getPrincipal() {
        return id;
    }
}
