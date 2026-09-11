package net.rarsmp.rarutils.rewards;

public final class PlayerDailyRewardData {

    private int streak;
    private String lastClaimDate = "";

    public PlayerDailyRewardData(int streak, String lastClaimDate) {
        this.streak = Math.max(0, streak);
        this.lastClaimDate = lastClaimDate == null ? "" : lastClaimDate;
    }

    public int streak() {
        return streak;
    }

    public void streak(int streak) {
        this.streak = Math.max(0, streak);
    }

    public String lastClaimDate() {
        return lastClaimDate;
    }

    public void lastClaimDate(String lastClaimDate) {
        this.lastClaimDate = lastClaimDate == null ? "" : lastClaimDate;
    }
}
