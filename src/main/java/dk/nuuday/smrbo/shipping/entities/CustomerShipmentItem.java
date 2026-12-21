package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "customer_shipment_item")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@EqualsAndHashCode(of = "reference")
@ToString(exclude = "customerShipment")
public class CustomerShipmentItem implements Serializable {
    @Id
    private String reference;

    @ManyToOne
    @JoinColumn(name = "shipment_reference")
    private CustomerShipment customerShipment;

    private String itemNumber;
    private Integer quantity;
    private LocalDate deliveryDate;
    private String trackAndTrace;
    private String serialNumber;
    private LocalDate shippedDate;
    @Enumerated(EnumType.STRING)
    private ShipmentItemStatus status;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private Integer releasedQuantity;
    private Integer shippedQuantity;
    private Integer remainingQuantity;
    private LocalDate releasedDate;
    private String error;
}
