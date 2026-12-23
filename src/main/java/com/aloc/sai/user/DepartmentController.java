package com.aloc.sai.user;

import com.aloc.sai.user.docs.DepartmentControllerDocs;
import com.aloc.sai.user.dto.DepartmentListResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
public class DepartmentController implements DepartmentControllerDocs {
    private final UserService userService;

    @Override
    @GetMapping
    public DepartmentListResponse getDepartments() {
        return userService.getDepartments();
    }
}
