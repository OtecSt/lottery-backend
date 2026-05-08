package ru.mephi.lottery.security;

import io.javalin.http.Context;
import io.javalin.http.Handler;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.exception.ApiException;

import java.util.Set;

/**
 * before-handlers и проверки роли. Вешаются вручную в роутере.
 */
public class AuthMiddleware {

    public static final String CTX_PRINCIPAL = "principal";

    private final JwtService jwt;

    public AuthMiddleware(JwtService jwt) {
        this.jwt = jwt;
    }

    /**
     * Кладёт Principal в ctx, если есть валидный токен. Иначе оставляет ctx без principal.
     * Здесь не падаем — конкретные эндпоинты сами решают, нужен ли auth.
     */
    public Handler optional() {
        return ctx -> {
            String header = ctx.header("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring("Bearer ".length()).trim();
                try {
                    JwtService.Principal p = jwt.verify(token);
                    ctx.attribute(CTX_PRINCIPAL, p);
                } catch (Exception ignored) {
                    // оставляем без principal — либо отдадим 401 ниже на required-эндпоинтах, либо это публичный
                }
            }
        };
    }

    /** Требует валидный токен. Используется как before-handler на пути. */
    public Handler required() {
        return ctx -> {
            JwtService.Principal p = ctx.attribute(CTX_PRINCIPAL);
            if (p == null) {
                throw new ApiException(401, "authentication required");
            }
        };
    }

    public static JwtService.Principal principal(Context ctx) {
        JwtService.Principal p = ctx.attribute(CTX_PRINCIPAL);
        if (p == null) throw new ApiException(401, "authentication required");
        return p;
    }

    /** Императивная проверка роли в начале хендлера. */
    public static JwtService.Principal requireRole(Context ctx, Role... allowed) {
        JwtService.Principal p = principal(ctx);
        Set<Role> allowedSet = Set.of(allowed);
        if (!allowedSet.contains(p.role())) {
            throw new ApiException(403, "forbidden: role " + p.role() + " not allowed");
        }
        return p;
    }
}
