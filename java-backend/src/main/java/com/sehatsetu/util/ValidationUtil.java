package com.sehatsetu.util;

import com.sehatsetu.exception.BadRequestException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shared IST date/time formatting and request parameter validation helpers.
 */
public final class ValidationUtil {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    public static final DateTimeFormatter TIME_24 = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter TIME_12 = DateTimeFormatter.ofPattern("hh:mm a", Locale.US);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private ValidationUtil() {
    }

    public static String formatDateIST(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return "-";
        }
        try {
            String datePart = dateStr.split(" ")[0];
            String[] p = datePart.split("-");
            if (p.length == 3) {
                return p[2] + "/" + p[1] + "/" + p[0];
            }
            return dateStr;
        } catch (Exception e) {
            return dateStr;
        }
    }

    public static String formatTime12h(String time24) {
        if (time24 == null || time24.isBlank()) {
            return "-";
        }
        try {
            return LocalTime.parse(time24).format(TIME_12);
        } catch (Exception e) {
            return time24;
        }
    }

    public static LocalDate parseDate(String dateStr, String errorMessage) {
        if (dateStr == null || dateStr.isBlank()) {
            throw new BadRequestException(errorMessage);
        }
        try {
            return LocalDate.parse(dateStr.trim());
        } catch (Exception e) {
            throw new BadRequestException(errorMessage);
        }
    }

    public static LocalTime parseTime(String timeStr, String errorMessage) {
        if (timeStr == null || timeStr.isBlank()) {
            throw new BadRequestException(errorMessage);
        }
        try {
            return LocalTime.parse(timeStr.trim());
        } catch (Exception e) {
            throw new BadRequestException(errorMessage);
        }
    }

    public static Long extractLong(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) {
            return null;
        }
        Object val = map.get(key);
        if (val instanceof Number num) {
            return num.longValue();
        }
        try {
            return Long.parseLong(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid numeric value for '" + key + "'.");
        }
    }

    public static Integer extractInt(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) {
            return null;
        }
        Object val = map.get(key);
        if (val instanceof Number num) {
            return num.intValue();
        }
        try {
            return Integer.parseInt(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid integer value for '" + key + "'.");
        }
    }

    public static Double extractDouble(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) {
            return null;
        }
        Object val = map.get(key);
        if (val instanceof Number num) {
            return num.doubleValue();
        }
        try {
            return Double.parseDouble(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid decimal value for '" + key + "'.");
        }
    }

    public static void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new BadRequestException("Please provide a valid email address.");
        }
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new BadRequestException("Password must be at least 6 characters long.");
        }
    }
}
