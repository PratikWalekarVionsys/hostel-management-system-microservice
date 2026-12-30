package com.hms.notification.config;

import com.hms.notification.dto.ActivityLogEvent;
import com.hms.notification.dto.FeePaidEvent;
import com.hms.notification.dto.RoomAllocatedEvent;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;

@Configuration
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, RoomAllocatedEvent> roomAllocatedListenerFactory() {
        return buildFactory(RoomAllocatedEvent.class);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, FeePaidEvent> feePaidListenerFactory() {
        return buildFactory(FeePaidEvent.class);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ActivityLogEvent> activityLogListenerFactory() {
        return buildFactory(ActivityLogEvent.class);
    }

    private <T> ConcurrentKafkaListenerContainerFactory<String, T> buildFactory(Class<T> targetType) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        JsonDeserializer<T> deserializer = new JsonDeserializer<>(targetType, false);
        deserializer.addTrustedPackages("*");

        ConsumerFactory<String, T> consumerFactory = new DefaultKafkaConsumerFactory<>(
            props,
            new StringDeserializer(),
            deserializer
        );

        ConcurrentKafkaListenerContainerFactory<String, T> factory =
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        return factory;
    }
}
