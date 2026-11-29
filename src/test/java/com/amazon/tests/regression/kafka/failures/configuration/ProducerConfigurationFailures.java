package com.amazon.tests.regression.kafka.failures.configuration;


import com.amazon.tests.BaseTest;
import com.amazon.tests.config.kafka.KafkaTestContainerConfig;
import io.qameta.allure.*;
import io.qameta.allure.testng.Tag;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.Properties;

import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.fail;

@Epic("Amazon Microservices")
@Feature("Kafka - Producer Configuration Failures")
@Tag("producer-configuration-failures")
@Tag("slow-tests")
public class ProducerConfigurationFailures extends BaseTest {

    private String bootstrapServers;

    @BeforeClass(alwaysRun = true)
    public void setUp() {

        bootstrapServers =
                KafkaTestContainerConfig.start().getBootstrapServers();
    }

    /**
     * Producer must reject unsupported compression codecs.
     */
    @Test
    @Story("Invalid producer compression configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that KafkaProducer rejects an unsupported " +
                    "compression.type during producer initialization."
    )
    public void test01_InvalidCompressionTypeRejected() {

        assertProducerConfigRejected(
                ProducerConfig.COMPRESSION_TYPE_CONFIG,
                "invalid-codec"
        );
    }

    /**
     * Producer must reject unsupported acknowledgement modes.
     */
    @Test
    @Story("Invalid producer acknowledgement configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that KafkaProducer rejects an unsupported acks value."
    )
    public void test02_InvalidAcksConfigurationRejected() {

        assertProducerConfigRejected(
                ProducerConfig.ACKS_CONFIG,
                "2"
        );
    }

    /**
     * linger.ms cannot be negative.
     */
    @Test
    @Story("Invalid producer batching configuration")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Verifies that KafkaProducer rejects a negative linger.ms value."
    )
    public void test03_NegativeLingerMsRejected() {

        assertProducerConfigRejected(
                ProducerConfig.LINGER_MS_CONFIG,
                -1
        );
    }

    /**
     * retries cannot be negative.
     */
    @Test
    @Story("Invalid producer retry configuration")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Verifies that KafkaProducer rejects a negative retries value."
    )
    public void test04_NegativeRetriesRejected() {

        assertProducerConfigRejected(
                ProducerConfig.RETRIES_CONFIG,
                -1
        );
    }

    /**
     * delivery.timeout.ms must be >= request.timeout.ms + linger.ms.
     */
    @Test
    @Story("Invalid producer delivery timeout configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that KafkaProducer rejects a delivery.timeout.ms " +
                    "value smaller than request.timeout.ms plus linger.ms."
    )
    public void test05_InvalidDeliveryTimeoutRejected() {

        Properties overrides = new Properties();

        overrides.put(
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG,
                10_000
        );

        overrides.put(
                ProducerConfig.LINGER_MS_CONFIG,
                1_000
        );

        overrides.put(
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG,
                5_000
        );

        assertProducerConfigRejected(overrides);
    }

    /**
     * Shared assertion for producer-side configuration validation.
     */
    private void assertProducerConfigRejected(
            String configName,
            Object invalidValue
    ) {

        Properties overrides = new Properties();
        overrides.put(configName, invalidValue);

        assertProducerConfigRejected(overrides);
    }

    private void assertProducerConfigRejected(Properties overrides) {

        Properties properties = producerProperties();
        properties.putAll(overrides);

        try {

            KafkaProducer<String, String> producer =
                    new KafkaProducer<>(properties);

            // Reaching this point means the invalid configuration
            // was accepted by the producer.
            producer.close(Duration.ofSeconds(1));

            fail(
                    "Expected ConfigException for invalid producer configuration: "
                            + overrides
            );

        } catch (ConfigException expected) {

            assertNotNull(
                    expected.getMessage(),
                    "Expected a meaningful configuration validation error"
            );
        }
    }

    private Properties producerProperties() {

        Properties properties = new Properties();

        properties.put(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        properties.put(
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class.getName()
        );

        properties.put(
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class.getName()
        );

        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        properties.put(ProducerConfig.RETRIES_CONFIG, 3);
        properties.put(
                ProducerConfig.COMPRESSION_TYPE_CONFIG,
                "none"
        );

        return properties;
    }
}
