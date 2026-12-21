package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.shipping.model.shipment.customer.DeliveryMethod;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer_shipment")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@EqualsAndHashCode(of = "shipmentReference")
@ToString(exclude = "items")
public class CustomerShipment implements Serializable {
    @Id
    private String shipmentReference;
    private String reference;
    private Integer storeId;
    private String callbackUrl;
    private String customerName;
    private String customerEmail;
    private String customerMobileNumber;
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "customerShipment")
    @Builder.Default
    private List<CustomerShipmentItem> items = new ArrayList<>();
    @Enumerated(EnumType.STRING)
    private DeliveryMethod deliveryMethod;
    private boolean partialDeliveryAllowed;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime cancelledAt;
    private String quoteNumber;
    private Integer dropPointId;
}
