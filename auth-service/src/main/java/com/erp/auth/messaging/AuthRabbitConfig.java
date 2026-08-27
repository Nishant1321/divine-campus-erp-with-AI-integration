package com.erp.auth.messaging;

import com.erp.auth.service.AuditLogService;
import com.erp.common.config.RabbitMqConstants;
import com.erp.common.event.AuditEvent;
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

@Configuration
public class AuthRabbitConfig {

    @Bean
    public Queue authAuditQueue() {
        return new Queue(RabbitMqConstants.AUTH_AUDIT_QUEUE, true);
    }

    @Bean
    public Binding authAuditBinding(Queue authAuditQueue, TopicExchange erpExchange) {
        return BindingBuilder.bind(authAuditQueue).to(erpExchange).with(RabbitMqConstants.AUDIT_ROUTING_KEY);
    }
}

@Component
@RequiredArgsConstructor
class AuditEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);

    private final AuditLogService auditLogService;

    @RabbitListener(queues = RabbitMqConstants.AUTH_AUDIT_QUEUE)
    public void onAuditEvent(AuditEvent event) {
        log.debug("Consuming audit action={} tenant={}", event.action(), event.tenantId());
        auditLogService.persist(event);
    }
}
