package dk.nuuday.smrbo.shipping.model.frontend;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FrontendNotification implements Serializable {
    private Integer storeId;
    private String userId;
    private String payload;
    private String type;
}
