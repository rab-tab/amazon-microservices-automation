package com.amazon.tests.regression.kafka.failures.configuration;


import com.amazon.tests.BaseTest;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.Properties;

@Epic("Kafka")
@Feature("Kafka Security Configuration Failures")
public class KafkaSecurityConfigurationFailures extends BaseTest {

    private static final String BOOTSTRAP_SERVERS = "localhost:9092";

    private Properties defaultProducerProperties() {
        Properties properties = new Properties();

        properties.put(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                BOOTSTRAP_SERVERS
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

        return properties;
    }

    @Test(
            description = "Verify that an unsupported security protocol is rejected",
            groups = {"kafka", "security", "configuration"}
    )
    @Story("Invalid Security Protocol")
    @Description("Kafka producer must reject an unsupported security.protocol value.")
    public void test01_InvalidSecurityProtocolRejected() {

        Properties properties = defaultProducerProperties();

        properties.put("security.protocol", "INVALID_PROTOCOL");

        assertProducerConfigurationRejected(
                properties,
                "Unsupported security.protocol should be rejected"
        );
    }

    @Test(
            description = "Verify that malformed SASL JAAS configuration is rejected",
            groups = {"kafka", "security", "configuration"}
    )
    @Story("Malformed SASL JAAS Configuration")
    @Description("Kafka producer must reject malformed SASL JAAS configuration.")
    public void test02_MalformedSaslJaasConfigurationRejected() {

        Properties properties = defaultProducerProperties();

        properties.put("security.protocol", "SASL_PLAINTEXT");
        properties.put("sasl.mechanism", "PLAIN");
        properties.put(
                "sasl.jaas.config",
                "this is not a valid JAAS configuration"
        );

        assertProducerConfigurationRejected(
                properties,
                "Malformed sasl.jaas.config should be rejected"
        );
    }

    private void assertProducerConfigurationRejected(
            Properties properties,
            String failureMessage
    ) {
        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(properties)) {

            Assert.fail(
                    failureMessage + ". Producer was unexpectedly created."
            );

        } catch (ConfigException exception) {
            Assert.assertNotNull(
                    exception.getMessage(),
                    "Configuration exception should contain a message"
            );
        }
    }
}
