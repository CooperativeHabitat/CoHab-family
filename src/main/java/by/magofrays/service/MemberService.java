package by.magofrays.service;

import by.magofrays.dto.response.ReadFamilyMemberDto;
import by.magofrays.dto.response.ReadMemberDto;
import by.magofrays.entity.Member;
import by.magofrays.exception.BusinessException;
import by.magofrays.mapper.MemberMapper;
import by.magofrays.repository.FamilyMemberRepository;
import by.magofrays.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;


@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {
    private final MemberMapper memberMapper;
    private final MemberRepository memberRepository;
    private final FamilyMemberRepository memberships;
    private final FamilyMembershipReader membershipReader;

    @Transactional(readOnly = true)
    public List<ReadFamilyMemberDto> getFamilyMembers(UUID memberId) {
        requireMemberExists(memberId);
        return membershipReader.toDtos(memberships.findMemberMemberships(memberId));
    }

    @Transactional(readOnly = true)
    public boolean memberHasFamily(UUID memberId) {
        requireMemberExists(memberId);
        return memberships.countMemberships(memberId) > 0;
    }

    @Transactional(readOnly = true)
    public ReadMemberDto getMember(UUID memberId) {
        return memberMapper.toDto(requireMember(memberId));
    }

    private Member requireMember(UUID memberId) {
        return memberRepository.findProfileWithAuthorities(memberId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                "Пользователь с id: " + memberId + " не существует."));
    }

    private void requireMemberExists(UUID memberId) {
        if (!memberRepository.existsById(memberId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Пользователь с id: " + memberId + " не существует.");
        }
    }
}
