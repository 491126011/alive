package com.stillhere.controller;

import com.stillhere.domain.Result;
import com.stillhere.domain.entity.User;
import com.stillhere.mapper.UserMapper;
import com.stillhere.util.JwtUtil;
import com.stillhere.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import lombok.extern.slf4j.Slf4j;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Autowired
    private com.stillhere.util.EncryptionUtil encryptionUtil;

    @Autowired
    private UserService userService;

    @Autowired
    private com.stillhere.util.RsaUtil rsaUtil;

    @GetMapping("/public-key")
    public Result<String> getPublicKey() {
        return Result.success(rsaUtil.getPublicKey());
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> request) {
        System.out.println("[Auth] Login request for: " + request.get("phone"));
        String phone = rsaUtil.decrypt(request.get("phone"));
        // 解密传输中的密码
        String password = rsaUtil.decrypt(request.get("password"));

        // 1. 加密手机号进行查询
        String encryptedPhone = encryptionUtil.encrypt(phone);

        User user = userMapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>()
                .eq("phone", encryptedPhone));

        // 2. 使用 BCrypt 验证密码
        if (user != null && passwordEncoder.matches(password, user.getPasswordHash())) {
            String token = jwtUtil.generateToken(phone, user.getId());
            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("userId", user.getId());
            response.put("username", user.getNickname());
            return Result.success(response);
        }

        return Result.error(401, "用户名或密码错误");
    }

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@RequestBody Map<String, String> request) {
        String phone = rsaUtil.decrypt(request.get("phone"));
        // 解密传输中的密码
        String password = rsaUtil.decrypt(request.get("password"));
        String email = request.get("email");

        if (phone == null || phone.length() < 11) {
            return Result.error(400, "手机号长度不合法");
        }

        User user = userService.register(phone, password, email);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", user.getId());
        return Result.success("注册成功", response);
    }
}
