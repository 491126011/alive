package com.stillhere.util;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import java.security.*;
import java.util.Base64;

/**
 * RSA 加密工具类
 * 用于前后端安全数据传输
 */
@Component
public class RsaUtil {

    private final String publicKey;
    private final PrivateKey privateKey;

    public RsaUtil() throws NoSuchAlgorithmException {
        // 初始化时生成密钥对
        KeyPairGenerator keyPairGen = KeyPairGenerator.getInstance("RSA");
        keyPairGen.initialize(2048);
        KeyPair keyPair = keyPairGen.generateKeyPair();

        this.privateKey = keyPair.getPrivate();
        this.publicKey = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        System.out.println("[RSA] Key pair generated successfully");
    }

    public String getPublicKey() {
        return publicKey;
    }

    /**
     * 使用私钥解密
     * 
     * @param encryptedData Base64 格式的加密数据
     * @return 明文
     */
    public String decrypt(String encryptedData) {
        try {
            Cipher cipher = Cipher.getInstance("RSA");
            cipher.init(Cipher.DECRYPT_MODE, privateKey);
            byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(encryptedData));
            return new String(decrypted);
        } catch (Exception e) {
            System.err.println("[RSA] Decryption failed: " + e.getMessage());
            throw new RuntimeException("RSA 解密失败，请重试");
        }
    }
}
