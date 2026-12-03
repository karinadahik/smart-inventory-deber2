package ec.usfq.smartinventory.web;

import ec.usfq.smartinventory.application.StockReceiptService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/inventory/receipts")
public class StockReceiptController {

    public record Request(
            @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sku,
            @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,32}") String location,
            @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String lotCode,
            @NotNull LocalDate expiresOn, @Min(1) @Max(100000) int quantity) {
    }

    private final StockReceiptService service;

    public StockReceiptController(StockReceiptService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<StockReceiptService.Result> receive(
            @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) String key,
            @Valid @RequestBody Request body, HttpServletRequest request) {
        var stock = new StockReceiptService.Stock(body.sku(), body.location(), body.lotCode(), body.expiresOn(), body.quantity());
        var result = service.receive((String) request.getAttribute(ApiKeyAuthFilter.CLIENT_ATTR), key, stock,
                MDC.get(CorrelationIdFilter.MDC_KEY));
        return result.replay() ? ResponseEntity.ok().header("Idempotent-Replay", "true").body(result)
                : ResponseEntity.status(201).body(result);
    }
}
