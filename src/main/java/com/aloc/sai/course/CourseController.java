package com.aloc.sai.course;

import com.aloc.sai.course.docs.CourseControllerDocs;
import com.aloc.sai.course.dto.BuildingListResponse;
import com.aloc.sai.course.dto.CourseSearchResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CourseController implements CourseControllerDocs {
    private final CourseService courseService;

    @Override
    @GetMapping("/buildings")
    public BuildingListResponse getBuildings(
            @RequestParam(required = false) String keyword
    ) {
        return courseService.getBuildings(keyword);
    }

    @Override
    @GetMapping("/courses")
    public CourseSearchResponse searchCourses(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer academicYear,
            @RequestParam(required = false) Semester semester,
            @RequestParam(required = false) Integer size
    ) {
        return courseService.searchCourses(keyword, academicYear, semester, size);
    }
}
