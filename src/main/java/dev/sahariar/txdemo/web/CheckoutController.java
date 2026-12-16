package dev.sahariar.txdemo.web;

import dev.sahariar.txdemo.domain.Payment;
import dev.sahariar.txdemo.domain.PurchaseOrder;
import dev.sahariar.txdemo.repository.PaymentRepository;
import dev.sahariar.txdemo.repository.PurchaseOrderRepository;
import dev.sahariar.txdemo.service.CheckoutResult;
import dev.sahariar.txdemo.service.CorrectCheckoutService;
import dev.sahariar.txdemo.service.WrongCheckoutService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CheckoutController {

    private final CorrectCheckoutService correctCheckoutService;
    private final WrongCheckoutService wrongCheckoutService;
    private final PurchaseOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    public CheckoutController(CorrectCheckoutService correctCheckoutService,
                              WrongCheckoutService wrongCheckoutService,
                              PurchaseOrderRepository orderRepository,
                              PaymentRepository paymentRepository) {
        this.correctCheckoutService = correctCheckoutService;
        this.wrongCheckoutService = wrongCheckoutService;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
    }

    @PostMapping("/checkout/correct")
    public CheckoutResult correct(@RequestParam String customerId,
                                  @RequestParam BigDecimal amount) {
        return correctCheckoutService.checkout(customerId, amount);
    }

    @PostMapping("/checkout/wrong")
    public CheckoutResult wrong(@RequestParam String customerId,
                                @RequestParam BigDecimal amount) {
        return wrongCheckoutService.checkout(customerId, amount);
    }

    @GetMapping("/state")
    public StateResponse state() {
        List<PurchaseOrder> orders = orderRepository.findAllByOrderByIdAsc();
        List<Payment> payments = paymentRepository.findAllByOrderByIdAsc();
        return new StateResponse(orders.size(), payments.size(), orders, payments);
    }

    @DeleteMapping("/state")
    public Map<String, Object> reset() {
        paymentRepository.deleteAllInBatch();
        orderRepository.deleteAllInBatch();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reset", true);
        return body;
    }

    public record StateResponse(int orderCount,
                                int paymentCount,
                                List<PurchaseOrder> orders,
                                List<Payment> payments) {
    }
}
