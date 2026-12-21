package com.aloc.sai.notification;

import com.aloc.sai.notification.docs.PokeControllerDocs;
import com.aloc.sai.notification.dto.PokeRequest;
import com.aloc.sai.notification.dto.PokeResponse;
import com.aloc.sai.security.LoginUserId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pokes")
@RequiredArgsConstructor
public class PokeController implements PokeControllerDocs {
    private final PokeService pokeService;

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PokeResponse poke(
            @LoginUserId Long userId,
            @Valid @RequestBody PokeRequest request
    ) {
        return pokeService.poke(userId, request.targetFriendId());
    }
}
