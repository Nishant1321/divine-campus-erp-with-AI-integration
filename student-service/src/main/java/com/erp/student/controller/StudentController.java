package com.erp.student.controller;

import com.erp.student.dto.StudentRequest;
import com.erp.student.dto.StudentResponse;
import com.erp.student.dto.StudentStatsResponse;
import com.erp.student.service.StudentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService studentService;

    @GetMapping
    public ResponseEntity<List<StudentResponse>> list(@RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(studentService.findAll(tenantId));
    }

    @GetMapping("/stats")
    public ResponseEntity<StudentStatsResponse> stats() {
        return ResponseEntity.ok(studentService.stats());
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentResponse> get(
            @PathVariable Long id,
            @RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(studentService.findById(id, tenantId));
    }

    @PostMapping
    public ResponseEntity<StudentResponse> create(@Valid @RequestBody StudentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<StudentResponse> update(@PathVariable Long id, @Valid @RequestBody StudentRequest request) {
        return ResponseEntity.ok(studentService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestParam(required = false) String tenantId) {
        studentService.delete(id, tenantId);
        return ResponseEntity.ok().build();
    }
}
