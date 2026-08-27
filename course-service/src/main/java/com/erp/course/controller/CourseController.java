package com.erp.course.controller;

import com.erp.course.dto.CourseRequest;
import com.erp.course.dto.CourseResponse;
import com.erp.course.dto.CourseStatsResponse;
import com.erp.course.service.CourseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @GetMapping
    public ResponseEntity<List<CourseResponse>> list(@RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(courseService.findAll(tenantId));
    }

    @GetMapping("/stats")
    public ResponseEntity<CourseStatsResponse> stats() {
        return ResponseEntity.ok(courseService.stats());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CourseResponse> get(
            @PathVariable Long id,
            @RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(courseService.findById(id, tenantId));
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CourseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(courseService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CourseResponse> update(@PathVariable Long id, @Valid @RequestBody CourseRequest request) {
        return ResponseEntity.ok(courseService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestParam(required = false) String tenantId) {
        courseService.delete(id, tenantId);
        return ResponseEntity.ok().build();
    }
}
