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
 * The right way: one Spring-managed transaction around the whole unit of work.
 *
 * <p>The order insert and the payment insert share one database transaction. If
 * the payment insert fails, the exception leaves this method, Spring marks the
 * transaction for rollback, and the order insert is undone as well.</p>
 */
@Service
public class CorrectCheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CorrectCheckoutService.class);

    private final PurchaseOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    public CorrectCheckoutService(PurchaseOrderRepository orderRepository,
                                  PaymentRepository paymentRepository) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public CheckoutResult checkout(String customerId, BigDecimal amount) {
        log.info("CORRECT checkout: opening ONE transaction for order + payment");

        PurchaseOrder order = orderRepository.saveAndFlush(
                new PurchaseOrder(customerId, amount, "PENDING"));
        log.info("CORRECT checkout: order insert executed, id={}", order.getId());

        Payment payment = paymentRepository.saveAndFlush(
                new Payment(order.getId(), amount, "CAPTURED"));
        log.info("CORRECT checkout: payment insert executed, id={}", payment.getId());

        order.markPaid();
        return new CheckoutResult(order.getId(), payment.getId(), order.getStatus());
    }
}
