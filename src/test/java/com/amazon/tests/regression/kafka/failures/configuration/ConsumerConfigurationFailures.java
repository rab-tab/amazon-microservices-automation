package com.amazon.tests.regression.kafka.failures.configuration;


import com.amazon.tests.BaseTest;
import com.amazon.tests.config.kafka.KafkaTestContainerConfig;
import io.qameta.allure.*;
import io.qameta.allure.testng.Tag;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.Properties;

import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.fail;

@Epic("Amazon Microservices")
@Feature("Kafka - Consumer Configuration Failures")
@Tag("consumer-configuration-failures")
@Tag("slow-tests")
public class ConsumerConfigurationFailures extends BaseTest {

    private String bootstrapServers;

    @BeforeClass(alwaysRun = true)
    public void setUp() {

        bootstrapServers =
                KafkaTestContainerConfig.start().getBootstrapServers();
    }

    /**
     * Consumer must reject unsupported offset reset policies.
     */
    @Test
    @Story("Invalid offset reset configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that KafkaConsumer rejects an unsupported " +
                    "auto.offset.reset value during initialization."
    )
    public void test01_InvalidAutoOffsetResetRejected() {

        assertConsumerConfigRejected(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "invalid-policy"
        );
    }

    /**
     * max.poll.records must be greater than zero.
     */
    @Test
    @Story("Invalid consumer polling configuration")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Verifies that KafkaConsumer rejects max.poll.records=0."
    )
    public void test02_ZeroMaxPollRecordsRejected() {

        assertConsumerConfigRejected(
                ConsumerConfig.MAX_POLL_RECORDS_CONFIG,
                0
        );
    }

    /**
     * fetch.min.bytes cannot be negative.
     */
    @Test
    @Story("Invalid consumer fetch configuration")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Verifies that KafkaConsumer rejects a negative fetch.min.bytes value."
    )
    public void test03_NegativeFetchMinBytesRejected() {

        assertConsumerConfigRejected(
                ConsumerConfig.FETCH_MIN_BYTES_CONFIG,
                -1
        );
    }

    /**
     * max.poll.interval.ms must be positive.
     */
    @Test
    @Story("Invalid consumer polling interval")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Verifies that KafkaConsumer rejects max.poll.interval.ms=0."
    )
    public void test04_ZeroMaxPollIntervalRejected() {

        assertConsumerConfigRejected(
                ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG,
                0
        );
    }

    /**
     * session.timeout.ms must be positive.
     */
    @Test
    @Story("Invalid consumer session timeout")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that KafkaConsumer rejects a negative session.timeout.ms value."
    )
    public void test05_NegativeSessionTimeoutRejected() {

        assertConsumerConfigRejected(
                ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG,
                -1
        );
    }

    /**
     * Shared assertion for consumer-side configuration validation.
     */
    private void assertConsumerConfigRejected(
            String configName,
            Object invalidValue
    ) {

        Properties overrides = new Properties();
        overrides.put(configName, invalidValue);

        assertConsumerConfigRejected(overrides);
    }

    private void assertConsumerConfigRejected(Properties overrides) {

        Properties properties = consumerProperties();
        properties.putAll(overrides);

        try {

            KafkaConsumer<String, String> consumer =
                    new KafkaConsumer<>(properties);

            // If construction succeeds, the invalid configuration
            // was accepted by the consumer.
            consumer.close(Duration.ofSeconds(1));

            fail(
                    "Expected ConfigException for invalid consumer configuration: "
                            + overrides
            );

        } catch (ConfigException expected) {

            assertNotNull(
                    expected.getMessage(),
                    "Expected a meaningful configuration validation error"
            );
        }
    }

    private Properties consumerProperties() {

        Properties properties = new Properties();

        properties.put(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        properties.put(
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()
        );

        properties.put(
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                StringDeserializer.class.getName()
        );

        properties.put(
                ConsumerConfig.GROUP_ID_CONFIG,
                "consumer-configuration-test"
        );

        properties.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest"
        );

        properties.put(
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                false
        );

        return properties;
    }
}

