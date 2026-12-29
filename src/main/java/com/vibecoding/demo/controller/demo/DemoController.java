package com.vibecoding.demo.controller.demo;

import com.vibecoding.demo.common.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @description: 受保护的演示接口,用于验证鉴权效果
 */
@RestController
public class DemoController {

    /**
     * 登录用户(USER / ADMIN 均可)访问
     */
    @GetMapping("/user/profile")
    public ApiResponse<String> userProfile() {
        return ApiResponse.ok("登录用户可见的个人资料接口");
    }

    /**
     * 仅 ADMIN 角色可访问
     */
    //@PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/stats")
    public ApiResponse<String> adminStats() {
        return ApiResponse.ok("管理员可见的统计数据接口");
    }
}
