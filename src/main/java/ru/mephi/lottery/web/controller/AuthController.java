package ru.mephi.lottery.web.controller;

import io.javalin.http.Context;
import ru.mephi.lottery.exception.ApiException;
import ru.mephi.lottery.service.AuthService;
import ru.mephi.lottery.web.dto.Dtos.AuthRequest;
import ru.mephi.lottery.web.dto.Dtos.AuthResponse;

public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    public void register(Context ctx) {
        AuthRequest body = readBody(ctx);
        var result = auth.register(body.username(), body.password());
        ctx.status(201).json(AuthResponse.of(result.token(), result.user()));
    }

    public void login(Context ctx) {
        AuthRequest body = readBody(ctx);
        var result = auth.login(body.username(), body.password());
        ctx.status(200).json(AuthResponse.of(result.token(), result.user()));
    }

    private AuthRequest readBody(Context ctx) {
        try {
            return ctx.bodyAsClass(AuthRequest.class);
        } catch (Exception e) {
            throw new ApiException(400, "invalid request body");
        }
    }
}
