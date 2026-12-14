package dev.novera.trainer.security.order;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * Упражнение 04 «AuthorizationManager».
 * check пускает ADMIN или владельца заказа и запрещает чужой заказ.
 * Реализуйте {@code check}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl security test -Dtest=SecurityApiTest}.
 *
 * ABAC: the caller may read an order when they are ADMIN or the order owner.
 * Identity comes from the JWT {@code uid} claim, not from a role alone.
 */
@Component
public class OrderAuthorizationManager implements AuthorizationManager<MethodInvocation> {
    private final OrderCatalog catalog;

    public OrderAuthorizationManager(OrderCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public AuthorizationDecision check(Supplier<Authentication> authentication, MethodInvocation invocation) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Authentication auth = authentication.get();
        if (auth == null || !auth.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        if (hasRole(auth, "ROLE_ADMIN")) {
            return new AuthorizationDecision(true);
        }
        Long orderId = orderId(invocation.getArguments());
        Long uid = uid(auth);
        if (orderId == null || uid == null) {
            return new AuthorizationDecision(false);
        }
        boolean allowed = catalog.ownerOf(orderId).map(uid::equals).orElse(false);
        return new AuthorizationDecision(allowed);
    }

    private static boolean hasRole(Authentication auth, String role) {
        for (GrantedAuthority authority : auth.getAuthorities()) {
            if (role.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private static Long orderId(Object[] arguments) {
        if (arguments == null) {
            return null;
        }
        for (Object argument : arguments) {
            if (argument instanceof Long value) {
                return value;
            }
            if (argument instanceof Integer value) {
                return value.longValue();
            }
        }
        return null;
    }

    private static Long uid(Authentication auth) {
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return numberClaim(jwtAuth.getToken());
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            return numberClaim(jwt);
        }
        return null;
    }

    private static Long numberClaim(Jwt jwt) {
        Object claim = jwt.getClaim("uid");
        if (claim instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}
