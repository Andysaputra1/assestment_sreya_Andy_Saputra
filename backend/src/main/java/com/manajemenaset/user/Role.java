package com.manajemenaset.user;

import java.util.Locale;

public enum Role {
    ADMIN, USER;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}
