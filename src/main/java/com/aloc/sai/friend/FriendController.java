package com.aloc.sai.friend;

import com.aloc.sai.course.Semester;
import com.aloc.sai.friend.docs.FriendControllerDocs;
import com.aloc.sai.friend.dto.FriendInviteResponse;
import com.aloc.sai.friend.dto.FriendListResponse;
import com.aloc.sai.friend.dto.FriendRequestCreateRequest;
import com.aloc.sai.friend.dto.FriendRequestCreateResponse;
import com.aloc.sai.friend.dto.FriendRequestListResponse;
import com.aloc.sai.friend.dto.FriendRequestRespondRequest;
import com.aloc.sai.friend.dto.FriendRequestRespondResponse;
import com.aloc.sai.friend.dto.FriendSearchResponse;
import com.aloc.sai.security.LoginUserId;
import com.aloc.sai.timetable.dto.TimetableResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FriendController implements FriendControllerDocs {
    private final FriendService friendService;

    @Override
    @GetMapping("/users/search")
    public FriendSearchResponse searchByNickname(
            @LoginUserId Long userId,
            @RequestParam(required = false) String nickname
    ) {
        return friendService.searchByNickname(userId, nickname);
    }

    @Override
    @GetMapping("/friend-invites/{friendCode}")
    public FriendSearchResponse findByInviteCode(
            @LoginUserId Long userId,
            @PathVariable String friendCode
    ) {
        return friendService.findByInviteCode(userId, friendCode);
    }

    @Override
    @GetMapping("/friend-invites/me")
    public FriendInviteResponse getMyInvite(@LoginUserId Long userId) {
        return friendService.getMyInvite(userId);
    }

    @Override
    @PostMapping("/friend-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public FriendRequestCreateResponse sendRequest(
            @LoginUserId Long userId,
            @Valid @RequestBody FriendRequestCreateRequest request
    ) {
        return friendService.sendRequest(userId, request.receiverId());
    }

    @Override
    @GetMapping("/friend-requests")
    public FriendRequestListResponse getRequests(@LoginUserId Long userId) {
        return friendService.getRequests(userId);
    }

    @Override
    @PatchMapping("/friend-requests/{friendRequestId}")
    public FriendRequestRespondResponse respond(
            @LoginUserId Long userId,
            @PathVariable Long friendRequestId,
            @Valid @RequestBody FriendRequestRespondRequest request
    ) {
        return friendService.respond(userId, friendRequestId, request.action());
    }

    @Override
    @GetMapping("/friends")
    public FriendListResponse getFriends(
            @LoginUserId Long userId,
            @RequestParam(defaultValue = "false") boolean available
    ) {
        return friendService.getFriends(userId, available);
    }

    @Override
    @GetMapping("/friends/{friendId}/timetable")
    public TimetableResponse getFriendTimetable(
            @LoginUserId Long userId,
            @PathVariable Long friendId,
            @RequestParam(required = false) Integer academicYear,
            @RequestParam(required = false) Semester semester
    ) {
        return friendService.getFriendTimetable(userId, friendId, academicYear, semester);
    }

    @Override
    @DeleteMapping("/friends/{friendId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFriend(
            @LoginUserId Long userId,
            @PathVariable Long friendId
    ) {
        friendService.deleteFriend(userId, friendId);
    }
}
