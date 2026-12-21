package com.aloc.sai.notification;

import com.aloc.sai.notification.docs.NotificationControllerDocs;
import com.aloc.sai.notification.dto.NotificationListResponse;
import com.aloc.sai.notification.dto.NotificationReadAllRequest;
import com.aloc.sai.notification.dto.UnreadCountResponse;
import com.aloc.sai.security.LoginUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController implements NotificationControllerDocs {
    private final NotificationQueryService notificationQueryService;
    private final NotificationService notificationService;

    @Override
    @PatchMapping("/read-all")
    public UnreadCountResponse readAll(
            @LoginUserId Long userId,
            @Valid @RequestBody NotificationReadAllRequest request
    ) {
        return notificationService.markAllRead(userId, request.lastNotificationId());
    }

    @Override
    @GetMapping
    public NotificationListResponse getNotifications(
            @LoginUserId Long userId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        return notificationQueryService.getNotifications(userId, cursor, size, unreadOnly);
    }

    @Override
    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(@LoginUserId Long userId) {
        return notificationQueryService.getUnreadCount(userId);
    }
}
