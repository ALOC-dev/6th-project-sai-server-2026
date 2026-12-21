package com.aloc.sai.notification;

import com.aloc.sai.notification.docs.UserDeviceControllerDocs;
import com.aloc.sai.notification.dto.DeviceRegisterRequest;
import com.aloc.sai.notification.dto.DeviceRegisterResult;
import com.aloc.sai.notification.dto.DeviceResponse;
import com.aloc.sai.security.LoginUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/devices")
@RequiredArgsConstructor
public class UserDeviceController implements UserDeviceControllerDocs {
    private final UserDeviceService userDeviceService;

    @Override
    @PostMapping
    public ResponseEntity<DeviceResponse> register(
            @LoginUserId Long userId,
            @Valid @RequestBody DeviceRegisterRequest request
    ) {
        DeviceRegisterResult result = userDeviceService.register(userId, request.pushToken(), request.platform());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.device());
    }
}
