package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.VisitCreateRequest;
import com.ssafy.bangboda.dto.VisitResponse;
import com.ssafy.bangboda.dto.VisitUpdateResponse;

import tools.jackson.databind.JsonNode;

public interface VisitService {

    VisitResponse create(Long memberId, VisitCreateRequest request);

    VisitResponse get(Long memberId, Long visitId);

    VisitUpdateResponse update(Long memberId, Long visitId, JsonNode request);

    void delete(Long memberId, Long visitId);
}