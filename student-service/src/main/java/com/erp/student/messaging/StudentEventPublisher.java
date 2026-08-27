package com.erp.student.messaging;

import com.erp.common.config.RabbitMqConstants;
import com.erp.common.event.StudentEvent;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StudentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(StudentEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public void publish(StudentEvent event) {
        rabbitTemplate.convertAndSend(RabbitMqConstants.EXCHANGE, RabbitMqConstants.STUDENT_ROUTING_KEY, event);
        log.info("Published student event type={} studentId={} tenant={}",
                event.eventType(), event.studentId(), event.tenantId());
    }
}
