package com.erp.common.config;

public final class RabbitMqConstants {

    public static final String EXCHANGE = "erp.events";

    public static final String COURSE_ROUTING_KEY = "course.event";
    public static final String TENANT_ROUTING_KEY = "tenant.event";
    public static final String STUDENT_ROUTING_KEY = "student.event";
    public static final String AUDIT_ROUTING_KEY = "audit.event";

    public static final String STUDENT_COURSE_QUEUE = "student.course.events";
    public static final String STUDENT_TENANT_QUEUE = "student.tenant.events";
    public static final String COURSE_TENANT_QUEUE = "course.tenant.events";
    public static final String AUTH_AUDIT_QUEUE = "auth.audit.events";
    public static final String STUDENT_AUDIT_QUEUE = "student.audit.events";

    private RabbitMqConstants() {
    }
}
