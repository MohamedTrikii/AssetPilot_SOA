package com.assetpilot.notification.service;

import java.util.regex.Pattern;

/** Format des destinataires : {@code it-service} ou {@code employee:<id>}. */
public final class Recipients {

    public static final String IT_SERVICE = "it-service";

    private static final String EMPLOYEE_PREFIX = "employee:";
    private static final Pattern VALID = Pattern.compile("it-service|employee:[1-9][0-9]{0,18}");

    private Recipients() {
    }

    public static String employee(long employeeId) {
        return EMPLOYEE_PREFIX + employeeId;
    }

    public static boolean isValid(String recipient) {
        return recipient != null && VALID.matcher(recipient).matches();
    }
}
