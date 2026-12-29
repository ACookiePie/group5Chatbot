package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class QuantityUtil {

    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal MAX = new BigDecimal("99999999.99");

    private QuantityUtil() {
    }

    public static BigDecimal normalize(BigDecimal raw, String label) {
        if (raw == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能为空");
        }
        if (raw.stripTrailingZeros().scale() > 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "最多保留 2 位小数");
        }
        BigDecimal value;
        try {
            value = raw.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "最多保留 2 位小数");
        }
        if (value.abs().compareTo(MAX) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "超出可记录范围");
        }
        return value;
    }

    public static BigDecimal normalizeNonNegative(BigDecimal raw, String label) {
        BigDecimal value = normalize(raw, label);
        if (value.signum() < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能为负数");
        }
        return value;
    }

    public static BigDecimal normalizeNullableNonNegative(BigDecimal raw, String label) {
        if (raw == null) {
            return ZERO;
        }
        return normalizeNonNegative(raw, label);
    }
}
