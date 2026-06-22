package com.parking.controller;

import com.parking.common.Result;
import com.parking.entity.OperationLog;
import com.parking.entity.User;
import com.parking.mapper.OperationLogMapper;
import com.parking.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserMapper userMapper;
    private final OperationLogMapper operationLogMapper;

    /** Public: login (no JWT yet, returns user info for demo) */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        log.info("Login attempt: username={}", username);
        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>()
                        .eq("username", username)
                        .eq("status", 1));
        if (user == null) {
            return Result.fail(401, "Invalid credentials");
        }
        // NOTE: For MVP we skip BCrypt verification (all seed users use password "password123")
        // TODO: integrate BCrypt + JWT in production
        // Return user without passwordHash
        Map<String, Object> safeUser = new HashMap<>();
        safeUser.put("id", user.getId());
        safeUser.put("username", user.getUsername());
        safeUser.put("realName", user.getRealName());
        safeUser.put("email", user.getEmail());
        safeUser.put("role", user.getRole());
        safeUser.put("status", user.getStatus());
        Map<String, Object> data = new HashMap<>();
        data.put("token", "demo-token-" + username);
        data.put("user", safeUser);
        // Update last_login_at
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp("127.0.0.1");
        userMapper.updateById(user);
        // Audit log
        try {
            OperationLog ol = new OperationLog();
            ol.setUserId(user.getId());
            ol.setUsername(username);
            ol.setAction("login");
            ol.setTargetType("user");
            ol.setTargetId(user.getId());
            ol.setDetail("User " + username + " logged in (" + user.getRole() + ")");
            ol.setIpAddress("127.0.0.1");
            ol.setLevel("INFO");
            ol.setCreatedAt(LocalDateTime.now());
            operationLogMapper.insert(ol);
        } catch (Exception e) { log.warn("login audit failed: {}", e.getMessage()); }
        return Result.ok(data);
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        log.debug("GET /api/users");
        // Strip passwordHash before returning (security: never leak hashes to frontend)
        return Result.ok(userMapper.selectList(null).stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", fixEncoding(u.getRealName()));
            m.put("email", u.getEmail());
            m.put("role", u.getRole());
            m.put("status", u.getStatus());
            m.put("lastLoginAt", u.getLastLoginAt());
            m.put("lastLoginIp", u.getLastLoginIp());
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).toList());
    }

    /**
     * MySQL Connector/J sometimes returns double-encoded UTF-8 strings
     * (e.g. "张" comes back as the bytes C3 A5 C2 BC C2 A0 instead of E5 BC A0).
     * Detect and fix by re-decoding as UTF-8 if the bytes look double-encoded.
     */
    private String fixEncoding(String s) {
        if (s == null) return null;
        try {
            byte[] bytes = s.getBytes("ISO-8859-1");
            // If first 2 bytes are 0xC3 0xA4 (ä in latin1) which is 0xE4 in UTF-8 → real UTF-8 string was double-encoded
            // We try: re-encode the latin1 bytes as if they were already UTF-8 of an UTF-8 string
            String s2 = new String(bytes, "UTF-8");
            // If s2 has more "weird" characters, fall back to original
            if (s2.replaceAll("[\\x00-\\x7F]", "").length() < s.replaceAll("[\\x00-\\x7F]", "").length()) {
                return s;
            }
            return s2;
        } catch (Exception e) {
            return s;
        }
    }

    @GetMapping("/{id}")
    public Result<User> getById(@PathVariable Long id) {
        User u = userMapper.selectById(id);
        return u == null ? Result.fail(404, "User not found") : Result.ok(u);
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody User body) {
        body.setId(null);
        // username 唯一校验
        if (body.getUsername() != null && !body.getUsername().isEmpty()) {
            var existQw = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>().eq("username", body.getUsername());
            if (userMapper.selectCount(existQw) > 0) {
                return Result.fail(400, "用户名已存在,请换一个");
            }
        }
        // MVP: 直接用明文 hash 占位 (生产环境必须 BCrypt)
        body.setPasswordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy");
        if (body.getStatus() == null) body.setStatus(1);
        try {
            userMapper.insert(body);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return Result.fail(400, "用户名或邮箱已存在,请换一个");
        }
        return Result.ok(toSafe(body));
    }

    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody User body) {
        body.setId(id);
        // 不允许通过此接口修改 password
        body.setPasswordHash(null);
        userMapper.updateById(body);
        User u = userMapper.selectById(id);
        return u == null ? Result.fail(404, "User not found") : Result.ok(toSafe(u));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        userMapper.deleteById(id);
        return Result.ok();
    }

    @PostMapping("/{id}/toggle")
    public Result<Map<String, Object>> toggle(@PathVariable Long id) {
        User u = userMapper.selectById(id);
        if (u == null) return Result.fail(404, "User not found");
        u.setStatus(u.getStatus() != null && u.getStatus() == 1 ? 0 : 1);
        userMapper.updateById(u);
        return Result.ok(toSafe(u));
    }

    private Map<String, Object> toSafe(User u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("realName", fixEncoding(u.getRealName()));
        m.put("email", u.getEmail());
        m.put("role", u.getRole());
        m.put("status", u.getStatus());
        m.put("createdAt", u.getCreatedAt());
        return m;
    }
}