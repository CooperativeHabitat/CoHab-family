package by.magofrays.security;

import by.magofrays.entity.Member;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Getter
public final class MemberPrincipal implements UserDetails {
    private final UUID id;
    private final String username;
    @JsonIgnore
    private final String password;
    private final List<GrantedAuthority> authorities;

    public MemberPrincipal(Member member) {
        this(member.getId(), member.getUsername(), member.getPassword(), Stream.concat(
                Stream.of(member.getSuperRole().getAuthority()),
                member.getGlobalAuthorities().stream().map(authority -> authority.getName())
        ).toList());
    }

    public MemberPrincipal(UUID id, String username, String password, List<String> authorities) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.authorities = authorities.stream().distinct()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new).toList();
    }
}
