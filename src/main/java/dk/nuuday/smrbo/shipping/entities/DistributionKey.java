package dk.nuuday.smrbo.shipping.entities;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Entity
@Table(name = "distribution_key")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "distributionKeyValues")
public class DistributionKey implements Serializable {

    @Id
    @Column(name = "id", nullable = false)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "distribution_key_id_seq")
    @SequenceGenerator(name = "distribution_key_id_seq", sequenceName = "distribution_key_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "type", nullable = false)
    @Enumerated(EnumType.STRING)
    private DistributionKeyType type;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "created_at", nullable = false)
    @CreatedDate
    private LocalDateTime createdAt;

    @Column(name = "created_by", nullable = false)
    @CreatedBy
    private String createdBy;

    @Column(name = "updated_at", nullable = false)
    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", nullable = false)
    @LastModifiedBy
    private String updatedBy;

    @Column(name = "note")
    private String note;

    @OneToMany(fetch = FetchType.EAGER, mappedBy = "distributionKeyId", cascade = CascadeType.ALL)
    @Builder.Default
    @JsonManagedReference
    private List<DistributionKeyValue> distributionKeyValues = new ArrayList<>();
}
