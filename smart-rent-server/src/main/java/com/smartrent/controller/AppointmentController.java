package com.smartrent.controller;

import com.smartrent.common.LoginUserContext;
import com.smartrent.common.Result;
import com.smartrent.dto.AppointmentCreateDTO;
import com.smartrent.entity.Appointment;
import com.smartrent.service.AppointmentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 预约看房接口
 *
 * 权限说明（角色已简化为 USER / ADMIN）：
 * - 预约 / 我的预约 / 收到的预约 / 确认：登录即可（服务层校验房源归属与本人预约）
 * - 取消：登录即可（服务层校验是否本人）
 */
@RestController
@RequestMapping("/appointment")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    /** 预约看房 */
    @PostMapping
    public Result<Long> create(@Valid @RequestBody AppointmentCreateDTO dto) {
        return Result.success(appointmentService.create(LoginUserContext.getUserId(), dto));
    }

    /** 我的预约 */
    @GetMapping("/my")
    public Result<List<Appointment>> my() {
        return Result.success(appointmentService.my(LoginUserContext.getUserId()));
    }

    /** 我收到的预约（预约我名下房源） */
    @GetMapping("/received")
    public Result<List<Appointment>> received() {
        return Result.success(appointmentService.received(LoginUserContext.getUserId()));
    }

    /** 确认预约 */
    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id) {
        appointmentService.confirm(id, LoginUserContext.getUserId());
        return Result.success();
    }

    /** 取消预约（租客或房东） */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        appointmentService.cancel(id, LoginUserContext.getUserId());
        return Result.success();
    }
}
