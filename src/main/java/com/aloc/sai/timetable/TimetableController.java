package com.aloc.sai.timetable;

import com.aloc.sai.course.Semester;
import com.aloc.sai.security.LoginUserId;
import com.aloc.sai.timetable.docs.TimetableControllerDocs;
import com.aloc.sai.timetable.dto.TimetableItemBulkCreateRequest;
import com.aloc.sai.timetable.dto.TimetableItemCreateRequest;
import com.aloc.sai.timetable.dto.TimetableItemCreateResponse;
import com.aloc.sai.timetable.dto.TimetableItemUpdateRequest;
import com.aloc.sai.timetable.dto.TimetableItemUpdateResponse;
import com.aloc.sai.timetable.dto.TimetableRecognitionResponse;
import com.aloc.sai.timetable.dto.TimetableResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/timetables")
@RequiredArgsConstructor
public class TimetableController implements TimetableControllerDocs {
    private final TimetableService timetableService;
    private final TimetableRecognitionService timetableRecognitionService;

    @Override
    @GetMapping("/me")
    public TimetableResponse getMyTimetable(
            @LoginUserId Long userId,
            @RequestParam(required = false) Integer academicYear,
            @RequestParam(required = false) Semester semester,
            @RequestParam(defaultValue = "false") boolean today
    ) {
        return timetableService.getMyTimetable(userId, academicYear, semester, today);
    }

    @Override
    @PostMapping(value = "/recognition", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TimetableRecognitionResponse recognize(
            @LoginUserId Long userId,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestParam(required = false) Integer academicYear,
            @RequestParam(required = false) Semester semester
    ) {
        return timetableRecognitionService.recognize(image, academicYear, semester);
    }

    @Override
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public TimetableItemCreateResponse addItem(
            @LoginUserId Long userId,
            @RequestBody TimetableItemCreateRequest request
    ) {
        return timetableService.addItem(userId, request);
    }

    @Override
    @PostMapping("/items/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public TimetableItemCreateResponse addItems(
            @LoginUserId Long userId,
            @RequestBody TimetableItemBulkCreateRequest request
    ) {
        return timetableService.addItems(userId, request);
    }

    @Override
    @PatchMapping("/items/{timetableItemId}")
    public TimetableItemUpdateResponse updateItem(
            @LoginUserId Long userId,
            @PathVariable Long timetableItemId,
            @RequestBody TimetableItemUpdateRequest request
    ) {
        return timetableService.updateItem(userId, timetableItemId, request);
    }

    @Override
    @DeleteMapping("/items/{timetableItemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@LoginUserId Long userId, @PathVariable Long timetableItemId) {
        timetableService.deleteItem(userId, timetableItemId);
    }
}
