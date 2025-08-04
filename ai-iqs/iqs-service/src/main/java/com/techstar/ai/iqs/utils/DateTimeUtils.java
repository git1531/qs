package com.techstar.ai.iqs.utils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DateTimeUtils {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 将 LocalDateTime 转换成格式化字符串，格式为 yyyy-MM-dd HH:mm:ss
     * @param localDateTime 要格式化的 LocalDateTime 对象
     * @return 格式化后的时间字符串
     */
    public static String formatLocalDateTime(LocalDateTime localDateTime) {
        if (localDateTime == null) {
            return null;
        }
        return localDateTime.format(FORMATTER);
    }
}

