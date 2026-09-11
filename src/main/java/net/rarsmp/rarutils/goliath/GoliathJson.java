package net.rarsmp.rarutils.goliath;

public final class GoliathJson {

    private GoliathJson() {
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    static String string(String key, String value) {
        return "\"" + escape(key) + "\":\"" + escape(value) + "\"";
    }

    static String number(String key, long value) {
        return "\"" + escape(key) + "\":" + value;
    }

    static String bool(String key, boolean value) {
        return "\"" + escape(key) + "\":" + value;
    }

    static String number(String key, double value) {
        return "\"" + escape(key) + "\":" + value;
    }
}
