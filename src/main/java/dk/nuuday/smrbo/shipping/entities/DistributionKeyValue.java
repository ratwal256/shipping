package dk.nuuday.smrbo.shipping.entities;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Entity
@Table(name = "distribution_key_value")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "distributionKeyId")
public class DistributionKeyValue implements Serializable {

    @Id
    @Column(name = "id", nullable = false)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "distribution_key_value_id_seq")
    @SequenceGenerator(name = "distribution_key_value_id_seq", sequenceName = "distribution_key_value_id_seq", allocationSize = 1)
    private Long id;

    @ManyToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "distribution_key_id")
    @JsonBackReference
    private DistributionKey distributionKeyId;

    @Column(name = "key", nullable = false)
    private String key;

    @Column(name = "value", columnDefinition = "integer 0")
    private BigDecimal value;
}
