package com.aloc.sai.user.docs;

import com.aloc.sai.common.exception.ErrorResponse;
import com.aloc.sai.user.dto.DepartmentListResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "User")
public interface DepartmentControllerDocs {
    @Operation(summary = "학과 목록 조회",
            description = "초기 설정·회원정보 수정 화면에서 고를 수 있는 학과를 가나다순으로 반환합니다. 목록에 없는 학과의 학생을 위한 '기타'는 맨 뒤에 있습니다. "
                    + "회원정보 수정의 department에는 이 목록의 값을 그대로 보냅니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "401", description = "인증 실패",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(value = UserControllerDocs.UNAUTHORIZED_EXAMPLE)))
    })
    DepartmentListResponse getDepartments();
}
