package com.greenerp.analytics.report;

import com.greenerp.analytics.common.BusinessRuleException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "system";

    private final ReportService service;
    private final ReportStore store;

    public ReportController(ReportService service, ReportStore store) {
        this.service = service;
        this.store = store;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDtos.Response generate(
            @RequestBody(required = false) ReportDtos.Request request,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return service.generate(request == null ? null : request.from(), request == null ? null : request.to(), user);
    }

    @GetMapping
    public List<ReportDtos.Response> list() {
        return store.list();
    }

    @GetMapping("/{id}")
    public ReportDtos.Response get(@PathVariable Long id) {
        return store.find(id);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @RequestParam(defaultValue = "csv") String format) {
        boolean pdf = "pdf".equalsIgnoreCase(format);
        if (!pdf && !"csv".equalsIgnoreCase(format)) {
            throw new BusinessRuleException("Format non pris en charge : " + format + " (csv ou pdf)");
        }
        ReportDtos.Download download = pdf ? store.downloadPdf(id) : store.download(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.fileName() + "\"")
                .contentType(pdf ? MediaType.APPLICATION_PDF : new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(download.bytes());
    }
}
