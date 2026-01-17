package com.stillhere.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.stillhere.domain.Result;
import com.stillhere.domain.entity.Contact;
import com.stillhere.mapper.ContactMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/contacts")
public class ContactController {

    private final ContactMapper contactMapper;
    private final com.stillhere.util.RsaUtil rsaUtil;
    private final com.stillhere.util.EncryptionUtil encryptionUtil;

    public ContactController(ContactMapper contactMapper, com.stillhere.util.RsaUtil rsaUtil,
            com.stillhere.util.EncryptionUtil encryptionUtil) {
        this.contactMapper = contactMapper;
        this.rsaUtil = rsaUtil;
        this.encryptionUtil = encryptionUtil;
    }

    @GetMapping
    public Result<java.util.List<java.util.Map<String, Object>>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        List<Contact> contacts = contactMapper.selectList(
                new QueryWrapper<Contact>().eq("user_id", userId).orderByAsc("priority"));

        java.util.List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        for (Contact contact : contacts) {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("id", contact.getId());
            map.put("name", contact.getName());
            map.put("relation", contact.getRelation());
            map.put("contactType", contact.getContactType());
            map.put("isEnabled", contact.getIsEnabled());
            map.put("priority", contact.getPriority());

            // 解密并脱敏
            String decryptedValue = encryptionUtil.decrypt(contact.getContactValue());
            map.put("contactValue", decryptedValue); // 编辑用明文

            String maskedValue = decryptedValue;
            if (contact.getContactType() == com.stillhere.domain.enums.ContactType.EMAIL
                    && decryptedValue.contains("@")) {
                String[] parts = decryptedValue.split("@");
                if (parts[0].length() > 2) {
                    maskedValue = parts[0].charAt(0) + "***" + parts[0].charAt(parts[0].length() - 1) + "@" + parts[1];
                } else {
                    maskedValue = parts[0].charAt(0) + "***@" + parts[1];
                }
            } else if (contact.getContactType() == com.stillhere.domain.enums.ContactType.SMS
                    && decryptedValue.length() >= 11) {
                maskedValue = decryptedValue.substring(0, 3) + "****"
                        + decryptedValue.substring(decryptedValue.length() - 4);
            }
            map.put("maskedValue", maskedValue);
            result.add(map);
        }
        return Result.success(result);
    }

    @PostMapping
    public Result<Contact> add(@RequestBody Contact contact, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");

        // RSA 解密传输的值 -> AES 加密存储
        try {
            String plainValue = rsaUtil.decrypt(contact.getContactValue());
            contact.setContactValue(encryptionUtil.encrypt(plainValue));
        } catch (Exception e) {
            log.error("Decrypt contact value failed", e);
            return Result.error(400, "非法字段内容");
        }

        contact.setUserId(userId);
        contact.setCreatedAt(OffsetDateTime.now());
        contact.setUpdatedAt(OffsetDateTime.now());
        contact.setIsEnabled(true);
        if (contact.getPriority() == null) {
            contact.setPriority(1);
        }
        contactMapper.insert(contact);
        return Result.success(contact);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Contact contact = contactMapper.selectById(id);
        if (contact == null || !contact.getUserId().equals(userId)) {
            return Result.error(403, "无权删除此联系人");
        }
        contactMapper.deleteById(id);
        return Result.success("联系人已删除", null);
    }

    @PutMapping("/{id}/toggle")
    public Result<Contact> toggle(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Contact contact = contactMapper.selectById(id);
        if (contact == null || !contact.getUserId().equals(userId)) {
            return Result.error(403, "操作非法");
        }
        contact.setIsEnabled(!contact.getIsEnabled());
        contact.setUpdatedAt(OffsetDateTime.now());
        contactMapper.updateById(contact);
        return Result.success(contact);
    }
}
