package com.aloc.sai.timetable.dto;

import com.aloc.sai.course.Weekday;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalTime;

// 보낸 필드만 수정한다. room을 빈 문자열로 보내면 지운다.
// buildingId의 null은 "안 보냄"과 구분되지 않으므로 건물을 지울 때는 clearBuilding을 true로 보낸다.
public record TimetableItemUpdateRequest(
        String courseName,
        Weekday dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        Long buildingId,
        Boolean clearBuilding,
        String room
) {
    // 요청 필드가 아니라 검사용 메서드라 스웨거 스키마에 empty로 나오지 않게 한다.
    @JsonIgnore
    public boolean isEmpty() {
        return courseName == null && dayOfWeek == null && startTime == null && endTime == null
                && buildingId == null && !clearsBuilding() && room == null;
    }

    public boolean clearsBuilding() {
        return Boolean.TRUE.equals(clearBuilding);
    }
}
