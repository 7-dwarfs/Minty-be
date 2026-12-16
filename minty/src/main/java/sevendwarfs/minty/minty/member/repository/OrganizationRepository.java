package sevendwarfs.minty.minty.member.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.member.entity.Organization;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    List<Organization> findByNameContainingIgnoreCaseOrderByNameAsc(String keyword);
}
