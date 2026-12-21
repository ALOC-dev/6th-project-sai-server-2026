package com.aloc.sai.chat;

import com.aloc.sai.appointment.AppointmentRepository;
import com.aloc.sai.auth.RefreshTokenRepository;
import com.aloc.sai.chat.dto.ChatInviteRequest;
import com.aloc.sai.chat.dto.ChatInviteResponse;
import com.aloc.sai.chat.dto.CreateChatRoomRequest;
import com.aloc.sai.common.exception.ApiException;
import com.aloc.sai.friend.FriendRequestRepository;
import com.aloc.sai.friend.FriendService;
import com.aloc.sai.friend.FriendshipRepository;
import com.aloc.sai.friend.dto.FriendRequestAction;
import com.aloc.sai.notification.Notification;
import com.aloc.sai.notification.NotificationRepository;
import com.aloc.sai.notification.NotificationType;
import com.aloc.sai.user.User;
import com.aloc.sai.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@ActiveProfiles("test")
class ChatInviteTest {
    @Autowired
    private ChatRoomService chatRoomService;
    @Autowired
    private ChatRoomRepository chatRoomRepository;
    @Autowired
    private ChatInviteRepository chatInviteRepository;
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    @Autowired
    private AppointmentRepository appointmentRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private FriendService friendService;
    @Autowired
    private FriendRequestRepository friendRequestRepository;
    @Autowired
    private FriendshipRepository friendshipRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    private Long idA;
    private Long idB;
    private Long idC;
    private Long idD;

    @BeforeEach
    void setUp() {
        cleanUp();
        idA = userRepository.save(new User(101L, "가영", null, "CHATAAAA")).getUserId();
        idB = userRepository.save(new User(102L, "나연", null, "CHATBBBB")).getUserId();
        idC = userRepository.save(new User(103L, "다현", null, "CHATCCCC")).getUserId();
        idD = userRepository.save(new User(104L, "라희", null, "CHATDDDD")).getUserId();
        befriend(idA, idB);
        befriend(idA, idC);
    }

    @AfterEach
    void cleanUp() {
        appointmentRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatInviteRepository.deleteAll();
        chatRoomRepository.deleteAll();
        friendRequestRepository.deleteAll();
        friendshipRepository.deleteAll();
        notificationRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 일대일_방에서_초대하면_이름_없는_새_PRIVATE_방을_만든다() {
        Long directId = createDirect(idA, idB);

        ChatInviteResponse response = chatRoomService.inviteFriends(idA, directId, new ChatInviteRequest(List.of(idC)));

        assertThat(response.converted()).isTrue();
        assertThat(response.type()).isEqualTo(ChatRoomType.PRIVATE);
        assertThat(response.chatRoomId()).isNotEqualTo(directId);
        assertThat(response.memberCount()).isEqualTo(3);

        ChatRoom privateRoom = chatRoomRepository.findById(response.chatRoomId()).orElseThrow();
        assertThat(privateRoom.getChatRoomName()).isNull();
        assertThat(chatInviteRepository.findMembers(privateRoom.getChatRoomId()))
                .extracting(User::getUserId)
                .containsExactlyInAnyOrder(idA, idB, idC);
        // 기존 1:1 방은 그대로 둔다
        assertThat(chatInviteRepository.countByChatRoom_ChatRoomId(directId)).isEqualTo(2);
    }

    @Test
    void 일대일_방에서_친구가_아닌_사용자를_초대하면_403() {
        Long directId = createDirect(idA, idB);

        assertThatThrownBy(() -> chatRoomService.inviteFriends(idA, directId, new ChatInviteRequest(List.of(idD))))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus().value()).isEqualTo(403));
        assertThat(chatRoomRepository.count()).isEqualTo(1);
    }

    @Test
    void 일대일_방에서_이미_참여_중인_사람만_초대하면_400() {
        Long directId = createDirect(idA, idB);

        assertThatThrownBy(() -> chatRoomService.inviteFriends(idA, directId, new ChatInviteRequest(List.of(idB))))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus().value()).isEqualTo(400));
    }

    @Test
    void 채팅방을_만들면_초대한_친구들에게_초대_알림을_보낸다() {
        Long roomId = chatRoomService.chatRoomcreate(idA,
                        new CreateChatRoomRequest(ChatRoomType.PRIVATE, "약속", null, null, List.of(idB, idC)))
                .room().chatRoomId();

        assertThat(chatInviteNotifications())
                .extracting(n -> n.getReceiver().getUserId(), n -> n.getActor().getUserId(), Notification::getReferenceId)
                .containsExactlyInAnyOrder(tuple(idB, idA, roomId), tuple(idC, idA, roomId));
    }

    @Test
    void 일대일_방을_만들면_상대에게_초대_알림을_보낸다() {
        Long directId = createDirect(idA, idB);

        assertThat(chatInviteNotifications())
                .extracting(n -> n.getReceiver().getUserId(), Notification::getReferenceId)
                .containsExactly(tuple(idB, directId));
    }

    @Test
    void 이미_있는_일대일_방을_돌려주면_알림을_다시_보내지_않는다() {
        createDirect(idA, idB);
        createDirect(idA, idB);

        assertThat(chatInviteNotifications()).hasSize(1);
    }

    @Test
    void 일대일_방에서_초대하면_새로_초대한_친구에게만_새_방으로_알림을_보낸다() {
        Long directId = createDirect(idA, idB);

        Long privateId = chatRoomService.inviteFriends(idA, directId, new ChatInviteRequest(List.of(idC))).chatRoomId();

        assertThat(chatInviteNotifications())
                .extracting(n -> n.getReceiver().getUserId(), Notification::getReferenceId)
                .containsExactlyInAnyOrder(tuple(idB, directId), tuple(idC, privateId));
    }

    @Test
    void 기존_방에_초대하면_새로_들어온_사람에게만_알림을_보낸다() {
        Long roomId = chatRoomService.chatRoomcreate(idA,
                        new CreateChatRoomRequest(ChatRoomType.PRIVATE, "약속", null, null, List.of(idB)))
                .room().chatRoomId();

        chatRoomService.inviteFriends(idA, roomId, new ChatInviteRequest(List.of(idB, idC)));

        assertThat(chatInviteNotifications())
                .extracting(n -> n.getReceiver().getUserId())
                .containsExactlyInAnyOrder(idB, idC);
    }

    @Test
    void 초대가_실패하면_초대_알림을_남기지_않는다() {
        Long directId = createDirect(idA, idB);

        assertThatThrownBy(() -> chatRoomService.inviteFriends(idA, directId, new ChatInviteRequest(List.of(idC, idD))))
                .isInstanceOf(ApiException.class);
        assertThat(chatInviteNotifications()).hasSize(1);
    }

    private List<Notification> chatInviteNotifications() {
        return notificationRepository.findAll().stream()
                .filter(n -> n.getNotificationType() == NotificationType.CHAT_INVITE)
                .toList();
    }

    private Long createDirect(Long me, Long other) {
        return chatRoomService.chatRoomcreate(me,
                        new CreateChatRoomRequest(ChatRoomType.DIRECT, null, null, null, List.of(other)))
                .room().chatRoomId();
    }

    private void befriend(Long sender, Long receiver) {
        Long requestId = friendService.sendRequest(sender, receiver).friendRequestId();
        friendService.respond(receiver, requestId, FriendRequestAction.ACCEPT);
    }
}
