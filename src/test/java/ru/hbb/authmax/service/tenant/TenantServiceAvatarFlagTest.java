package ru.hbb.authmax.service.tenant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.hbb.authmax.dto.request.admin.UpdateTenantRequest;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

class TenantServiceAvatarFlagTest extends BaseIntegrationTest {

    @Autowired
    TenantService tenantService;

    @Test
    void updateSetsAllowAvatars() {
        UpdateTenantRequest req = new UpdateTenantRequest();
        req.setAllowAvatars(true);

        Tenant updated = tenantService.update("default", req);

        assertThat(updated.getAllowAvatars()).isTrue();
    }
}
