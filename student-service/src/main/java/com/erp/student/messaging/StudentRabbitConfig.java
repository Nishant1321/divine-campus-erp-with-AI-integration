package com.erp.student.messaging;

import com.erp.common.config.RabbitMqConstants;
import com.erp.common.event.AuditEvent;
import com.erp.common.event.CourseEvent;
import com.erp.common.event.RealtimeUpdate;
import com.erp.common.event.TenantEvent;
import com.erp.student.service.StudentService;
import com.erp.student.websocket.TenantRealtimePublisher;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.util.Map;

@Configuration
public class StudentRabbitConfig {

    @Bean
    public Queue studentCourseQueue() {
        return new Queue(RabbitMqConstants.STUDENT_COURSE_QUEUE, true);
    }

    @Bean
    public Queue studentTenantQueue() {
        return new Queue(RabbitMqConstants.STUDENT_TENANT_QUEUE, true);
    }

    @Bean
    public Queue studentAuditQueue() {
        return new Queue(RabbitMqConstants.STUDENT_AUDIT_QUEUE, true);
    }

    @Bean
    public Binding studentCourseBinding(Queue studentCourseQueue, TopicExchange erpExchange) {
        return BindingBuilder.bind(studentCourseQueue).to(erpExchange).with(RabbitMqConstants.COURSE_ROUTING_KEY);
    }

    @Bean
    public Binding studentTenantBinding(Queue studentTenantQueue, TopicExchange erpExchange) {
        return BindingBuilder.bind(studentTenantQueue).to(erpExchange).with(RabbitMqConstants.TENANT_ROUTING_KEY);
    }

    @Bean
    public Binding studentAuditBinding(Queue studentAuditQueue, TopicExchange erpExchange) {
        return BindingBuilder.bind(studentAuditQueue).to(erpExchange).with(RabbitMqConstants.AUDIT_ROUTING_KEY);
    }
}

@Component
@RequiredArgsConstructor
class CourseEventListener {

    private static final Logger log = LoggerFactory.getLogger(CourseEventListener.class);
    private final StudentService studentService;
    private final TenantRealtimePublisher realtimePublisher;

    @RabbitListener(queues = RabbitMqConstants.STUDENT_COURSE_QUEUE)
    public void onCourseEvent(CourseEvent event) {
        log.info("Received course event type={} courseId={} tenant={}",
                event.eventType(), event.courseId(), event.tenantId());
        if (CourseEvent.DELETED.equals(event.eventType())) {
            studentService.forgetCourse(event.tenantId(), event.courseId());
        } else {
            studentService.rememberCourse(event.tenantId(), event.courseId());
        }
        // Fan-out to WebSocket subscribers for this tenant (no polling needed)
        realtimePublisher.publishCourse(RealtimeUpdate.course(
                event.eventType(),
                event.tenantId(),
                event.courseId(),
                Map.of(
                        "courseCode", event.courseCode() == null ? "" : event.courseCode(),
                        "courseName", event.courseName() == null ? "" : event.courseName()
                )
        ));
    }
}

@Component
@RequiredArgsConstructor
class TenantEventListener {

    private static final Logger log = LoggerFactory.getLogger(TenantEventListener.class);

    @RabbitListener(queues = RabbitMqConstants.STUDENT_TENANT_QUEUE)
    public void onTenantEvent(TenantEvent event) {
        log.info("Received tenant event type={} tenantId={} status={}",
                event.eventType(), event.tenantId(), event.status());
    }
}

@Component
@RequiredArgsConstructor
class AuditEventWsListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventWsListener.class);
    private final TenantRealtimePublisher realtimePublisher;

    @RabbitListener(queues = RabbitMqConstants.STUDENT_AUDIT_QUEUE)
    public void onAuditEvent(AuditEvent event) {
        log.debug("WS fan-out audit action={} tenant={}", event.action(), event.tenantId());
        realtimePublisher.publishActivity(RealtimeUpdate.activity(
                event.action(),
                event.tenantId(),
                event.entityId(),
                Map.of(
                        "category", event.category() == null ? "" : event.category(),
                        "actorUsername", event.actorUsername() == null ? "" : event.actorUsername(),
                        "actorRole", event.actorRole() == null ? "" : event.actorRole(),
                        "summary", event.summary() == null ? "" : event.summary(),
                        "occurredAt", event.occurredAt() == null ? "" : event.occurredAt().toString()
                )
        ));
    }
}
