package sevendwarfs.minty.minty.member.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import sevendwarfs.minty.minty.member.entity.Department;

public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findByOrganizationIdAndNameContainingIgnoreCaseOrderBySortOrderAscIdAsc(
            Long organizationId, String keyword);
}
