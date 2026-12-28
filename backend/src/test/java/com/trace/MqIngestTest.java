package com.trace;

import com.trace.ingest.SpanPipeline;
import com.trace.sim.SimResult;
import com.trace.sim.TraceSimulator;
import com.trace.store.SpanRepository;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.Socket;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mqtest;DB_CLOSE_DELAY=-1",
        "trace.ingest.queue-capacity=20000",
        "trace.mq.enabled=true"
})
class MqIngestTest {

    @Autowired TraceSimulator simulator;
    @Autowired SpanPipeline pipeline;
    @Autowired SpanRepository repo;

    @Test
    void spansFlowThroughRabbitMqToH2() throws Exception {
        Assumptions.assumeTrue(rabbitReachable(), "RabbitMQ 127.0.0.1:5672 不可达，跳过 MQ 用例");
        SimResult r = simulator.generate(20, 3L);
        long base = repo.countAll();
        int accepted = pipeline.ingest(r.spans());
        assertEquals(160, accepted);
        assertTrue(pipeline.awaitStored(base + 160, 15000), "MQ 消费后应全部落库: " + pipeline.stats());
        assertEquals(base + 160, repo.countAll());
        Map<String, Object> st = pipeline.stats();
        assertTrue(((Number) st.get("mqPublished")).longValue() >= 160, "确实经 MQ 发布: " + st);
        assertEquals(0L, ((Number) st.get("mqFallback")).longValue());
        System.out.println("[C-MQ] 160 spans via RabbitMQ → H2, stats=" + st);
    }

    private static boolean rabbitReachable() {
        try (Socket s = new Socket()) {
            s.connect(new java.net.InetSocketAddress("127.0.0.1", 5672), 800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
