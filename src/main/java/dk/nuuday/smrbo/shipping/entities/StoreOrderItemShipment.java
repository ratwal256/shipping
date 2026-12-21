package dk.nuuday.smrbo.shipping.entities;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "store_order_item_shipment", uniqueConstraints = {@UniqueConstraint(columnNames = {"store_order_item_reference", "shipment_id"})})
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Data
@ToString(exclude = "shipment")
@EqualsAndHashCode(exclude = "shipment")
public class StoreOrderItemShipment implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "store_order_item_shipment_id_seq")
    @SequenceGenerator(name = "store_order_item_shipment_id_seq", sequenceName = "store_order_item_shipment_id_seq", allocationSize = 1)
    private Long id;

    @OneToOne
    @JoinColumn(name = "store_order_item_reference")
    private StoreOrderItem storeOrderItem;

    @ManyToOne
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    private Integer quantity;
    private Integer shippedQuantity;
    private Integer receivedQuantity;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "store_order_item_shipment_serials")
    @Fetch(FetchMode.SUBSELECT)
    @Column(name = "serial_number")
    private List<String> serialNumbers;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "store_order_item_shipment_serials_received")
    @Column(name = "serial_number")
    private List<String> receivedSerialNumbers;

    @LastModifiedDate
    private LocalDateTime updatedAt;
    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
