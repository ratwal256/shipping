package dk.nuuday.smrbo.shipping.model.shipment.customer;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerDetails implements Serializable {
    @Schema(description = "The customers full name or a company name", requiredMode = REQUIRED, example = "Jens Hansen")
    @Size(max = 36)
    @NotEmpty
    private String name;
    @Schema(description = "The customer e-mail-address for notifications from courier", requiredMode = REQUIRED, example = "email@invalid.tld")
    @Email
    @Size(max = 60)
    private String email;
    @Schema(description = "The customers mobile number for notifications from courier", requiredMode = REQUIRED, example = "22123456")
    @Size(min = 8)
    @Digits(integer = 8, fraction = 0)
    @NotNull
    private String mobileNumber;

    @AssertTrue(message = "Input error: validation – invalid character present in request")
    @Valid
    @JsonIgnore
    public boolean isValidCustomerName() {
        return name != null && !name.contains("\uFFFD");
    }
}
