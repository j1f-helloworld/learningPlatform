package com.tianji.learning.Utils;

public class TableNameContext {
    public static final ThreadLocal<String> tl = new ThreadLocal<>();
    public static void set(String tableName) {
        tl.set(tableName);
    }
    public static String get() {
        return tl.get();
    }
    public static void clear() {
        tl.remove();
    }
}
