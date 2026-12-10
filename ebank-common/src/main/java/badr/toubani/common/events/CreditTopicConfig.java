package badr.toubani.common.events;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Producteur et consommateurs declarent le meme topic : l'ordre de demarrage n'a pas d'importance. */
@Configuration
public class CreditTopicConfig {

    @Bean
    NewTopic creditEvents(@Value("${credit.topic}") String topic) {
        return TopicBuilder.name(topic).partitions(3).replicas(1).build();
    }
}
