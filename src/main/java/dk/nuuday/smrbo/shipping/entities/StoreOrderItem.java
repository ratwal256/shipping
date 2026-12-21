package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.shipping.model.shipment.ShipmentItemStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "store_order_item")
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Data
@ToString(exclude = "storeOrder")
public class StoreOrderItem implements Serializable {
    @Id
    private String reference;

    @ManyToOne
    @JoinColumn(name = "store_order")
    private StoreOrder storeOrder;

    private String itemNumber;
    private String description;
    private Integer quantity;
    private Integer manualQuantity;
    private Integer automaticQuantity;
    private Integer headquarterQuantity;
    private Integer quantityShipped;
    @Enumerated(EnumType.STRING)
    private ShipmentItemStatus status;
    private String error;
    private String createdBy;
    private LocalDate expectedDeliveryDate;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
