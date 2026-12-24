package com.educationplatform.security;

import com.educationplatform.entity.User;
import com.educationplatform.entity.UserRole;

import static org.springframework.security.core.authority.AuthorityUtils.createAuthorityList;

public final class AuthenticatedUser extends org.springframework.security.core.userdetails.User {

    private final Long id;
    private final String fullName;
    private final UserRole role;

    public AuthenticatedUser(User user) {
        super(user.getLogin(), user.getPasswordHash(), createAuthorityList("ROLE_" + user.getRole().name()));
        this.id = user.getId();
        this.fullName = user.getFullName();
        this.role = user.getRole();
    }

    public Long id() {
        return id;
    }

    public String fullName() {
        return fullName;
    }

    public UserRole role() {
        return role;
    }
}
