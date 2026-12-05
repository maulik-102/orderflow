package com.orderflow.inventoryservice.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfiguration {
    @Bean
    NewTopic inventoryCommandsTopic(@Value("${app.kafka.partitions:12}") int partitions,
                                    @Value("${app.kafka.replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name("inventory.commands").partitions(partitions).replicas(replicationFactor).build();
    }

    @Bean
    NewTopic inventoryEventsTopic(@Value("${app.kafka.partitions:12}") int partitions,
                                  @Value("${app.kafka.replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name("inventory.events").partitions(partitions).replicas(replicationFactor).build();
    }

    @Bean
    NewTopic inventoryCommandsDltTopic(@Value("${app.kafka.partitions:12}") int partitions,
                                       @Value("${app.kafka.replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name("inventory.commands.DLT").partitions(partitions).replicas(replicationFactor).build();
    }

    @Bean
    NewTopic inventoryEventsDltTopic(@Value("${app.kafka.partitions:12}") int partitions,
                                     @Value("${app.kafka.replication-factor:1}") short replicationFactor) {
        return TopicBuilder.name("inventory.events.DLT").partitions(partitions).replicas(replicationFactor).build();
    }

    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaTemplate),
                new FixedBackOff(1_000L, 5L));
    }
}
