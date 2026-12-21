package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.shipping.model.ShipmentType;
import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.store.StoreShipmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "shipment")
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Builder
@Getter
@Setter
public class Shipment implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shipment_id_seq")
    @SequenceGenerator(name = "shipment_id_seq", sequenceName = "shipment_id_seq", allocationSize = 1)
    private Long id;
    @Enumerated(EnumType.STRING)
    private ShipmentType type;
    @Enumerated(EnumType.STRING)
    private Courier courier;
    private Integer storeId;
    private Integer senderStoreId;
    private LocalDateTime pickupTime;
    @ManyToOne
    @JoinColumn(name = "shipment_address_id")
    private ShipmentAddress shipmentAddress;
    @Column(unique = true)
    private String trackingNumber;
    private LocalDate shippedDate;
    private LocalDate expectedDeliveryDate;
    @Enumerated(EnumType.STRING)
    private StoreShipmentStatus status;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private String handledBy;
    @OneToMany(mappedBy = "shipment", fetch = FetchType.EAGER)
    private List<StoreOrderItemShipment> storeOrderItemShipments;
    @OneToMany(mappedBy = "shipment", fetch = FetchType.EAGER)
    private List<StoreTransferItem> storeTransferItems;
    @OneToMany(mappedBy = "shipment", fetch = FetchType.EAGER)
    private List<UnexpectedShipmentItem> unexpectedShipmentItems;
    @OneToMany(mappedBy = "shipment", fetch = FetchType.EAGER)
    private List<CreateShipmentNonSpecificItem> nonSpecificItems;
}
