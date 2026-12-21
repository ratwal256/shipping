package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.shipping.model.shipment.create.Courier;
import dk.nuuday.smrbo.shipping.model.shipment.create.CreateShipmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "create_shipment")
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Builder
@Getter
@Setter
@ToString
public class CreateShipment implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "create_shipment_id_seq")
    @SequenceGenerator(name = "create_shipment_id_seq", sequenceName = "create_shipment_id_seq", allocationSize = 1)
    private Long id;
    private Integer storeId;
    @Enumerated(EnumType.STRING)
    private CreateShipmentType type;
    @Column(unique = true)
    private String trackingNumber;
    private String trackingLabel;
    private Integer recipientStoreId;
    private Long recipientLocationId;
    private LocalDateTime pickupTime;
    private Integer weight;
    @Enumerated(EnumType.STRING)
    private Courier courier;
    private String handledBy;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedBy
    private String createdBy;
    @LastModifiedBy
    private String updatedBy;
    private LocalDateTime completedAt;
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "createShipment")
    @Builder.Default
    private List<CreateShipmentItem> items = new ArrayList<>();
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "createShipment")
    @Builder.Default
    private List<CreateShipmentNonSpecificItem> nonSpecificItems = new ArrayList<>();
}
