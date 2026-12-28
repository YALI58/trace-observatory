package com.trace.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trace.sim.Span;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** RabbitMQ 生产者：把 span 按 batch-size 切块（JSON 字符串）发到 trace.exchange / spans */
@Slf4j
@Component
public class MqSpanPublisher {

    private final ObjectProvider<RabbitTemplate> rabbitProvider;
    private final ObjectMapper mapper = new ObjectMapper();
    private final boolean enabled;
    private final int batchSize;
    private final AtomicLong published = new AtomicLong();

    public MqSpanPublisher(ObjectProvider<RabbitTemplate> rabbitProvider,
                           @Value("${trace.mq.enabled:true}") boolean enabled,
                           @Value("${trace.mq.batch-size:500}") int batchSize) {
        this.rabbitProvider = rabbitProvider;
        this.enabled = enabled;
        this.batchSize = batchSize;
    }

    public boolean enabled() {
        return enabled;
    }

    public int publish(List<Span> spans) {
        RabbitTemplate rt = rabbitProvider.getIfAvailable();
        if (!enabled || rt == null) return 0;
        for (int i = 0; i < spans.size(); i += batchSize) {
            List<Span> chunk = spans.subList(i, Math.min(spans.size(), i + batchSize));
            try {
                rt.convertAndSend(TraceMqConfig.EXCHANGE, TraceMqConfig.ROUTING_KEY, mapper.writeValueAsString(chunk));
            } catch (Exception e) {
                throw new IllegalStateException("MQ publish failed: " + e.getMessage(), e);
            }
            published.addAndGet(chunk.size());
        }
        return spans.size();
    }

    public long published() {
        return published.get();
    }
}
