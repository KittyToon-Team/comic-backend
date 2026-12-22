package org.example.comicbackend.payment;

import org.example.comicbackend.entity.TopupOrder;

public interface PaymentGateway {

    String getProviderName();

    PaymentInitResult createPayment(TopupOrder order);
}
