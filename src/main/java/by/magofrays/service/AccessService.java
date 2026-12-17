package by.magofrays.service;

import by.magofrays.entity.Access;
import by.magofrays.entity.Family;
import by.magofrays.entity.FamilyMember;
import by.magofrays.exception.BusinessException;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.FamilyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccessService {
    private static final String CACHE_NAME = "family:accesses";
    private static final String CACHE_KEY = "#familyId.toString() + ':' + #memberId";
    private final FamilyMemberRepository memberRepository;
    private final FamilyRepository familyRepository;

    Family requireFamily(UUID familyId) {
        return familyRepository.findById(familyId).orElseThrow(() ->
                new BusinessException(HttpStatus.NOT_FOUND, "Семьи с id " + familyId + " не существует"));
    }

    FamilyMember requireMembership(Family family, UUID memberId) {
        return memberRepository.findByMember_IdAndFamily_Id(memberId, family.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "Пользователь не состоит в этой семье"));
    }

    FamilyMember requireAccess(UUID familyId, UUID memberId, Access permission) {
        return requireAccess(requireFamily(familyId), memberId, permission);
    }

    FamilyMember requireAccess(Family family, UUID memberId, Access permission) {
        var membership = requireMembership(family, memberId);
        requireAccess(membership, permission);
        return membership;
    }

    void requireAccess(FamilyMember membership, Access permission) {
        var family = membership.getFamily();
        if (family.getCreatedBy().getId().equals(membership.getMember().getId())) {
            return;
        }
        boolean granted = membership.getRoles().stream()
                .anyMatch(role -> role.getAccessList().contains(permission.name()));
        if (!granted) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Требуется разрешение " + permission.name());
        }
    }

    @Transactional(readOnly = true)
    @Cacheable(value = CACHE_NAME, key = CACHE_KEY)
    public List<String> findAccesses(UUID familyId, UUID memberId) {
        var familyMember = memberRepository.findByMember_IdAndFamily_Id(memberId, familyId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN,
                        "Пользователь не состоит в этой семье"));
        return familyMember.getRoles().stream()
                .flatMap(role -> role.getAccessList().stream())
                .distinct()
                .toList();
    }

    @CacheEvict(value = CACHE_NAME, key = CACHE_KEY)
    public void evictAccesses(UUID familyId, UUID memberId) {
    }
}
