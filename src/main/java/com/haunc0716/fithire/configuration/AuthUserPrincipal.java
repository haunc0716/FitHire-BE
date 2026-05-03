package com.haunc0716.fithire.configuration;

import com.haunc0716.fithire.enums.Role;

public record AuthUserPrincipal(
        Long userId,
        String email,
        Role role
) {
}
