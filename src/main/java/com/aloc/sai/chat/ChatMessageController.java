package com.aloc.sai.chat;

import com.aloc.sai.chat.docs.ChatMessageControllerDocs;
import com.aloc.sai.chat.dto.ChatErrorResponse;
import com.aloc.sai.chat.dto.ChatMessageRequest;
import com.aloc.sai.common.exception.ApiException;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatMessageController implements ChatMessageControllerDocs {
    private static final String ERROR_DESTINATION = "/queue/errors";
    private static final String UNEXPECTED_ERROR_MESSAGE = "서버 오류가 발생했습니다.";

    private final ChatMessageService chatMessageService;

    @Override
    @MessageMapping("/chat-rooms/{chatRoomId}/messages")
    public void sendMessage(
            @DestinationVariable Long chatRoomId,
            @Payload ChatMessageRequest request,
            Principal principal
    ) {
        Long userId = Long.valueOf(principal.getName());
        chatMessageService.send(userId, chatRoomId, request);
    }

    // 서비스에서 던진 ApiException -> 보낸 사람의 /user/queue/errors로 전달
    @MessageExceptionHandler(ApiException.class)
    @SendToUser(destinations = ERROR_DESTINATION, broadcast = false)
    public ChatErrorResponse handleApiException(
            ApiException e,
            @DestinationVariable Long chatRoomId
    ) {
        return ChatErrorResponse.of(e.getStatus().value(), e.getMessage(), chatRoomId);
    }

    // 예상하지 못한 예외 -> 로그 남기고 500으로 전달
    @MessageExceptionHandler(Exception.class)
    @SendToUser(destinations = ERROR_DESTINATION, broadcast = false)
    public ChatErrorResponse handleUnexpected(
            Exception e,
            @DestinationVariable Long chatRoomId
    ) {
        log.error("채팅 메시지 처리 실패 - chatRoomId: {}", chatRoomId, e);
        return ChatErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(), UNEXPECTED_ERROR_MESSAGE, chatRoomId);
    }
}