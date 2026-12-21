package com.aloc.sai.appointment;

import com.aloc.sai.appointment.docs.AppointmentControllerDocs;
import com.aloc.sai.appointment.dto.AppointmentConfirmRequest;
import com.aloc.sai.appointment.dto.AppointmentListResponse;
import com.aloc.sai.appointment.dto.AppointmentResponse;
import com.aloc.sai.appointment.dto.AppointmentUpdateRequest;
import com.aloc.sai.security.LoginUserId;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AppointmentController implements AppointmentControllerDocs {
    private final AppointmentService appointmentService;

    @Override
    @PostMapping("/chat-rooms/{chatRoomId}/appointment")
    public AppointmentResponse confirm(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @RequestBody AppointmentConfirmRequest request
    ) {
        return appointmentService.confirm(userId, chatRoomId, request);
    }

    @Override
    @PatchMapping("/chat-rooms/{chatRoomId}/appointment")
    public AppointmentResponse update(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @RequestBody AppointmentUpdateRequest request
    ) {
        return appointmentService.update(userId, chatRoomId, request);
    }

    @Override
    @GetMapping("/appointments")
    public AppointmentListResponse getAppointments(@LoginUserId Long userId) {
        return appointmentService.getAppointments(userId);
    }
}