package com.ultimatesmp.model;

import java.util.UUID;

public class PlayerAccount {

    private final UUID uuid;
    private volatile String username;
    private volatile double balance;
    private volatile boolean dirty;

    public PlayerAccount(UUID uuid, String username, double balance) {
        this.uuid = uuid;
        this.username = username == null ? "Unknown" : username;
        this.balance = Math.max(0.0, balance);
        this.dirty = false;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        if (username != null && !username.equals(this.username)) {
            this.username = username;
            this.dirty = true;
        }
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = Math.max(0.0, balance);
        this.dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void setDirty(boolean dirty) {
        this.dirty = dirty;
    }
}
