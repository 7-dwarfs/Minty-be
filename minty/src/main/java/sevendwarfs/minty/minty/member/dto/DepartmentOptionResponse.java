package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Department;

@Getter
@AllArgsConstructor
public class DepartmentOptionResponse {

    private final Long id;
    private final String name;

    public static DepartmentOptionResponse from(Department department) {
        return new DepartmentOptionResponse(department.getId(), department.getName());
    }
}
