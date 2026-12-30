package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Comparator;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberRequestValidator {

    private final Validator validator;

    public <T> void validate(T request) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求参数不完整");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        violations.stream()
                .min(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .map(ConstraintViolation::getMessage)
                .ifPresent(message -> {
                    throw new BizException(ErrorCode.BAD_REQUEST, message);
                });
    }
}
