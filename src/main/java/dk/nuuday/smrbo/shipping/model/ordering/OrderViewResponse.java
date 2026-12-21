package dk.nuuday.smrbo.shipping.model.ordering;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class OrderViewResponse {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @NonNull
    @Schema(description = "The order overview list", requiredMode = REQUIRED)
    private List<OrderCard> orderCard;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long pageNumber;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long pageSize;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long totalNumberOfPages;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long totalNumberOfItems;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private boolean lastPage;

}
