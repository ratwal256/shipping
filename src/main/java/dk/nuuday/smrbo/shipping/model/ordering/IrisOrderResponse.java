package dk.nuuday.smrbo.shipping.model.ordering;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IrisOrderResponse {
    private Long id;
    private Long transactionId;
    private Integer transactionType;
    private LocalDateTime transactionCreatedAt;
    private String reference;
    private String orderType;
    private Integer requisitionNumber;
    private LocalDateTime updatedAt;
    private LocalDateTime createdAt;
}
