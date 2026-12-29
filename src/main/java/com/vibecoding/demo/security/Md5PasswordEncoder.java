package com.vibecoding.demo.security;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * @description: MD5 密码编码器,与数据库 CHAR(32) 的 MD5 密文匹配
 * <p>
 * 注意:MD5 无盐值且计算速度快,仅用于教学/演示。生产环境请使用 BCrypt、Argon2 等慢哈希算法。
 */
public class Md5PasswordEncoder implements PasswordEncoder {

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("rawPassword cannot be null");
        }
        return DigestUtils.md5DigestAsHex(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        // MD5 十六进制不区分大小写,使用常量时间比较避免时序攻击
        byte[] expected = encodedPassword.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        byte[] actual = encode(rawPassword).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }
}
