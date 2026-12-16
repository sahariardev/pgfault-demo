package dev.sahariar.txdemo.service;

import dev.sahariar.txdemo.domain.Payment;
import dev.sahariar.txdemo.domain.PurchaseOrder;
import dev.sahariar.txdemo.repository.PaymentRepository;
import dev.sahariar.txdemo.repository.PurchaseOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * The wrong way, with a subtle trap: the {@code @Transactional} annotation IS
 * present, but it is on a method that is called from inside the same bean.
 *
 * <p>Spring's default proxy-based transaction management only intercepts calls
 * that arrive through the proxy. The call {@code this.doCheckout(...)} below
 * goes straight to the target object, bypassing the proxy, so no transaction is
 * started around {@code doCheckout}. Each repository call then opens and commits
 * its own transaction, and the order insert is already durable when the payment
 * insert fails.</p>
 */
@Service
public class WrongCheckoutService {

    private static final Logger log = LoggerFactory.getLogger(WrongCheckoutService.class);

    private final PurchaseOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    public WrongCheckoutService(PurchaseOrderRepository orderRepository,
                                PaymentRepository paymentRepository) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Entry point. Note there is no @Transactional on this public method, and it
     * calls the annotated method directly on {@code this}.
     */
    public CheckoutResult checkout(String customerId, BigDecimal amount) {
        log.info("WRONG checkout: entry method has no @Transactional; calling this.doCheckout() directly");
        return doCheckout(customerId, amount);
    }

    /**
     * Looks correct in code review: @Transactional is right here. It is never
     * applied because the call comes from the same bean (self-invocation).
     */
    @Transactional
    public CheckoutResult doCheckout(String customerId, BigDecimal amount) {
        log.info("WRONG checkout: inside @Transactional doCheckout(), but the proxy was bypassed");

        PurchaseOrder order = orderRepository.saveAndFlush(
                new PurchaseOrder(customerId, amount, "PENDING"));
        log.info("WRONG checkout: order insert COMMITTED on its own, id={}", order.getId());

        Payment payment = paymentRepository.saveAndFlush(
                new Payment(order.getId(), amount, "CAPTURED"));
        log.info("WRONG checkout: payment insert executed, id={}", payment.getId());

        order.markPaid();
        orderRepository.saveAndFlush(order);
        return new CheckoutResult(order.getId(), payment.getId(), order.getStatus());
    }
}
