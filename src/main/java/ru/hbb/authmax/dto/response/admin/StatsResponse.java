package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StatsResponse {
    private long tenantsTotal;
    private long tenantsActive;
    private long usersTotal;
    private long apiKeysTotal;
    private long refreshTokensActive;
    private long auditLogsLast24h;
}
