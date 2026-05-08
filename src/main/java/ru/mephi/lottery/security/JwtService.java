package ru.mephi.lottery.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import ru.mephi.lottery.domain.Role;
import ru.mephi.lottery.domain.User;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

public class JwtService {

    private static final String ISSUER = "lottery-backend";
    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLE = "role";

    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final Duration ttl;

    public JwtService(String secret, Duration ttl) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("JWT secret must be at least 16 characters");
        }
        this.algorithm = Algorithm.HMAC256(secret);
        this.ttl = ttl;
        this.verifier = JWT.require(algorithm).withIssuer(ISSUER).build();
    }

    public String issue(User user) {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer(ISSUER)
                .withSubject(String.valueOf(user.id()))
                .withClaim(CLAIM_USERNAME, user.username())
                .withClaim(CLAIM_ROLE, user.role().name())
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plus(ttl)))
                .sign(algorithm);
    }

    public Principal verify(String token) throws JWTVerificationException {
        DecodedJWT jwt = verifier.verify(token);
        return new Principal(
                Long.parseLong(jwt.getSubject()),
                jwt.getClaim(CLAIM_USERNAME).asString(),
                Role.valueOf(jwt.getClaim(CLAIM_ROLE).asString())
        );
    }

    public Duration ttl() { return ttl; }

    public record Principal(long userId, String username, Role role) {}
}
