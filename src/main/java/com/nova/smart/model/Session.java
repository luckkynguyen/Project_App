package com.nova.smart.model;

/** Authenticated identity; services recheck account status and role on every request. */
public final class Session {
    private final long userId;
    private final String username;
    private final String fullName;
    private final String role;
    private volatile boolean active = true;

    public Session(long userId, String username, String fullName, String role) {
        this.userId = userId;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
    }

    public long userId() {
        return userId;
    }

    public String username() {
        return username;
    }

    public String fullName() {
        return fullName;
    }

    public String role() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public void end() {
        active = false;
    }
}
