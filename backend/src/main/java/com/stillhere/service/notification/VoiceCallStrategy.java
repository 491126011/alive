package com.stillhere.service.notification;

import com.stillhere.domain.enums.ContactType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 语音电话通知策略
 * 
 * 【核心通知渠道】
 * 语音电话是最紧急、最有效的通知方式
 * 适用于用户超时未打卡的最高优先级场景
 * 
 * 【接入说明】
 * 1. 阿里云语音：https://www.aliyun.com/product/vms
 * 2. 腾讯云语音：https://cloud.tencent.com/product/vms
 * 3. Twilio语音：https://www.twilio.com/voice
 * 
 * 【配置项】application.yml:
 * notification:
 * voice:
 * provider: aliyun
 * access-key: xxx
 * secret-key: xxx
 * called-show-number: 4001234567 # 被叫显示号码
 * tts-code: TTS_123456 # 语音模板ID
 */
@Slf4j
@Component
public class VoiceCallStrategy implements NotificationStrategy {

    @Value("${notification.voice.provider:aliyun}")
    private String provider;

    @Value("${notification.voice.access-key:}")
    private String accessKey;

    @Value("${notification.voice.secret-key:}")
    private String secretKey;

    @Value("${notification.voice.called-show-number:4001234567}")
    private String calledShowNumber;

    @Value("${notification.voice.tts-code:TTS_EMERGENCY}")
    private String ttsCode;

    @Value("${notification.voice.play-times:2}")
    private int playTimes;

    @Override
    public boolean send(String target, String message) {
        log.info("[语音电话] 准备拨打 -> 目标: {}, 服务商: {}", maskPhone(target), provider);
        
        try {
            boolean success = switch (provider.toLowerCase()) {
                case "aliyun" -> callViaAliyun(target, message);
                case "twilio" -> callViaTwilio(target, message);
                case "tencent" -> callViaTencent(target, message);
                default -> {
                    log.warn("[语音电话] 未知的服务商: {}, 使用模拟拨打", provider);
                    yield mockCall(target, message);
                }
            };
            
            if (success) {
                log.info("[语音电话] 呼叫发起成功 -> 目标: {}", maskPhone(target));
            }
            return success;
            
        } catch (Exception e) {
            log.error("[语音电话] 呼叫失败 -> 目标: {}, 错误: {}", maskPhone(target), e.getMessage(), e);
            return false;
        }
    }

    /**
     * 阿里云语音通知
     * 
     * 【伪代码】实际接入需添加依赖：
     * <dependency>
     * <groupId>com.aliyun</groupId>
     * <artifactId>dyvmsapi20170525</artifactId>
     * <version>2.0.0</version>
     * </dependency>
     * 
     * 【语音模板示例】
     * TTS模板内容：您好，您是${name}的紧急联系人。${name}已超过${hours}小时未在"活着么"APP打卡，
     * 请您立即联系确认其安全状况。如已确认安全，请忽略此电话。
     */
    private boolean callViaAliyun(String target, String message) {
        log.debug("[阿里云语音] 开始呼叫...");

        /*
         * // ========== 阿里云语音实际代码 ==========
         * import com.aliyun.dyvmsapi20170525.Client;
         * import com.aliyun.dyvmsapi20170525.models.*;
         * import com.aliyun.teaopenapi.models.Config;
         * 
         * Config config = new Config()
         * .setAccessKeyId(accessKey)
         * .setAccessKeySecret(secretKey)
         * .setEndpoint("dyvmsapi.aliyuncs.com");
         * 
         * Client client = new Client(config);
         * 
         * // 使用 TTS 文本转语音方式
         * SingleCallByTtsRequest request = new SingleCallByTtsRequest()
         * .setCalledShowNumber(calledShowNumber) // 被叫显示号码
         * .setCalledNumber(target) // 被叫号码
         * .setTtsCode(ttsCode) // TTS模板ID
         * .setTtsParam("{\"content\":\"" + message + "\"}")
         * .setPlayTimes(playTimes); // 播放次数
         * 
         * SingleCallByTtsResponse response = client.singleCallByTts(request);
         * 
         * return "OK".equals(response.getBody().getCode());
         * // ==========================================
         */

        // MVP阶段：模拟呼叫成功
        log.info("[阿里云语音] 模拟呼叫成功 -> {} (播放{}次)", maskPhone(target), playTimes);
        return true;
    }

    /**
     * Twilio语音通知
     * 
     * 【伪代码】实际接入：
     * Twilio语音使用TwiML来控制通话流程
     */
    private boolean callViaTwilio(String target, String message) {
        log.debug("[Twilio语音] 开始呼叫...");

        /*
         * // ========== Twilio语音实际代码 ==========
         * import com.twilio.Twilio;
         * import com.twilio.rest.api.v2010.account.Call;
         * import com.twilio.type.PhoneNumber;
         * import com.twilio.type.Twiml;
         * 
         * Twilio.init(accessKey, secretKey);
         * 
         * // 构建TwiML - 文本转语音
         * String twiml = String.format(
         * "<Response><Say language=\"zh-CN\" voice=\"alice\">%s</Say></Response>",
         * message
         * );
         * 
         * Call call = Call.creator(
         * new PhoneNumber(target),
         * new PhoneNumber(calledShowNumber),
         * new Twiml(twiml)
         * ).create();
         * 
         * return call.getStatus() != Call.Status.FAILED;
         * // ========================================
         */

        // MVP阶段：模拟呼叫成功
        log.info("[Twilio语音] 模拟呼叫成功 -> {}", maskPhone(target));
        return true;
    }

    /**
     * 腾讯云语音通知
     */
    private boolean callViaTencent(String target, String message) {
        log.debug("[腾讯云语音] 开始呼叫...");

        // MVP阶段：模拟呼叫成功
        log.info("[腾讯云语音] 模拟呼叫成功 -> {}", maskPhone(target));
        return true;
    }

    /**
     * 模拟呼叫（开发测试用）
     */
    private boolean mockCall(String target, String message) {
        log.info("[模拟语音] 呼叫 -> 目标: {}, 内容: {}", maskPhone(target), message);
        // 模拟呼叫延迟
        try {
            Thread.sleep(200);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return true;
    }

    /**
     * 手机号脱敏显示
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    @Override
    public ContactType getType() {
        return ContactType.VOICE_CALL;
    }
}
