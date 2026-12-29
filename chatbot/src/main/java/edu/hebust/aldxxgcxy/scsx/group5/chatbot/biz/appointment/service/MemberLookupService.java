package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper.MemberLookupMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MemberLookupService {

    private final MemberLookupMapper memberLookupMapper;

    public MemberBrief requireMember(Long memberId) {
        if (memberId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员不能为空");
        }
        MemberBrief member = memberLookupMapper.findById(memberId);
        if (member == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会员不存在: " + memberId);
        }
        return member;
    }

    public MemberBrief requireUniqueByName(String name) {
        if (name == null || name.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员姓名不能为空");
        }
        List<MemberBrief> found = memberLookupMapper.findByName(name.trim());
        if (found == null || found.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "未找到会员：" + name.trim() + "，请先在会员档案中创建");
        }
        if (found.size() > 1) {
            throw new BizException(ErrorCode.STATE_ERROR,
                    "存在多个同名会员「" + name.trim() + "」，请到会员档案页确认后再操作");
        }
        return found.get(0);
    }

    public List<Long> findIdsByNameLike(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        List<Long> ids = memberLookupMapper.findIdsByNameLike(name.trim());
        return ids == null ? List.of() : ids;
    }

    public Map<Long, String> namesByIds(Collection<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return result;
        }
        List<MemberBrief> members = memberLookupMapper.findByIds(distinct);
        if (members != null) {
            for (MemberBrief member : members) {
                result.put(member.getId(), member.getName());
            }
        }
        return result;
    }
}
