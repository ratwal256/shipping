package dk.nuuday.smrbo.shipping.controllers;

import dk.nuuday.smrbo.shipping.services.BasketService;
import dk.nuuday.smrbo.shipping.services.DistributionOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@Tag(name = "Jobs")
@RequestMapping(path = {"/v1/jobs"})
@RequiredArgsConstructor
public class JobsController {

    private final BasketService basketService;
    private final DistributionOrderService distributionOrderService;

    @PostMapping(path = "/convert-baskets-to-orders", produces = "application/json")
    @Operation(summary = "Convert baskets to IRIS orders", operationId = "convertBasketsToOrders")
    public void convertBasketsToOrders(@Parameter(description = "Force orders to be placed before scheduled time")
                                       @RequestParam(name = "force", required = false, defaultValue = "false") Boolean force) {
        log.info(">>> convertBasketsToOrders force: {}", force);
        basketService.convertBasketsToOrders(force);
        log.info("<<< convertBasketsToOrders");
    }

    @PostMapping(path = "/execute-distribution-orders", produces = "application/json")
    @Operation(summary = "Evaluate and execute distribution orders", operationId = "executeDistributionOrders")
    public void executeDistributionOrders() {
        log.info(">>> executeDistributionOrders");
        distributionOrderService.executeDistributionOrders();
        log.info("<<< executeDistributionOrders");
    }
}
