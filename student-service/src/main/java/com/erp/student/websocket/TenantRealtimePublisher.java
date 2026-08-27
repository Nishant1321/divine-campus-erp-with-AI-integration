package com.erp.student.websocket;

import com.erp.common.event.RealtimeUpdate;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TenantRealtimePublisher {

    private static final Logger log = LoggerFactory.getLogger(TenantRealtimePublisher.class);

    private final SimpMessagingTemplate messagingTemplate;

    public void publishStudent(RealtimeUpdate update) {
        String destination = "/topic/tenant." + update.tenantId() + ".students";
        messagingTemplate.convertAndSend(destination, update);
        log.debug("WS student push tenant={} action={} id={}", update.tenantId(), update.action(), update.entityId());
    }

    public void publishCourse(RealtimeUpdate update) {
        String destination = "/topic/tenant." + update.tenantId() + ".courses";
        messagingTemplate.convertAndSend(destination, update);
        log.debug("WS course push tenant={} action={} id={}", update.tenantId(), update.action(), update.entityId());
    }

    public void publishActivity(RealtimeUpdate update) {
        String tenantDestination = "/topic/tenant." + update.tenantId() + ".activity";
        messagingTemplate.convertAndSend(tenantDestination, update);
        messagingTemplate.convertAndSend("/topic/platform.activity", update);
        log.debug("WS activity push tenant={} action={}", update.tenantId(), update.action());
    }
}
