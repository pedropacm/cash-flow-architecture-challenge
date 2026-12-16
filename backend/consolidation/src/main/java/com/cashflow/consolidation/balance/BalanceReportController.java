package com.cashflow.consolidation.balance;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/financial-balance/report")
@SecurityRequirement(name = "bearerAuth")
class BalanceReportController {
    private final FinancialCalendar calendar;
    private final BalanceStore store;

    BalanceReportController(FinancialCalendar calendar, BalanceStore store) {
        this.calendar = calendar;
        this.store = store;
    }

    @GetMapping("/d1")
    @ApiResponse(responseCode = "404", description = "Previous financial day is not consolidated")
    DailyBalance yesterday() {
        return store.findVerified(calendar.today().minusDays(1))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Previous financial day is not consolidated"));
    }

    @GetMapping("/period")
    @ApiResponse(responseCode = "204", description = "No daily balances in the requested period")
    ResponseEntity<List<DailyBalance>> period(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        if (startDate.getYear() < 1 || endDate.getYear() > 9999 || startDate.isAfter(endDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid financial date range");
        }
        var balances = store.findVerifiedPeriod(startDate, endDate);
        return balances.isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(balances);
    }
}
