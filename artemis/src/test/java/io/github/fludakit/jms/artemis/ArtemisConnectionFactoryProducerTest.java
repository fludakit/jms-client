package io.github.fludakit.jms.artemis;

import io.github.fludakit.jms.config.JmsProperties;
import io.smallrye.config.inject.ConfigExtension;
import jakarta.jms.ConnectionFactory;
import org.apache.activemq.artemis.jms.client.ActiveMQJMSConnectionFactory;
import org.jboss.weld.environment.se.Weld;
import org.jboss.weld.environment.se.WeldContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ArtemisConnectionFactoryProducerTest {

    @AfterEach
    void clearProperties() {
        clear("fluda.jms.username", "fluda.jms.password");
        clear("fluda.jms.artemis.broker-url", "fluda.jms.artemis.username", "fluda.jms.artemis.password");
    }

    @Test
    void createsTheFactoryFromItsSection() {
        System.setProperty("fluda.jms.artemis.broker-url", "tcp://broker:61616");
        System.setProperty("fluda.jms.artemis.username", "artemis-user");
        System.setProperty("fluda.jms.artemis.password", "artemis-secret");

        var factory = assertInstanceOf(ActiveMQJMSConnectionFactory.class, resolve());

        assertEquals("artemis-user", factory.getUser());
        assertEquals("artemis-secret", factory.getPassword());
    }

    @Test
    void treatsABlankUsernameAsAnonymousAccess() {
        System.setProperty("fluda.jms.username", " ");
        System.setProperty("fluda.jms.password", " ");
        System.setProperty("fluda.jms.artemis.broker-url", "tcp://broker:61616");

        var factory = assertInstanceOf(ActiveMQJMSConnectionFactory.class, resolve());

        assertNull(factory.getUser());
        assertNull(factory.getPassword());
    }

    @Test
    void fallsBackToTheSharedCredentials() {
        System.setProperty("fluda.jms.username", "shared-user");
        System.setProperty("fluda.jms.password", "shared-secret");
        System.setProperty("fluda.jms.artemis.broker-url", "tcp://broker:61616");

        var factory = assertInstanceOf(ActiveMQJMSConnectionFactory.class, resolve());

        assertEquals("shared-user", factory.getUser());
        assertEquals("shared-secret", factory.getPassword());
    }

    @Test
    void prefersTheSectionCredentials() {
        System.setProperty("fluda.jms.username", "shared-user");
        System.setProperty("fluda.jms.password", "shared-secret");
        System.setProperty("fluda.jms.artemis.broker-url", "tcp://broker:61616");
        System.setProperty("fluda.jms.artemis.username", "artemis-user");

        var factory = assertInstanceOf(ActiveMQJMSConnectionFactory.class, resolve());

        assertEquals("artemis-user", factory.getUser());
        assertEquals("shared-secret", factory.getPassword());
    }

    @Test
    void failsFastWithoutABrokerUrl() {
        IllegalStateException error = assertThrows(IllegalStateException.class, ArtemisConnectionFactoryProducerTest::resolve);
        assertEquals("fluda.jms.artemis.broker-url must be set when fluda-jms-artemis is deployed",
                error.getMessage());
    }

    @Test
    void treatsABlankBrokerUrlAsMissing() {
        System.setProperty("fluda.jms.artemis.broker-url", "   ");

        assertThrows(IllegalStateException.class, ArtemisConnectionFactoryProducerTest::resolve);
    }

    private static ConnectionFactory resolve() {
        WeldContainer container = weld();
        try {
            return container.select(ConnectionFactory.class).get();
        } finally {
            container.close();
        }
    }

    /**
     * The real MicroProfile Config mapping, not a hand-rolled stand-in: the producer injects its
     * properties with the {@code @ConfigProperties} qualifier, so only the SmallRye Config
     * extension can satisfy it. The extension is registered explicitly because discovery is off.
     */
    private static WeldContainer weld() {
        return new Weld()
                .disableDiscovery()
                .addExtensions(new ConfigExtension())
                .addBeanClasses(ArtemisConnectionFactoryProducer.class,
                        ArtemisProperties.class, JmsProperties.class)
                .initialize();
    }

    private static void clear(String... keys) {
        for (String key : keys) {
            System.clearProperty(key);
        }
    }
}
