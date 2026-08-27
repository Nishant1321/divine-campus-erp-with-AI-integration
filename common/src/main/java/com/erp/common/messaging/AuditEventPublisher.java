package com.erp.common.messaging;

import com.erp.common.config.RabbitMqConstants;
import com.erp.common.event.AuditEvent;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnBean(RabbitTemplate.class)
public class AuditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AuditEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public void publish(AuditEvent event) {
        rabbitTemplate.convertAndSend(RabbitMqConstants.EXCHANGE, RabbitMqConstants.AUDIT_ROUTING_KEY, event);
        log.info("Published audit action={} tenant={} actor={}",
                event.action(), event.tenantId(), event.actorUsername());
    }
}
