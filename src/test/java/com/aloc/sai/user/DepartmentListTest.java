package com.aloc.sai.user;

import com.aloc.sai.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DepartmentListTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void 학과_목록을_주고_기타는_맨_뒤에_둔다() throws Exception {
        mockMvc.perform(get("/api/v1/departments").header("Authorization", "Bearer " + jwtTokenProvider.createToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departments.length()").value(Departments.NAMES.size()))
                .andExpect(jsonPath("$.departments").value(hasItem("컴퓨터과학부")))
                .andExpect(jsonPath("$.departments[-1]").value("기타"));
    }

    @Test
    void 학과는_가나다순이고_중복이_없으며_저장_가능한_길이다() {
        List<String> names = Departments.NAMES.subList(0, Departments.NAMES.size() - 1);

        assertThat(names).isSorted().doesNotHaveDuplicates().allMatch(name -> name.length() <= 50);
    }

    @Test
    void 인증_없이_요청하면_401을_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/departments")).andExpect(status().isUnauthorized());
    }
}
