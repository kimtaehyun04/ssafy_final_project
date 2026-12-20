package com.ssafy.bangboda.dto;

import java.util.List;

// 쪽 나눔 응답 { totalCount, page, size, items }. <T> = 안에 담는 종류는 쓸 때 정함
public record PageResponse<T>(long totalCount, int page, int size, List<T> items) {
}
