package com.cashflow.entries.entry;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "bearerAuth")
class EntryController {
    private final EntryService service;
    private final FinancialCalendar calendar;

    EntryController(EntryService service, FinancialCalendar calendar) {
        this.service = service;
        this.calendar = calendar;
    }

    @PostMapping("/api/v1/financial-entry")
    @ApiResponse(responseCode = "201", description = "Entry created or replayed")
    @ApiResponse(responseCode = "409", description = "Financial day unavailable or key reused with a different payload")
    @ApiResponse(responseCode = "503", description = "Financial day lock temporarily unavailable")
    ResponseEntity<FinancialEntry> create(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody CreateEntryRequest request) {
        FinancialEntry entry = service.create(UUID.fromString(jwt.getSubject()), key, request);
        return ResponseEntity.created(URI.create("/api/v1/financial-entry/" + entry.id())).body(entry);
    }

    @GetMapping("/api/v1/financial-entry/{id}")
    FinancialEntry get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.findEntry(UUID.fromString(jwt.getSubject()), id);
    }

    @GetMapping("/api/v1/financial-entries/{date}")
    @ApiResponse(responseCode = "409", description = "Financial day is not closed")
    List<FinancialEntry> getClosedDay(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestHeader(value = "X-Financial-Calendar", required = false) String remoteCalendar) {
        calendar.verify(remoteCalendar);
        return service.findClosedDayEntries(date);
    }

    @PutMapping("/internal/v1/financial-days/{date}/closure")
    FinancialDay close(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestHeader(value = "X-Financial-Calendar", required = false) String remoteCalendar) {
        calendar.verify(remoteCalendar);
        return service.close(date);
    }
}
