package sevendwarfs.minty.minty.organization.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import sevendwarfs.minty.minty.common.entity.BaseTimeEntity;

@Entity
@Table(name = "organizations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_organizations_name", columnNames = "name"),
        @UniqueConstraint(name = "uk_organizations_email_domain", columnNames = "email_domain")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Organization extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String emailDomain;

    public static Organization create(String name, String emailDomain) {
        Organization entity = new Organization();
        entity.name = name;
        entity.emailDomain = emailDomain;
        return entity;
    }
}

