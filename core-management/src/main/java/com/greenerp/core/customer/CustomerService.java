package com.greenerp.core.customer;

import com.greenerp.core.common.BusinessRuleException;
import com.greenerp.core.common.ConflictException;
import com.greenerp.core.common.NotFoundException;
import com.greenerp.core.invoice.InvoiceRepository;
import com.greenerp.core.invoice.InvoiceStatus;
import com.greenerp.core.order.CustomerOrderRepository;
import com.greenerp.core.order.OrderStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;

    @Transactional(readOnly = true)
    public List<CustomerDtos.Response> list() {
        return customerRepository.findAllByOrderByNameAsc().stream().map(CustomerDtos.Response::from).toList();
    }

    @Transactional(readOnly = true)
    public CustomerDtos.Response get(Long id) {
        return CustomerDtos.Response.from(find(id));
    }

    @Transactional
    public CustomerDtos.Response create(CustomerDtos.Request request) {
        if (customerRepository.existsByCodeIgnoreCase(request.code().trim())) {
            throw new ConflictException("Un client avec le code « " + request.code().trim() + " » existe déjà");
        }
        Customer customer = new Customer();
        apply(customer, request);
        return CustomerDtos.Response.from(customerRepository.save(customer));
    }

    @Transactional
    public CustomerDtos.Response update(Long id, CustomerDtos.Request request) {
        Customer customer = find(id);
        if (customerRepository.existsByCodeIgnoreCaseAndIdNot(request.code().trim(), id)) {
            throw new ConflictException("Un client avec le code « " + request.code().trim() + " » existe déjà");
        }
        apply(customer, request);
        return CustomerDtos.Response.from(customer);
    }

    @Transactional
    public CustomerDtos.Response deactivate(Long id) {
        Customer customer = find(id);
        if (orderRepository.existsByCustomerIdAndStatusIn(id, OrderStatus.OPEN)) {
            throw new BusinessRuleException("Impossible de désactiver un client qui a des commandes en cours");
        }
        if (invoiceRepository.existsByCustomerIdAndStatus(id, InvoiceStatus.ISSUED)) {
            throw new BusinessRuleException("Impossible de désactiver un client qui a des factures non payées");
        }
        customer.setActive(false);
        return CustomerDtos.Response.from(customer);
    }

    private Customer find(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new NotFoundException("Client introuvable : " + id));
    }

    private void apply(Customer customer, CustomerDtos.Request request) {
        customer.setCode(request.code().trim());
        customer.setName(request.name().trim());
        customer.setEmail(blankToNull(request.email()));
        customer.setPhone(blankToNull(request.phone()));
        customer.setAddress(blankToNull(request.address()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
