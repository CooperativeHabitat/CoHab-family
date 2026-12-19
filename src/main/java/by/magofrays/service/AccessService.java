package by.magofrays.service;

import by.magofrays.entity.FamilyMember;
import by.magofrays.exception.BusinessException;
import by.magofrays.repository.FamilyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccessService {
    private static final String CACHE_NAME = "family:accesses";
    private static final String CACHE_KEY = "#familyId.toString() + ':' + #memberId";
    private final FamilyMemberRepository members;
    private final CacheManager cacheManager;

    public FamilyMember requireMembership(UUID familyId, UUID memberId) {
        return members.findMembership(familyId, memberId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "Пользователь не состоит в этой семье"));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = CACHE_NAME, key = CACHE_KEY)
    public List<String> findAccesses(UUID familyId, UUID memberId) {
        return loadAccesses(familyId, memberId);
    }

    @Transactional
    @CachePut(value = CACHE_NAME, key = CACHE_KEY)
    public List<String> updateAccesses(UUID familyId, UUID memberId) {
        return loadAccesses(familyId, memberId);
    }

    @Transactional
    public void updateAccessesForMembers(UUID familyId, Collection<UUID> memberIds) {
        if (memberIds.isEmpty()) {
            return;
        }
        var cache = Objects.requireNonNull(cacheManager.getCache(CACHE_NAME));
        for (var member : members.findMembershipsWithRoles(familyId, memberIds)) {
            cache.put(familyId + ":" + member.getMember().getId(), accesses(member));
        }
    }

    @CacheEvict(value = CACHE_NAME, key = CACHE_KEY)
    public void evictAccesses(UUID familyId, UUID memberId) {
    }

    List<String> accesses(FamilyMember member) {
        return member.getRoles().stream().flatMap(role -> role.getAccessList().stream()).distinct().toList();
    }

    private List<String> loadAccesses(UUID familyId, UUID memberId) {
        return accesses(requireMembership(familyId, memberId));
    }
}
