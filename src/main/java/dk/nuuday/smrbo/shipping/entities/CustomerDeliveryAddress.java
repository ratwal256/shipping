package dk.nuuday.smrbo.shipping.entities;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "customer_delivery_address")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
@EqualsAndHashCode(of = "shipmentReference")
@ToString(exclude = "customerShipment")
public class CustomerDeliveryAddress {

    @Id
    @Column(name = "shipment_reference", nullable = false)
    private String shipmentReference;

    @Column(name = "root_reference")
    private String rootReference;

    @Column(name = "quote_number")
    private String quoteNumber;

    @Column(name = "address_line1")
    private String addressLine1;

    @Column(name = "address_line2")
    private String addressLine2;

    @Column(name = "address_line3")
    private String addressLine3;

    @Column(name = "address_line4")
    private String addressLine4;

    @Column(name = "address_line5")
    private String addressLine5;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "shipment_reference",
        referencedColumnName = "shipment_reference",
        insertable = false,
        updatable = false
    )
    private CustomerShipment customerShipment;
}
