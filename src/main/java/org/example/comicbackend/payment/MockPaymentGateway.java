package org.example.comicbackend.payment;

import org.example.comicbackend.entity.TopupOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "payment.mock.enabled", havingValue = "true")
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public String getProviderName() {
        return "MOCK";
    }

    @Override
    public PaymentInitResult createPayment(TopupOrder order) {
        return PaymentInitResult.builder()
                .provider(getProviderName())
                .paymentUrl("/api/topup/mock/confirm?orderId=" + order.getId())
                .build();
    }
}
