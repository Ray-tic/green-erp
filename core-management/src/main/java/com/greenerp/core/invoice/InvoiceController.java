package com.greenerp.core.invoice;

import com.greenerp.core.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final InvoiceService invoiceService;

    @GetMapping
    public PageResponse<InvoiceDtos.Response> list(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return invoiceService.list(status, page, size);
    }

    @GetMapping("/{id}")
    public InvoiceDtos.Response get(@PathVariable Long id) {
        return invoiceService.get(id);
    }

    @PostMapping
    public ResponseEntity<InvoiceDtos.Response> issue(
            @Valid @RequestBody InvoiceDtos.IssueRequest request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        InvoiceDtos.Issued issued = invoiceService.issue(request, user);
        return ResponseEntity.status(issued.created() ? HttpStatus.CREATED : HttpStatus.OK).body(issued.invoice());
    }

    @PatchMapping("/{id}/pay")
    public InvoiceDtos.Response pay(@PathVariable Long id) {
        return invoiceService.markPaid(id);
    }

    @PatchMapping("/{id}/cancel")
    public InvoiceDtos.Response cancel(@PathVariable Long id) {
        return invoiceService.cancel(id);
    }
}
