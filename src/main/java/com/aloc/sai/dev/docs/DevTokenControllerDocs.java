package com.aloc.sai.dev.docs;

import com.aloc.sai.common.exception.ErrorResponse;
import com.aloc.sai.dev.DevTokenController.DevTokenRequest;
import com.aloc.sai.dev.DevTokenController.DevTokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Dev", description = "개발용 API (local 프로필 전용)")
public interface DevTokenControllerDocs {
    @Operation(summary = "개발용 접근 토큰 발급 (local 전용)",
            description = "카카오 로그인 없이 kakaoId로 접근 토큰을 발급합니다. 해당 kakaoId의 사용자가 없으면 \"테스트\" 이름으로 가입시킵니다. "
                    + "local 프로필에서만 열리며 리프레시 토큰은 발급하지 않습니다. 인증 없이 호출합니다.")
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "발급 성공"),
            @ApiResponse(responseCode = "400", description = "kakaoId가 없거나 양수가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                            examples = {
                                    @ExampleObject(name = "kakaoId 누락", value = """
                                            {"success": false, "message": "kakaoId는 필수입니다.", "code": 400}"""),
                                    @ExampleObject(name = "kakaoId가 양수가 아님", value = """
                                            {"success": false, "message": "kakaoId는 양수여야 합니다.", "code": 400}""")
                            }))
    })
    DevTokenResponse issueToken(DevTokenRequest request);
}
