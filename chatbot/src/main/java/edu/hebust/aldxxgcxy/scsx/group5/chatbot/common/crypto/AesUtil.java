package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AesUtil {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.crypto.key:}")
    private String key;

    public String encrypt(String plain) {
        if (plain == null || plain.isEmpty()) {
            return plain;
        }
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec(), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(encrypted);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "加密失败");
        }
    }

    public String decrypt(String stored) {
        if (stored == null || stored.isEmpty()) {
            return stored;
        }
        try {
            String[] parts = stored.split(":");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec(), new GCMParameterSpec(128, Base64.getDecoder().decode(parts[0])));
            byte[] plain = cipher.doFinal(Base64.getDecoder().decode(parts[1]));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "解密失败");
        }
    }

    private SecretKeySpec keySpec() {
        if (key == null || key.isBlank()) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "APP_CRYPTO_KEY 未配置");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(key);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "APP_CRYPTO_KEY 需为 Base64 编码的 32 字节");
        }
        if (bytes.length != 32) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "APP_CRYPTO_KEY 需为 Base64 编码的 32 字节");
        }
        return new SecretKeySpec(bytes, "AES");
    }
}