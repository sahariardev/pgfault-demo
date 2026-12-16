package dev.sahariar.txdemo.service;

public record CheckoutResult(Long orderId, Long paymentId, String status) {
}
