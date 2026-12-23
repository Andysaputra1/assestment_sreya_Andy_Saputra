package com.manajemenaset.user;

public record User(long id, String username, String passwordHash, Role role) {
}
