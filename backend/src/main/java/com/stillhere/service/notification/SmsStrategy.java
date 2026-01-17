package com.stillhere.service.notification;

import com.stillhere.domain.enums.ContactType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 短信通知策略
 * 
 * 集成短信服务提供商（阿里云/Twilio等）发送短信通知
 * 短信是最快速、最可靠的触达方式之一
 * 
 * 【接入说明】
 * 1. 阿里云短信：https://www.aliyun.com/product/sms
 * 2. Twilio：https://www.twilio.com/
 * 3. 腾讯云短信：https://cloud.tencent.com/product/sms
 * 
 * 【配置项】application.yml:
 * notification:
 * sms:
 * provider: aliyun # aliyun / twilio / tencent
 * access-key: xxx
 * secret-key: xxx
 * sign-name: 活着么
 * template-code: SMS_123456789
 */
@Slf4j
@Component
public class SmsStrategy implements NotificationStrategy {

    @Value("${notification.sms.provider:aliyun}")
    private String provider;

    @Value("${notification.sms.access-key:}")
    private String accessKey;

    @Value("${notification.sms.secret-key:}")
    private String secretKey;

    @Value("${notification.sms.sign-name:活着么}")
    private String signName;

    @Value("${notification.sms.template-code:SMS_EMERGENCY_ALERT}")
    private String templateCode;

    @Override
    public boolean send(String target, String message) {
        log.info("[短信通知] 准备发送 -> 目标: {}, 服务商: {}", maskPhone(target), provider);
        
        try {
            // 根据配置的服务商选择不同的发送实现
            boolean success = switch (provider.toLowerCase()) {
                case "aliyun" -> sendViaAliyun(target, message);
                case "twilio" -> sendViaTwilio(target, message);
                case "tencent" -> sendViaTencent(target, message);
                default -> {
                    log.warn("[短信通知] 未知的服务商: {}, 使用模拟发送", provider);
                    yield mockSend(target, message);
                }
            };
            
            if (success) {
                log.info("[短信通知] 发送成功 -> 目标: {}", maskPhone(target));
            }
            return success;
            
        } catch (Exception e) {
            log.error("[短信通知] 发送失败 -> 目标: {}, 错误: {}", maskPhone(target), e.getMessage(), e);
            return false;
        }
    }

    /**
     * 阿里云短信发送
     * 
     * 【伪代码】实际接入需添加依赖：
     * <dependency>
     * <groupId>com.aliyun</groupId>
     * <artifactId>dysmsapi20170525</artifactId>
     * <version>2.0.24</version>
     * </dependency>
     */
    private boolean sendViaAliyun(String target, String message) {
        log.debug("[阿里云短信] 开始发送...");

        /*
         * // ========== 阿里云短信实际代码 ==========
         * import com.aliyun.dysmsapi20170525.Client;
         * import com.aliyun.dysmsapi20170525.models.*;
         * import com.aliyun.teaopenapi.models.Config;
         * 
         * Config config = new Config()
         * .setAccessKeyId(accessKey)
         * .setAccessKeySecret(secretKey)
         * .setEndpoint("dysmsapi.aliyuncs.com");
         * 
         * Client client = new Client(config);
         * 
         * SendSmsRequest request = new SendSmsRequest()
         * .setPhoneNumbers(target)
         * .setSignName(signName)
         * .setTemplateCode(templateCode)
         * .setTemplateParam("{\"message\":\"" + message + "\"}");
         * 
         * SendSmsResponse response = client.sendSms(request);
         * 
         * return "OK".equals(response.getBody().getCode());
         * // ========================================
         */

        // MVP阶段：模拟发送成功
        log.info("[阿里云短信] 模拟发送成功 -> {}", maskPhone(target));
        return true;
    }

    /**
     * Twilio短信发送（国际短信）
     * 
     * 【伪代码】实际接入需添加依赖：
     * <dependency>
     * <groupId>com.twilio.sdk</groupId>
     * <artifactId>twilio</artifactId>
     * <version>9.0.0</version>
     * </dependency>
     */
    private boolean sendViaTwilio(String target, String message) {
        log.debug("[Twilio短信] 开始发送...");

        /*
         * // ========== Twilio实际代码 ==========
         * import com.twilio.Twilio;
         * import com.twilio.rest.api.v2010.account.Message;
         * import com.twilio.type.PhoneNumber;
         * 
         * Twilio.init(accessKey, secretKey);
         * 
         * Message twilioMessage = Message.creator(
         * new PhoneNumber(target), // 目标手机号（需要+国家码）
         * new PhoneNumber("+1234567890"), // 发送方号码（Twilio分配）
         * "【活着么】" + message
         * ).create();
         * 
         * return twilioMessage.getStatus() != Message.Status.FAILED;
         * // ====================================
         */

        // MVP阶段：模拟发送成功
        log.info("[Twilio短信] 模拟发送成功 -> {}", maskPhone(target));
        return true;
    }

    /**
     * 腾讯云短信发送
     */
    private boolean sendViaTencent(String target, String message) {
        log.debug("[腾讯云短信] 开始发送...");

        // MVP阶段：模拟发送成功
        log.info("[腾讯云短信] 模拟发送成功 -> {}", maskPhone(target));
        return true;
    }

    /**
     * 模拟发送（开发测试用）
     */
    private boolean mockSend(String target, String message) {
        log.info("[模拟短信] 发送 -> 目标: {}, 内容: {}", maskPhone(target), message);
        // 模拟网络延迟
        try {
            Thread.sleep(100);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return true;
    }

    /**
     * 手机号脱敏显示
     * 13812345678 -> 138****5678
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    @Override
    public ContactType getType() {
        return ContactType.SMS;
    }
}
