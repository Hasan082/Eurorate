package com.hasan.eurorate.conversion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Tag(name = "Conversion", description = "Convert an amount between two currencies")
@RestController
@RequestMapping("/api/v1/convert")
public class ConversionController {
    private final ConversionService conversionService;

    public ConversionController(ConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @Operation(summary = "Convert an amount",                                            // ← মেথডের ওপর
            description = "Uses the latest stored ECB rates. Amount × to ÷ from, rounded to 2 decimals.")
    @ApiResponse(responseCode = "400", description = "Invalid amount or currency code")
    @ApiResponse(responseCode = "404", description = "Currency not found")
    @GetMapping
    public ConversionResponse convert(
            @RequestParam BigDecimal amount,
            @RequestParam String from,
            @RequestParam String to
    ) {
        return conversionService.convert(amount, from, to);
    }

}
