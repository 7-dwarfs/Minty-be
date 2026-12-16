package sevendwarfs.minty.minty.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import sevendwarfs.minty.minty.member.entity.Organization;

@Getter
@AllArgsConstructor
public class OrganizationOptionResponse {

    private final Long id;
    private final String name;

    public static OrganizationOptionResponse from(Organization organization) {
        return new OrganizationOptionResponse(organization.getId(), organization.getName());
    }
}
