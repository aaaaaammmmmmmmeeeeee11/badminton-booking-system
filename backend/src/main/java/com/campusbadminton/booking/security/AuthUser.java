package com.campusbadminton.booking.security;

import com.campusbadminton.booking.model.enums.UserRole;

public record AuthUser(Long id, String username, String realName, UserRole role) {
}
