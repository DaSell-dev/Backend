package dev.dasell;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaAdmin;

import static org.assertj.core.api.Assertions.assertThat;

class DasellApplicationTests extends IntegrationTest {
    @Autowired
    KafkaAdmin kafkaAdmin;

    @Test
    void 서버가_뜨고_Kafka에_연결된다() {
        assertThat(kafkaAdmin.clusterId()).isNotBlank();
    }
}
