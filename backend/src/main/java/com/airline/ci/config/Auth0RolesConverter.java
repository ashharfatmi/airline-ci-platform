package com.airline.ci.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.*;

public class Auth0RolesConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    public static final String ROLES_CLAIM = "https://airline-ci.example.com/roles";
    private final String rolesClaim;

    public Auth0RolesConverter() {
        this(ROLES_CLAIM);
    }

    public Auth0RolesConverter(String rolesClaim) {
        this.rolesClaim = rolesClaim;
    }

    @Override
    public AbstractAuthenticationToken convert(@NonNull Jwt jwt) {
        Set<String> granted = new LinkedHashSet<>();
        Object claim = jwt.getClaim(rolesClaim);
        if (claim instanceof Collection<?> values) values.forEach(v -> addRole(granted, String.valueOf(v)));
        else if (claim instanceof String value) Arrays.stream(value.split("[ ,]")).forEach(v -> addRole(granted, v));
        Object permissions = jwt.getClaim("permissions");
        if (permissions instanceof Collection<?> values) values.forEach(v -> addPermission(granted, String.valueOf(v)));
        Object roles = jwt.getClaim("roles");
        if (roles instanceof Collection<?> values) values.forEach(v -> addRole(granted, String.valueOf(v)));
        else if (roles instanceof String value) Arrays.stream(value.split("[ ,]")).forEach(v -> addRole(granted, v));

        List<GrantedAuthority> authorities = granted.stream()
                .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                .toList();
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }
    private void addRole(Set<String> out, String role) {
        if (role == null || role.isBlank()) return;
        String normalized = role.trim();
        if (!normalized.startsWith("ROLE_")) normalized = "ROLE_" + normalized;
        if (normalized.equals("ROLE_ANALYST") || normalized.equals("ROLE_REVENUE_MANAGER")) out.add(normalized);
    }
    private void addPermission(Set<String> out, String permission) {
        if ("read:analytics".equals(permission)) out.add("ROLE_ANALYST");
        if ("manage:revenue".equals(permission)) out.add("ROLE_REVENUE_MANAGER");
    }
}
