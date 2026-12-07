package com.ultimatesmp.model;

import java.util.UUID;

public class BountyEntry {

    private final UUID targetUuid;
    private volatile String targetName;
    private volatile double amount;
    private volatile String lastSetterName;
    private volatile long updatedAt;

    public BountyEntry(UUID targetUuid, String targetName, double amount, String lastSetterName, long updatedAt) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.amount = Math.max(0.0, amount);
        this.lastSetterName = lastSetterName;
        this.updatedAt = updatedAt;
    }

    public UUID getTargetUuid() {
        return targetUuid;
    }

    public String getTargetName() {
        return targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public double getAmount() {
        return amount;
    }

    public void addAmount(double delta, String setterName) {
        this.amount += Math.max(0.0, delta);
        this.lastSetterName = setterName;
        this.updatedAt = System.currentTimeMillis();
    }

    public String getLastSetterName() {
        return lastSetterName;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }
}
