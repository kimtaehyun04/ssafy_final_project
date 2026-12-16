package com.ssafy.bangboda.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.bangboda.dto.VisitCreateRequest;
import com.ssafy.bangboda.dto.VisitResponse;
import com.ssafy.bangboda.dto.VisitUpdateResponse;

import tools.jackson.databind.JsonNode;
import com.ssafy.bangboda.service.VisitService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/visits")
@RequiredArgsConstructor
public class VisitController {

    private final VisitService visitService;

    @PostMapping
    public ResponseEntity<VisitResponse> create(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody VisitCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(visitService.create(memberId, request));
    }

    @GetMapping("/{visitId}")
    public VisitResponse get(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId
    ) {
        return visitService.get(memberId, visitId);
    }

    @PutMapping("/{visitId}")
    public VisitUpdateResponse update(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId,
            @RequestBody JsonNode request
    ) {
        return visitService.update(memberId, visitId, request);
    }

    @DeleteMapping("/{visitId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId
    ) {
        visitService.delete(memberId, visitId);
        return ResponseEntity.noContent().build();
    }
}