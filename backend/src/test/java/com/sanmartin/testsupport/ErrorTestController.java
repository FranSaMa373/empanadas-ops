package com.sanmartin.testsupport;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Test-only endpoints that throw on purpose. Lives outside the application's
 * base package so component scanning never picks it up; tests @Import it.
 */
@RestController
@RequestMapping("/api/test-errors")
public class ErrorTestController {

    public record Body(@NotBlank String name) { }

    @GetMapping("/status")
    public void status() {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Conflicto de prueba");
    }

    @PostMapping("/validated")
    public void validated(@Valid @RequestBody Body body) { }

    @GetMapping("/boom")
    public void boom() {
        throw new IllegalStateException("internal detail that must not leak");
    }
}
