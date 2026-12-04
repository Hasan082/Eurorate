package com.hasan.eurorate.rate;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Rates", description = "Latest, by-date and historical ECB rates")
@RestController
@RequestMapping("/api/v1/rates")
public class RateController {

    private final RateService rateService;

    public RateController(RateService rateService) {
        this.rateService = rateService;
    }

    @Operation(summary = "Latest rates",
            description = "Rates of the most recent date stored. Base currency is EUR.")
    @ApiResponse(responseCode = "404", description = "No rates stored yet")
    @GetMapping("/latest")
    public RatesResponse latest() {
        return rateService.getLatest();
    }


    @Operation(summary = "Rate history for a currency",
            description = "Paged, newest first. Page size is capped at 10.")
    @ApiResponse(responseCode = "400", description = "Invalid currency, dates, or 'from' is after 'to'")
    @GetMapping("/history")
    public PagedModel<RateHistoryItem> history(
            @RequestParam String currency,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 10) Pageable pageable) {
        return new PagedModel<>(rateService.getHistory(currency, from, to, pageable));
    }

    @Operation(summary = "Rates for a date",
            description = "If the date has no rates (weekend or holiday), the closest earlier date is returned. "
                    + "The response shows both the requested date and the actual date.")
    @ApiResponse(responseCode = "400", description = "Invalid date format, use yyyy-MM-dd")
    @ApiResponse(responseCode = "404", description = "No rates on or before this date")
    @GetMapping("/{date}")
    public RatesResponse byDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return rateService.getByDate(date);
    }

}
