package com.user.integrator.controller;

import com.user.integrator.dto.FetchUsersResponse;
import com.user.integrator.exception.NotFoundException;
import com.user.integrator.service.UserFetchService;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/fetch")
@RequiredArgsConstructor
public class UserFetchController {

    private final UserFetchService userFetchService;

    @GetMapping(value = "/users/{systemName}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> syncUsers(@PathVariable String systemName) {
        try {
            FetchUsersResponse response = userFetchService.fetchUsers(systemName);
            return ResponseEntity.ok(response);
        } catch (NotFoundException e) {
            return error(HttpStatus.NOT_FOUND, e.getMessage());
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
        }
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message);
        return ResponseEntity.status(status).body(body);
    }
}

