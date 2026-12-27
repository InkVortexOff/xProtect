package ru.xProtect.xxx;

public class LogEntry {
    private final String playerName;
    private final String time;
    private final String ip;
    private final boolean success;
    private final int attempts;

    public LogEntry(String playerName, String time, String ip, boolean success, int attempts) {
        this.playerName = playerName;
        this.time = time;
        this.ip = ip;
        this.success = success;
        this.attempts = attempts;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getTime() {
        return time;
    }

    public String getIp() {
        return ip;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getAttempts() {
        return attempts;
    }
}
