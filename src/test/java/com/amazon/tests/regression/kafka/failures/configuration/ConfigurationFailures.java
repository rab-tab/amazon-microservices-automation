
package com.amazon.tests.regression.kafka.failures.configuration;

import com.amazon.tests.BaseTest;
import com.amazon.tests.config.kafka.KafkaTestContainerConfig;
import io.qameta.allure.*;
import io.qameta.allure.testng.Tag;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ExecutionException;

import static org.testng.Assert.*;


@Epic("Amazon Microservices")
@Feature("Kafka - Configuration Failures")
@Tag("configuration-failures")
@Tag("slow-tests")
public class ConfigurationFailures extends BaseTest {

    private static final String COMPRESSION_TYPE = "compression.type";
    private static final String CLEANUP_POLICY = "cleanup.policy";

    private static final Duration ADMIN_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration PRODUCER_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration CONSUMER_TIMEOUT = Duration.ofSeconds(15);

    private AdminClient adminClient;
    private String bootstrapServers;
    private String topicName;

    @BeforeClass(alwaysRun = true)
    public void setUp() {

        bootstrapServers =
                KafkaTestContainerConfig.start().getBootstrapServers();

        Properties properties = new Properties();
        properties.put(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        adminClient = AdminClient.create(properties);
    }

    @AfterMethod(alwaysRun = true)
    public void cleanUpTopic() throws Exception {

        if (topicName != null && adminClient != null) {

            adminClient.deleteTopics(Set.of(topicName))
                    .all()
                    .get();

            topicName = null;
        }
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {

        if (adminClient != null) {
            adminClient.close(ADMIN_TIMEOUT);
        }

        // The Kafka container is shared infrastructure.
        // Stop it once from the suite-level teardown, not from this class.
    }

    /**
     * Kafka must reject an unsupported topic-level compression.type.
     */
    @Test
    @Story("Invalid topic compression configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that Kafka rejects an unsupported compression.type " +
                    "when modifying topic configuration through AdminClient."
    )
    public void test01_InvalidTopicCompressionTypeRejected()
            throws Exception {

        createTopic();

        assertTopicConfigRejected(
                COMPRESSION_TYPE,
                "invalid-codec"
        );
    }

    /**
     * Kafka must reject an unsupported topic-level cleanup.policy.
     */
    @Test
    @Story("Invalid topic cleanup configuration")
    @Severity(SeverityLevel.CRITICAL)
    @Description(
            "Verifies that Kafka rejects an unsupported cleanup.policy " +
                    "when modifying topic configuration through AdminClient."
    )
    public void test02_InvalidCleanupPolicyRejected()
            throws Exception {

        createTopic();

        assertTopicConfigRejected(
                CLEANUP_POLICY,
                "archive"
        );
    }

    /**
     * A valid topic-level compression configuration should be accepted.
     * The producer must also be able to publish and the consumer must
     * be able to read the resulting record.
     */
    @Test
    @Story("Valid topic compression configuration")
    @Severity(SeverityLevel.NORMAL)
    @Description(
            "Configures topic-level compression.type=gzip, publishes a " +
                    "record and verifies that the record can be consumed."
    )
    public void test03_ValidCompressionConfigurationPublishesSuccessfully()
            throws Exception {

        createTopic();

        setTopicConfig(COMPRESSION_TYPE, "gzip");

        String configuredCompression =
                getTopicConfigValue(COMPRESSION_TYPE);

        assertEquals(
                configuredCompression,
                "gzip",
                "Topic compression.type should be gzip"
        );

        String key = "configuration-test";
        String value = "valid-compression-" + UUID.randomUUID();

        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(producerProperties())) {

            var metadata = producer.send(
                    new ProducerRecord<>(
                            topicName,
                            key,
                            value
                    )
            ).get();

            assertNotNull(metadata);
            assertEquals(metadata.topic(), topicName);
        }

        ConsumerRecord<String, String> consumedRecord =
                consumeRecord(key, value);

        assertNotNull(
                consumedRecord,
                "Expected to consume the published record"
        );

        assertEquals(consumedRecord.key(), key);
        assertEquals(consumedRecord.value(), value);
    }

    private void createTopic() throws Exception {

        topicName = "test.configuration."
                + UUID.randomUUID();

        NewTopic topic = new NewTopic(topicName, 1, (short) 1);

        adminClient.createTopics(Set.of(topic))
                .all()
                .get();
    }

    private void assertTopicConfigRejected(
            String configName,
            String invalidValue
    ) throws Exception {

        ConfigResource resource = topicResource();

        List<AlterConfigOp> operations = List.of(
                new AlterConfigOp(
                        new ConfigEntry(configName, invalidValue),
                        AlterConfigOp.OpType.SET
                )
        );

        Map<ConfigResource, Collection<AlterConfigOp>> configs =
                Map.of(resource, operations);

        try {

            adminClient.incrementalAlterConfigs(configs)
                    .all()
                    .get();

            fail(
                    "Kafka should reject invalid topic configuration: "
                            + configName + "=" + invalidValue
            );

        } catch (ExecutionException expected) {

            assertNotNull(
                    expected.getCause(),
                    "Expected Kafka to provide the configuration rejection cause"
            );
        }
    }

    private void setTopicConfig(
            String configName,
            String value
    ) throws Exception {

        ConfigResource resource = topicResource();

        List<AlterConfigOp> operations = List.of(
                new AlterConfigOp(
                        new ConfigEntry(configName, value),
                        AlterConfigOp.OpType.SET
                )
        );

        Map<ConfigResource, Collection<AlterConfigOp>> configs =
                Map.of(resource, operations);

        adminClient.incrementalAlterConfigs(configs)
                .all()
                .get();
    }

    private String getTopicConfigValue(String configName)
            throws Exception {

        ConfigResource resource = topicResource();

        Map<ConfigResource, Config> configs =
                adminClient.describeConfigs(Set.of(resource))
                        .all()
                        .get();

        ConfigEntry entry = configs.get(resource).get(configName);

        assertNotNull(
                entry,
                "Missing topic configuration: " + configName
        );

        return entry.value();
    }

    private ConfigResource topicResource() {

        return new ConfigResource(
                ConfigResource.Type.TOPIC,
                topicName
        );
    }

    private ConsumerRecord<String, String> consumeRecord(
            String expectedKey,
            String expectedValue
    ) {

        Properties properties = consumerProperties();

        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(properties)) {

            TopicPartition partition =
                    new TopicPartition(topicName, 0);

            consumer.assign(Set.of(partition));
            consumer.seekToBeginning(Set.of(partition));

            long deadline = System.currentTimeMillis()
                    + CONSUMER_TIMEOUT.toMillis();

            while (System.currentTimeMillis() < deadline) {

                var records = consumer.poll(Duration.ofMillis(500));

                for (ConsumerRecord<String, String> record : records) {

                    if (expectedKey.equals(record.key())
                            && expectedValue.equals(record.value())) {

                        return record;
                    }
                }
            }
        }

        return null;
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
        properties.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "gzip");

        return properties;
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
                "configuration-test-" + UUID.randomUUID()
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
