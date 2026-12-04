package com.ant.dealshield.config;

import com.ant.dealshield.gateway.DisabledPaymentGateway;
import com.ant.dealshield.gateway.PaymentGateway;
import com.ant.dealshield.gateway.SandboxPaymentGateway;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentGatewayConfiguration {

    @Bean
    public PaymentGateway paymentGateway(
            @Value("${dealshield.payment.gateway-mode:disabled}") String gatewayMode) {
        return switch (gatewayMode.toLowerCase(Locale.ROOT)) {
            case "sandbox" -> new SandboxPaymentGateway();
            case "disabled" -> new DisabledPaymentGateway();
            default -> throw new IllegalStateException(
                    "Unsupported payment gateway mode: " + gatewayMode);
        };
    }
}
