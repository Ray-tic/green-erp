package com.greenerp.analytics.snapshot;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/snapshots")
public class SnapshotController {

    private final SnapshotService service;
    private final SnapshotStore store;

    public SnapshotController(SnapshotService service, SnapshotStore store) {
        this.service = service;
        this.store = store;
    }

    @PostMapping("/refresh")
    public SnapshotDtos.Response refresh(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = LocalDate.now();
        return service.refresh(SnapshotTrigger.MANUAL, from != null ? from : today.withDayOfMonth(1), to != null ? to : today);
    }

    @GetMapping
    public List<SnapshotDtos.Response> latest() {
        return store.latest();
    }

    @GetMapping("/{id}")
    public SnapshotDtos.Response get(@PathVariable Long id) {
        return store.find(id);
    }
}
