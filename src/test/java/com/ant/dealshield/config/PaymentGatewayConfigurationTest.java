package com.ant.dealshield.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.TransactionStatus;
import com.ant.dealshield.exception.PaymentGatewayUnavailableException;
import com.ant.dealshield.gateway.DisabledPaymentGateway;
import com.ant.dealshield.gateway.PaymentChargeRequest;
import com.ant.dealshield.gateway.PaymentGateway;
import com.ant.dealshield.gateway.PaymentGatewayResult;
import com.ant.dealshield.gateway.SandboxPaymentGateway;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PaymentGatewayConfigurationTest {

    private final PaymentGatewayConfiguration configuration = new PaymentGatewayConfiguration();

    @Test
    void sandboxModeSelectsSimulatorForEverySupportedPaymentMethod() {
        PaymentGateway gateway = configuration.paymentGateway("sandbox");
        assertInstanceOf(SandboxPaymentGateway.class, gateway);

        for (PaymentMethod paymentMethod : PaymentMethod.values()) {
            PaymentGatewayResult result = gateway.charge(new PaymentChargeRequest(
                    paymentMethod,
                    "sandbox_test_123",
                    new BigDecimal("25.50"),
                    "USD",
                    "request-1"));

            assertEquals(TransactionStatus.SUCCEEDED, result.status());
            assertTrue(result.providerReference().startsWith("sandbox-"));
            assertTrue(result.simulated());
        }
    }

    @Test
    void disabledModeFailsExplicitlyInsteadOfReportingPaymentSuccess() {
        PaymentGateway gateway = configuration.paymentGateway("disabled");

        assertInstanceOf(DisabledPaymentGateway.class, gateway);
        assertThrows(
                PaymentGatewayUnavailableException.class,
                () -> gateway.charge(new PaymentChargeRequest(
                        PaymentMethod.VISA,
                        "sandbox_test_123",
                        new BigDecimal("25.50"),
                        "USD",
                        "request-1")));
    }

    @Test
    void unsupportedModeFailsConfiguration() {
        assertThrows(
                IllegalStateException.class,
                () -> configuration.paymentGateway("live"));
    }
}
