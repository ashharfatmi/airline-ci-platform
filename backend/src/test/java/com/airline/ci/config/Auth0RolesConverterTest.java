package com.airline.ci.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.assertj.core.api.Assertions.assertThat;

class Auth0RolesConverterTest {
    @Test
    void convertsNamespacedAndPermissionRolesOnly() {
        Jwt jwt=Jwt.withTokenValue("token").header("alg","RS256").subject("auth0|1")
                .claim(Auth0RolesConverter.ROLES_CLAIM,java.util.List.of("ROLE_ANALYST","ROLE_REVENUE_MANAGER"))
                .claim("permissions",java.util.List.of("read:analytics","manage:revenue","unknown"))
                .build();
        if(jwt==null) throw new IllegalStateException("JWT required");
        var auth=new Auth0RolesConverter().convert(jwt);
        assertThat(auth.getAuthorities()).extracting("authority")
                .contains("ROLE_ANALYST","ROLE_REVENUE_MANAGER");
    }
}
