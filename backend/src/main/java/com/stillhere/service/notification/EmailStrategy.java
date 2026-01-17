package com.stillhere.service.notification;

import com.stillhere.domain.enums.ContactType;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * 邮件通知策略
 * 
 * 使用 JavaMail API 发送邮件通知
 * 适用于非紧急情况下的通知，如作为辅助通知渠道
 * 
 * 【配置说明】
 * 在 application.yml 中配置 SMTP 服务器信息：
 * spring:
 * mail:
 * host: smtp.example.com
 * port: 587
 * username: your-email@example.com
 * password: your-password
 */
@Slf4j
@Component
public class EmailStrategy implements NotificationStrategy {

    @Value("${spring.mail.host:smtp.example.com}")
    private String smtpHost;

    @Value("${spring.mail.port:587}")
    private int smtpPort;

    @Value("${spring.mail.username:noreply@stillhere.com}")
    private String username;

    @Value("${spring.mail.password:}")
    private String password;

    @Value("${spring.mail.from:活着么 <noreply@stillhere.com>}")
    private String fromAddress;

    @Override
    public boolean send(String target, String message) {
        log.info("[邮件通知] 准备发送 -> 目标: {}, 内容长度: {}", target, message.length());

        try {
            // 配置 SMTP 属性
            Properties props = new Properties();
            props.put("mail.smtp.host", smtpHost);
            props.put("mail.smtp.port", String.valueOf(smtpPort));
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");

            // 创建认证会话
            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            });

            // 构建邮件消息
            Message mimeMessage = new MimeMessage(session);
            mimeMessage.setFrom(new InternetAddress(fromAddress));
            mimeMessage.setRecipients(Message.RecipientType.TO, InternetAddress.parse(target));
            mimeMessage.setSubject("【紧急】活着么 - 用户安全警报");

            // 使用HTML格式，提升阅读体验
            String htmlContent = buildHtmlContent(message);
            mimeMessage.setContent(htmlContent, "text/html; charset=utf-8");

            // 发送邮件
            Transport.send(mimeMessage);

            log.info("[邮件通知] 发送成功 -> 目标: {}", target);
            return true;

        } catch (MessagingException e) {
            log.error("[邮件通知] 发送失败 -> 目标: {}, 错误: {}", target, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 构建HTML格式的邮件内容
     * 提供更好的视觉体验和可读性
     */
    private String buildHtmlContent(String message) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <style>
                        body { font-family: 'Microsoft YaHei', Arial, sans-serif; background: #f5f5f5; padding: 20px; }
                        .container { max-width: 600px; margin: 0 auto; background: #fff; border-radius: 8px; padding: 30px; box-shadow: 0 2px 10px rgba(0,0,0,0.1); }
                        .header { text-align: center; border-bottom: 2px solid #ff4757; padding-bottom: 20px; margin-bottom: 20px; }
                        .header h1 { color: #ff4757; margin: 0; font-size: 24px; }
                        .content { color: #333; line-height: 1.8; font-size: 16px; }
                        .alert { background: #fff3cd; border-left: 4px solid #ffc107; padding: 15px; margin: 20px 0; }
                        .footer { margin-top: 30px; padding-top: 20px; border-top: 1px solid #eee; color: #999; font-size: 12px; text-align: center; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>🚨 紧急安全警报</h1>
                        </div>
                        <div class="content">
                            <div class="alert">
                                %s
                            </div>
                            <p>请立即尝试联系此人，确认其安全状况。</p>
                            <p>如果您确认对方安全，请忽略此消息。</p>
                        </div>
                        <div class="footer">
                            <p>此邮件由"活着么"APP自动发送</p>
                            <p>如有疑问，请联系 491126011@qq.com</p>
                        </div>
                    </div>
                </body>
                </html>
                """
                .formatted(message);
    }

    @Override
    public ContactType getType() {
        return ContactType.EMAIL;
    }
}
