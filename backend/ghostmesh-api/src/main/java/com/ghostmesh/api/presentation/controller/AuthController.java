package com.ghostmesh.api.presentation.controller;

import com.ghostmesh.api.application.dto.ApiDtos.AuthResponse;
import com.ghostmesh.api.application.dto.ApiDtos.LoginRequest;
import com.ghostmesh.api.application.dto.ApiDtos.RegisterRequest;
import com.ghostmesh.api.application.service.AuthService;
import com.ghostmesh.api.infrastructure.web.CorrelationIdWebFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Mono<AuthResponse> login(@Valid @RequestBody LoginRequest request, ServerWebExchange exchange) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return authService.login(request, cid);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<AuthResponse> register(@Valid @RequestBody RegisterRequest request, ServerWebExchange exchange) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return authService.register(request, cid);
    }
}
