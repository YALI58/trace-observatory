package com.trace.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "trace.mq", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TraceMqConfig {

    public static final String EXCHANGE = "trace.exchange";
    public static final String QUEUE = "trace.spans.queue";
    public static final String ROUTING_KEY = "spans";

    @Bean
    public DirectExchange traceExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue traceSpansQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding traceSpansBinding(Queue traceSpansQueue, DirectExchange traceExchange) {
        return BindingBuilder.bind(traceSpansQueue).to(traceExchange).with(ROUTING_KEY);
    }
}
