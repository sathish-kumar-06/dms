package com.dms.oms.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean public NewTopic omsOrderReceived() {
        return TopicBuilder.name("dms.oms.order.received").partitions(20).replicas(1).build();
    }
    @Bean public NewTopic omsOrderCancelled() {
        return TopicBuilder.name("dms.oms.order.cancelled").partitions(10).replicas(1).build();
    }
    @Bean public NewTopic omsOrderUpdated() {
        return TopicBuilder.name("dms.oms.order.updated").partitions(10).replicas(1).build();
    }
    @Bean public NewTopic omsCallbackSend() {
        return TopicBuilder.name("dms.oms.callback.send").partitions(20).replicas(1).build();
    }
    @Bean public NewTopic omsCallbackFailed() {
        return TopicBuilder.name("dms.oms.callback.failed").partitions(10).replicas(1).build();
    }
    @Bean public NewTopic storeNotified() {
        return TopicBuilder.name("dms.store.notified").partitions(20).replicas(1).build();
    }
}
