package com.aloc.sai.chat;

import com.aloc.sai.chat.docs.ChatRoomcontrollerDocs;
import com.aloc.sai.chat.dto.*;
import com.aloc.sai.security.LoginUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chat-rooms")
@RequiredArgsConstructor
public class ChatRoomcontroller implements ChatRoomcontrollerDocs {
    private final ChatRoomService chatRoomService;
    private final ChatMessageService chatMessageService;

    @Override
    @PostMapping
    public ResponseEntity<ChatRoomResponse> createChatRoom(
            @LoginUserId Long userId,
            @Valid @RequestBody CreateChatRoomRequest request
    ) {
        CreateChatRoomResult result = chatRoomService.chatRoomcreate(userId, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.room());
    }

    @Override
    @GetMapping
    public ChatRoomListResponse getChatRooms(
            @LoginUserId Long userId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) ChatRoomType type
    ) {
        return chatRoomService.getChatRoom(userId, status, type);
    }

    @Override
    @GetMapping("/{chatRoomId}")
    public ChatRoomDetailResponse getChatRoomDetail(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId
    ) {
        return chatRoomService.getChatRoomDetail(userId, chatRoomId);
    }

    @Override
    @PatchMapping("/{chatRoomId}")
    public ChatUpdateResponse updateChatRoom(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @Valid @RequestBody ChatUpdateRequest request
    ) {
        return chatRoomService.updateChatRoom(userId, chatRoomId, request);
    }

    @Override
    @DeleteMapping("/{chatRoomId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveChatRoom(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId
    ) {
        chatRoomService.leaveChatRoom(userId, chatRoomId);
    }

    @Override
    @PostMapping("/{chatRoomId}/invitations")
    public ResponseEntity<ChatInviteResponse> inviteFriends(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @Valid @RequestBody ChatInviteRequest request
    ) {
        ChatInviteResponse response = chatRoomService.inviteFriends(userId, chatRoomId, request);
        HttpStatus status = response.converted() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(response);
    }

    @Override
    @PatchMapping("/{chatRoomId}/read")
    public ChatReadResponse markAsRead(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @Valid @RequestBody ChatReadRequest request
    ) {
        return chatRoomService.markAsRead(userId, chatRoomId, request);
    }

    @Override
    @GetMapping("/{chatRoomId}/messages")
    public ChatMessageListResponse getMessages(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) Integer size
    ) {
        return chatMessageService.getMessages(userId, chatRoomId, cursor, size);
    }

    @Override
    @PostMapping("/{chatRoomId}/members/me")
    public ChatRoomDetailResponse joinRecruitingRoom(
            @LoginUserId Long userId,
            @PathVariable Long chatRoomId
    ) {
        return chatRoomService.joinRecruitingRoom(userId, chatRoomId);
    }
}
